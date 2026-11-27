import {
  Component,
  DestroyRef,
  OnInit,
  inject,
  signal,
  computed,
  ChangeDetectionStrategy,
  ViewChild,
  ElementRef
} from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators
} from '@angular/forms';
import {takeUntilDestroyed, toSignal} from '@angular/core/rxjs-interop';
import {Subject as RxSubject} from 'rxjs';
import {debounceTime, distinctUntilChanged, finalize} from 'rxjs/operators';
import {HttpErrorResponse} from '@angular/common/http';

import {SubjectControllerService} from '../../../../../core/api/api/subject-controller.service';
import {LevelControllerService} from '../../../../../core/api/api/level-controller.service';
import {TrainingControllerService} from '../../../../../core/api/api/training-controller.service';
import {SubjectResponse} from '../../../../../core/api/model/subject-response';
import {LevelResponse} from '../../../../../core/api/model/level-response';
import {TrainingResponse} from '../../../../../core/api/model/training-response';
import {SubjectRequest} from '../../../../../core/api/model/subject-request';
import {SubjectUpdateRequest} from '../../../../../core/api/model/subject-update-request';
import {Pageable} from '../../../../../core/api/model/pageable';
import {ApiResponsePageResponseSubjectResponse} from '../../../../../core/api/model/api-response-page-response-subject-response';
import {ApiResponseListLevelResponse} from '../../../../../core/api/model/api-response-list-level-response';
import {ApiResponseListTrainingResponse} from '../../../../../core/api/model/api-response-list-training-response';
import {PaginationComponent} from '../../../../../shared/components/pagination/pagination';
import {ToastService} from '../../../../../shared/services/toast.service';

interface ConfirmModalState {
  isOpen: boolean;
  subjectId: number | null;
  newStatus: 'ACTIVE' | 'ARCHIVED' | null;
}

interface DeleteModalState {
  isOpen: boolean;
  subjectId: number | null;
  subjectName: string;
}

interface PdfActionState {
  id: number;
  type: 'uploading' | 'downloading';
}

const SUBJECT_CODE_MIN_LENGTH = 2;
const SUBJECT_CODE_MAX_LENGTH = 50;
const SUBJECT_CODE_PATTERN = /^[A-Z0-9_-]{2,50}$/;
const SUBJECT_NAME_MIN_LENGTH = 2;
const SUBJECT_NAME_MAX_LENGTH = 255;
const SUBJECT_DESCRIPTION_MAX_LENGTH = 5000;
const SUBJECT_HOURS_MAX = 1000;
const SUBJECT_COEFFICIENT_MIN = 0.5;
const SUBJECT_COEFFICIENT_MAX = 20;
const SUBJECT_COEFFICIENT_SCALE_PATTERN = /^\d+(\.\d{1,2})?$/;
const SUBJECT_PDF_MAX_SIZE_BYTES = 10 * 1024 * 1024;

/**
 * Validates subject defaultCoefficient consistently with backend BigDecimal NUMERIC(5, 2):
 * required, within [0.5, 20.0], and at most 2 decimal places.
 */
const subjectCoefficientValidator: ValidatorFn = (
  control: AbstractControl
): ValidationErrors | null => {
  const raw = control.value;
  if (raw === null || raw === undefined || raw === '') {
    return {required: true};
  }

  const numeric = typeof raw === 'number' ? raw : Number(String(raw).trim());
  if (!Number.isFinite(numeric)) {
    return {required: true};
  }

  if (numeric < SUBJECT_COEFFICIENT_MIN) {
    return {min: {min: SUBJECT_COEFFICIENT_MIN, actual: numeric}};
  }

  if (numeric > SUBJECT_COEFFICIENT_MAX) {
    return {max: {max: SUBJECT_COEFFICIENT_MAX, actual: numeric}};
  }

  if (!SUBJECT_COEFFICIENT_SCALE_PATTERN.test(numeric.toString())) {
    return {precision: true};
  }

  return null;
};

/** Validates subject name as non-blank and within [2, 255] chars after `trim()`. */
const subjectNameValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const raw = control.value;
  if (typeof raw !== 'string') {
    return {required: true};
  }

  const trimmed = raw.trim();
  if (trimmed.length === 0) {
    return {required: true};
  }

  if (trimmed.length < SUBJECT_NAME_MIN_LENGTH) {
    return {minlength: {requiredLength: SUBJECT_NAME_MIN_LENGTH, actualLength: trimmed.length}};
  }

  if (trimmed.length > SUBJECT_NAME_MAX_LENGTH) {
    return {maxlength: {requiredLength: SUBJECT_NAME_MAX_LENGTH, actualLength: trimmed.length}};
  }

  return null;
};

/** Validates optional description length after `trim()`. */
const subjectDescriptionValidator: ValidatorFn = (
  control: AbstractControl
): ValidationErrors | null => {
  const raw = control.value;
  if (typeof raw !== 'string') {
    return null;
  }

  const trimmedLength = raw.trim().length;
  if (trimmedLength > SUBJECT_DESCRIPTION_MAX_LENGTH) {
    return {
      maxlength: {requiredLength: SUBJECT_DESCRIPTION_MAX_LENGTH, actualLength: trimmedLength}
    };
  }

  return null;
};

/**
 * Validates a subject code consistently with backend `SubjectRequest`:
 * non-blank and matching `^[A-Z0-9_-]{2,50}$` after `trim().toUpperCase()`.
 */
const subjectCodeValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const raw = control.value;
  if (typeof raw !== 'string') {
    return {required: true};
  }

  const normalized = raw.trim().toUpperCase();
  if (normalized.length === 0) {
    return {required: true};
  }

  if (normalized.length < SUBJECT_CODE_MIN_LENGTH) {
    return {minlength: {requiredLength: SUBJECT_CODE_MIN_LENGTH, actualLength: normalized.length}};
  }

  if (normalized.length > SUBJECT_CODE_MAX_LENGTH) {
    return {maxlength: {requiredLength: SUBJECT_CODE_MAX_LENGTH, actualLength: normalized.length}};
  }

  if (!SUBJECT_CODE_PATTERN.test(normalized)) {
    return {pattern: {requiredPattern: SUBJECT_CODE_PATTERN.source, actualValue: normalized}};
  }

  return null;
};

/** Ensures combined theory and practical hours are strictly positive, allowing either field to be 0. */
const totalHoursValidator: ValidatorFn = (group: AbstractControl): ValidationErrors | null => {
  const theoryRaw = group.get('theoryHours')?.value;
  const practicalRaw = group.get('practicalHours')?.value;

  if (theoryRaw === null || theoryRaw === '' || practicalRaw === null || practicalRaw === '') {
    return null;
  }

  const theory = Number(theoryRaw);
  const practical = Number(practicalRaw);

  if (Number.isNaN(theory) || Number.isNaN(practical) || theory < 0 || practical < 0) {
    return null;
  }

  return theory + practical > 0 ? null : {totalHoursInvalid: true};
};

@Component({
  selector: 'app-subject-list',
  standalone: true,
  imports: [ReactiveFormsModule, PaginationComponent],
  templateUrl: './subject-list.html',
  styleUrl: './subject-list.css',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class SubjectList implements OnInit {
  private static readonly PDF_OBJECT_URL_REVOKE_DELAY_MS = 10_000;
  private static readonly BACKEND_ERROR_MESSAGES: Record<string, string> = {
    SUBJECT_NOT_FOUND: 'La matière demandée est introuvable.',
    SUBJECT_CODE_REQUIRED: 'Le code de la matière est requis.',
    SUBJECT_CODE_TOO_LONG: 'Le code ne doit pas dépasser 50 caractères.',
    SUBJECT_CODE_INVALID_FORMAT:
      'Le code doit contenir entre 2 et 50 caractères (lettres A-Z, chiffres 0-9, _ ou -).',
    SUBJECT_NAME_REQUIRED: 'Le nom de la matière est requis.',
    SUBJECT_NAME_TOO_LONG: 'Le nom ne doit pas dépasser 255 caractères.',
    SUBJECT_NAME_ALREADY_EXISTS_IN_TRAINING:
      'Une matière avec ce nom existe déjà dans cette formation.',
    SUBJECT_DESCRIPTION_TOO_LONG: 'La description ne doit pas dépasser 5000 caractères.',
    SUBJECT_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO:
      'Le volume horaire total (Cours + TD/TP) doit être supérieur à 0 heure.',
    SUBJECT_THEORY_HOURS_REQUIRED: 'Le volume horaire théorique est requis.',
    SUBJECT_THEORY_HOURS_INVALID: 'Le volume horaire théorique doit être positif ou nul.',
    SUBJECT_THEORY_HOURS_EXCEEDS_MAX:
      'Le volume horaire théorique ne doit pas dépasser 1000 heures.',
    SUBJECT_PRACTICAL_HOURS_REQUIRED: 'Le volume horaire pratique est requis.',
    SUBJECT_PRACTICAL_HOURS_INVALID: 'Le volume horaire pratique doit être positif ou nul.',
    SUBJECT_PRACTICAL_HOURS_EXCEEDS_MAX:
      'Le volume horaire pratique ne doit pas dépasser 1000 heures.',
    SUBJECT_DEFAULT_COEFFICIENT_REQUIRED: 'Le coefficient par défaut est requis.',
    SUBJECT_DEFAULT_COEFFICIENT_TOO_LOW:
      'Le coefficient par défaut doit être supérieur ou égal à 0,5.',
    SUBJECT_DEFAULT_COEFFICIENT_EXCEEDS_MAX:
      'Le coefficient par défaut ne doit pas dépasser 20.',
    SUBJECT_DEFAULT_COEFFICIENT_INVALID_PRECISION:
      'Le coefficient par défaut doit contenir au maximum 2 décimales.',
    SUBJECT_DEFAULT_COEFFICIENT_MUST_BE_POSITIVE:
      'Le coefficient par défaut doit être strictement positif.',
    SUBJECT_TRAINING_ID_REQUIRED: 'La formation associée est requise.',
    SUBJECT_TRAINING_NOT_FOUND: 'La formation sélectionnée est introuvable.',
    SUBJECT_TRAINING_STATUS_NOT_ALLOWED:
      "Cette opération n'est autorisée que pour une formation en brouillon ou active.",
    SUBJECT_ONLY_DRAFT_CAN_BE_DELETED: 'Seule une matière en brouillon peut être supprimée.',
    SUBJECT_CANNOT_MODIFY_ARCHIVED: 'Une matière archivée ne peut pas être modifiée.',
    SUBJECT_CANNOT_UPLOAD_PDF_ARCHIVED:
      "Impossible d'importer un PDF sur une matière archivée.",
    SUBJECT_PDF_INVALID_FORMAT: 'Le fichier envoyé doit être un document PDF valide.',
    SUBJECT_PDF_TOO_LARGE: 'Le fichier PDF dépasse la taille maximale autorisée (10 Mo).',
    SUBJECT_PDF_EMPTY: 'Le fichier PDF sélectionné est vide.',
    SUBJECT_PDF_NOT_FOUND: "Aucun fichier PDF n'est associé à cette matière.",
    CORE_FILE_TOO_LARGE: 'Le fichier dépasse la taille maximale autorisée (10 Mo).',
    SUBJECT_ARCHIVED_STATUS_IMMUTABLE: 'Une matière archivée ne peut plus changer de statut.',
    SUBJECT_INVALID_STATUS_TRANSITION: 'Transition de statut non autorisée pour cette matière.',
    SUBJECT_STATUS_REQUIRED: 'Le statut cible est requis.'
  };

  private readonly subjectApiService = inject(SubjectControllerService);
  private readonly levelApiService = inject(LevelControllerService);
  private readonly trainingApiService = inject(TrainingControllerService);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly destroyRef = inject(DestroyRef);

  // TOAST SERVICE INJECTION
  private readonly toastService = inject(ToastService);

  private readonly pendingObjectUrls = new Map<string, ReturnType<typeof setTimeout>>();

  // --- ViewChild element for the hidden file input ---
  @ViewChild('fileInput') fileInput!: ElementRef<HTMLInputElement>;

  // --- State Signals ---
  public readonly subjects = signal<SubjectResponse[]>([]);
  public readonly isLoading = signal<boolean>(false);
  public readonly currentPage = signal<number>(0);
  public readonly pageSize = signal<number>(12);
  public readonly totalElements = signal<number>(0);
  public readonly totalPages = signal<number>(0);
  private readonly searchInput$ = new RxSubject<string>();

  // --- Status Confirmation Modal State ---
  public readonly confirmModalState = signal<ConfirmModalState>({
    isOpen: false,
    subjectId: null,
    newStatus: null
  });
  public readonly isUpdatingStatus = signal<boolean>(false);

  // --- Delete Draft Confirmation Modal State ---
  public readonly deleteModalState = signal<DeleteModalState>({
    isOpen: false,
    subjectId: null,
    subjectName: ''
  });
  public readonly isDeleting = signal<boolean>(false);

  // --- PDF Actions State ---
  public readonly pdfActionState = signal<PdfActionState | null>(null);
  private readonly pendingUploadSubjectId = signal<number | null>(null);

  // --- Filters State ---
  public readonly searchTerm = signal<string>('');
  public readonly filterLevelId = signal<number>(0);
  public readonly filterSpecialtyId = signal<number>(0);
  public readonly filterTrainings = signal<TrainingResponse[]>([]);
  public readonly isFilterTrainingsLoading = signal<boolean>(false);

  // --- Modal State (Creation / Edition) ---
  public readonly isModalOpen = signal<boolean>(false);
  public readonly isSubmitting = signal<boolean>(false);
  public readonly modalErrorMessage = signal<string | null>(null);
  public readonly editingSubject = signal<SubjectResponse | null>(null);

  public readonly levels = signal<LevelResponse[]>([]);
  public readonly isLevelsLoading = signal<boolean>(false);
  public readonly availableTrainings = signal<TrainingResponse[]>([]);
  public readonly isTrainingsLoading = signal<boolean>(false);

  // --- Reactive Form with strict validations ---
  public readonly subjectForm = this.fb.group(
    {
      name: ['', [subjectNameValidator]],
      code: ['', [subjectCodeValidator]],
      description: ['', [subjectDescriptionValidator]],
      levelId: [0, [Validators.required, Validators.min(1)]], // min(1) forces selection of a real level
      trainingId: [{value: 0, disabled: true}, [Validators.required, Validators.min(1)]],
      defaultCoefficient: [1, [subjectCoefficientValidator]],
      theoryHours: [0, [Validators.required, Validators.min(0), Validators.max(SUBJECT_HOURS_MAX)]],
      practicalHours: [
        0,
        [Validators.required, Validators.min(0), Validators.max(SUBJECT_HOURS_MAX)]
      ]
    },
    {validators: totalHoursValidator}
  );
  private readonly formEvents = toSignal(this.subjectForm.events, {initialValue: null});

  // --- Computed States ---
  public readonly totalCount = computed(() => this.totalElements());
  public readonly isEditMode = computed(() => this.editingSubject() !== null);

  constructor() {
    this.destroyRef.onDestroy(() => this.revokeAllPendingObjectUrls());

    this.searchInput$
      .pipe(debounceTime(300), distinctUntilChanged(), takeUntilDestroyed())
      .subscribe(() => {
        this.currentPage.set(0);
        this.fetchSubjectsFromApi();
      });

    // Cascade management on level modification
    this.subjectForm.controls.levelId.valueChanges.pipe(takeUntilDestroyed()).subscribe(levelId => {
      if (!this.isEditMode()) {
        if (levelId && levelId > 0) {
          this.fetchDraftAndActiveTrainingsByLevel(levelId);
        } else {
          this.clearTrainingControl();
        }
      }
    });
  }

  ngOnInit(): void {
    this.fetchActiveLevels();
    this.fetchSubjectsFromApi();
  }

  private clearTrainingControl(): void {
    this.availableTrainings.set([]);
    this.subjectForm.controls.trainingId.setValue(0);
    this.subjectForm.controls.trainingId.disable();
  }

  // --- API Fetches ---
  public fetchSubjectsFromApi(): void {
    this.isLoading.set(true);
    const pageable: Pageable = {
      page: this.currentPage(),
      size: this.pageSize()
    };
    const search = this.searchTerm().trim() || undefined;
    const levelId = this.filterLevelId() > 0 ? this.filterLevelId() : undefined;
    const trainingId = this.filterSpecialtyId() > 0 ? this.filterSpecialtyId() : undefined;

    this.subjectApiService
      .getAllSubjects(pageable, search, levelId, trainingId)
      .pipe(finalize(() => this.isLoading.set(false)))
      .subscribe({
        next: (res: ApiResponsePageResponseSubjectResponse) => {
          const pageData = res?.data;
          this.subjects.set(pageData?.content ?? []);
          this.totalElements.set(pageData?.totalElements ?? 0);
          this.totalPages.set(pageData?.totalPages ?? 0);
        },
        error: () => {
          this.subjects.set([]);
          this.totalElements.set(0);
          this.totalPages.set(0);
          this.toastService.error('Impossible de charger le catalogue des matières.');
        }
      });
  }

  public onPageChange(page: number): void {
    if (page === this.currentPage() || page < 0) {
      return;
    }
    this.currentPage.set(page);
    this.fetchSubjectsFromApi();
  }

  private fetchActiveLevels(): void {
    this.isLevelsLoading.set(true);
    this.levelApiService
      .getActiveLevels()
      .pipe(finalize(() => this.isLevelsLoading.set(false)))
      .subscribe({
        next: (res: ApiResponseListLevelResponse) => this.levels.set(res?.data ?? []),
        error: (err: unknown) => console.error('Error loading levels:', err)
      });
  }

  private fetchDraftAndActiveTrainingsByLevel(levelId: number): void {
    this.isTrainingsLoading.set(true);
    this.subjectForm.controls.trainingId.disable();
    this.trainingApiService
      .getDraftAndActiveTrainingsByLevel(levelId)
      .pipe(
        finalize(() => {
          this.isTrainingsLoading.set(false);
          this.subjectForm.controls.trainingId.enable();
        })
      )
      .subscribe({
        next: (res: ApiResponseListTrainingResponse) => {
          this.availableTrainings.set(res?.data ?? []);
          this.subjectForm.controls.trainingId.setValue(0);
        },
        error: (err: unknown) => {
          console.error('Error loading trainings:', err);
          this.availableTrainings.set([]);
          this.subjectForm.controls.trainingId.setValue(0);
        }
      });
  }

  // --- PDF File Management ---
  public triggerFileUpload(subjectId: number): void {
    this.pendingUploadSubjectId.set(subjectId);
    this.fileInput.nativeElement.click();
  }

  public onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (!input.files || input.files.length === 0) return;

    const file = input.files[0];
    const subjectId = this.pendingUploadSubjectId();
    const isPdf =
      file.type === 'application/pdf' ||
      (file.type === '' && file.name.toLowerCase().endsWith('.pdf'));

    if (!subjectId || !isPdf) {
      this.toastService.error('Veuillez sélectionner un fichier PDF valide.');
      input.value = '';
      this.pendingUploadSubjectId.set(null);
      return;
    }

    if (file.size === 0) {
      this.toastService.error('Le fichier PDF sélectionné est vide.');
      input.value = '';
      this.pendingUploadSubjectId.set(null);
      return;
    }

    if (file.size > SUBJECT_PDF_MAX_SIZE_BYTES) {
      this.toastService.error('Le fichier PDF dépasse la taille maximale autorisée (10 Mo).');
      input.value = '';
      this.pendingUploadSubjectId.set(null);
      return;
    }

    this.pdfActionState.set({id: subjectId, type: 'uploading'});
    this.subjectApiService
      .uploadSubjectPdf(subjectId, file)
      .pipe(
        finalize(() => {
          this.pdfActionState.set(null);
          this.pendingUploadSubjectId.set(null);
          input.value = '';
        })
      )
      .subscribe({
        next: () => this.fetchSubjectsFromApi(),
        error: (err: HttpErrorResponse) =>
          this.toastService.error(
            this.resolveBackendErrorMessage(err, "Erreur lors de l'envoi du fichier PDF.")
          )
      });
  }

  public downloadPdf(subjectId: number): void {
    this.pdfActionState.set({id: subjectId, type: 'downloading'});
    this.subjectApiService
      .getSubjectPdf(subjectId)
      .pipe(
        finalize(() => this.pdfActionState.set(null)),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: (blob: Blob) => this.openPdfBlob(blob, subjectId),
        error: () => this.toastService.error("Erreur lors de l'ouverture du PDF.")
      });
  }

  private openPdfBlob(blob: Blob, subjectId: number): void {
    const url = window.URL.createObjectURL(blob);
    let openedTab: Window | null = null;

    try {
      openedTab = window.open(url, '_blank');
    } catch {
      this.revokeObjectUrl(url);
      this.toastService.error("Erreur lors de l'ouverture du PDF.");
      return;
    }

    if (!openedTab) {
      try {
        this.triggerBlobDownload(url, `programme_matiere_${subjectId}.pdf`);
      } finally {
        this.revokeObjectUrl(url);
      }
      return;
    }

    try {
      openedTab.opener = null;
    } catch {
      // Ignore read-only opener implementations in restricted environments
    }

    // Defer revocation so the new browser tab has time to load the blob URL while guaranteeing cleanup
    const timerId = setTimeout(
      () => this.revokeObjectUrl(url),
      SubjectList.PDF_OBJECT_URL_REVOKE_DELAY_MS
    );
    this.pendingObjectUrls.set(url, timerId);
  }

  private triggerBlobDownload(url: string, filename: string): void {
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    document.body.appendChild(link);
    try {
      link.click();
    } finally {
      document.body.removeChild(link);
    }
  }

  private revokeObjectUrl(url: string): void {
    const timerId = this.pendingObjectUrls.get(url);
    if (timerId !== undefined) {
      clearTimeout(timerId);
      this.pendingObjectUrls.delete(url);
    }
    window.URL.revokeObjectURL(url);
  }

  private revokeAllPendingObjectUrls(): void {
    for (const url of Array.from(this.pendingObjectUrls.keys())) {
      this.revokeObjectUrl(url);
    }
  }

  // --- Status Changes ---
  public promptStatusChange(subjectId: number | undefined, newStatus: 'ACTIVE' | 'ARCHIVED'): void {
    if (subjectId) this.confirmModalState.set({isOpen: true, subjectId, newStatus});
  }

  public closeConfirmModal(): void {
    if (!this.isUpdatingStatus()) {
      this.confirmModalState.set({isOpen: false, subjectId: null, newStatus: null});
    }
  }

  public confirmStatusChange(): void {
    const state = this.confirmModalState();
    if (!state.subjectId || !state.newStatus) return;

    this.isUpdatingStatus.set(true);
    this.subjectApiService
      .changeSubjectStatus(state.subjectId, state.newStatus)
      .pipe(
        finalize(() => {
          this.isUpdatingStatus.set(false);
          this.closeConfirmModal();
        })
      )
      .subscribe({
        next: () => this.fetchSubjectsFromApi(),
        error: (err: HttpErrorResponse) =>
          this.toastService.error(
            this.resolveBackendErrorMessage(err, 'Impossible de changer le statut.')
          )
      });
  }

  // --- Draft Deletion ---
  public promptDeleteSubject(subject: SubjectResponse): void {
    if (!subject.id || subject.status !== 'DRAFT') {
      return;
    }
    this.deleteModalState.set({
      isOpen: true,
      subjectId: subject.id,
      subjectName: subject.name ?? ''
    });
  }

  public closeDeleteModal(): void {
    if (!this.isDeleting()) {
      this.deleteModalState.set({isOpen: false, subjectId: null, subjectName: ''});
    }
  }

  public confirmDeleteSubject(): void {
    const state = this.deleteModalState();
    if (!state.subjectId) return;

    this.isDeleting.set(true);
    this.subjectApiService
      .deleteSubject(state.subjectId)
      .pipe(
        finalize(() => {
          this.isDeleting.set(false);
          this.closeDeleteModal();
        })
      )
      .subscribe({
        next: () => {
          if (this.subjects().length === 1 && this.currentPage() > 0) {
            this.currentPage.set(this.currentPage() - 1);
          }
          this.fetchSubjectsFromApi();
        },
        error: (err: HttpErrorResponse) =>
          this.toastService.error(
            this.resolveBackendErrorMessage(err, 'Impossible de supprimer cette matière.')
          )
      });
  }

  // --- UI Filters ---
  public onSearchChange(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.searchTerm.set(value);
    this.searchInput$.next(value);
  }

  public onFilterSpecialtyChange(event: Event): void {
    this.filterSpecialtyId.set(Number((event.target as HTMLSelectElement).value));
    this.currentPage.set(0);
    this.fetchSubjectsFromApi();
  }

  public onFilterLevelChange(event: Event): void {
    const levelId = Number((event.target as HTMLSelectElement).value);
    this.filterLevelId.set(levelId);
    this.filterSpecialtyId.set(0);
    this.currentPage.set(0);
    this.fetchSubjectsFromApi();

    if (levelId > 0) {
      this.isFilterTrainingsLoading.set(true);
      this.trainingApiService
        .getOngoingTrainingsByLevel(levelId)
        .pipe(finalize(() => this.isFilterTrainingsLoading.set(false)))
        .subscribe({
          next: (res: ApiResponseListTrainingResponse) => this.filterTrainings.set(res?.data ?? []),
          error: () => this.filterTrainings.set([])
        });
    } else {
      this.filterTrainings.set([]);
    }
  }

  // --- Modal Form Actions ---
  public openCreateModal(): void {
    this.editingSubject.set(null);
    this.subjectForm.reset({
      name: '',
      code: '',
      description: '',
      levelId: 0,
      trainingId: 0,
      defaultCoefficient: 1,
      theoryHours: 0,
      practicalHours: 0
    });

    this.subjectForm.controls.code.enable();
    this.subjectForm.controls.levelId.enable();
    this.subjectForm.controls.trainingId.disable();

    this.availableTrainings.set([]);
    this.modalErrorMessage.set(null);
    this.isModalOpen.set(true);
  }

  public openEditModal(subject: SubjectResponse): void {
    if (subject.status === 'ARCHIVED') {
      this.toastService.error('Une matière archivée ne peut pas être modifiée.');
      return;
    }

    this.editingSubject.set(subject);

    this.subjectForm.patchValue({
      name: subject.name,
      code: subject.code,
      description: subject.description ?? '',
      trainingId: subject.trainingId,
      defaultCoefficient: subject.defaultCoefficient,
      theoryHours: subject.theoryHours,
      practicalHours: subject.practicalHours
    });

    // In edit mode, levelId is not necessarily tracked directly if the API doesn't return it,
    // but we disable structural selections according to your original business logic
    this.subjectForm.controls.code.disable();
    this.subjectForm.controls.levelId.disable();
    this.subjectForm.controls.trainingId.disable();
    this.subjectForm.markAsPristine();
    this.subjectForm.markAsUntouched();

    this.modalErrorMessage.set(null);
    this.isModalOpen.set(true);
  }

  public normalizeCodeInput(): void {
    const codeControl = this.subjectForm.controls.code;
    if (codeControl.disabled) {
      return;
    }

    const normalized = codeControl.value.trim().toUpperCase();
    if (normalized !== codeControl.value) {
      codeControl.setValue(normalized);
    }
  }

  public isNameControlInvalid(): boolean {
    this.formEvents();
    const control = this.subjectForm.controls.name;
    return (control.invalid && control.touched) || control.hasError('notUnique');
  }

  public getNameAriaDescribedBy(): string | null {
    this.formEvents();
    return this.isNameControlInvalid() ? 'subject-name-error' : null;
  }

  public isDescriptionControlInvalid(): boolean {
    this.formEvents();
    const control = this.subjectForm.controls.description;
    return control.invalid && control.touched;
  }

  public getDescriptionAriaDescribedBy(): string | null {
    this.formEvents();
    return this.isDescriptionControlInvalid() ? 'subject-description-error' : null;
  }

  public isCodeControlInvalid(): boolean {
    this.formEvents();
    const control = this.subjectForm.controls.code;
    return (control.invalid && control.touched) || control.hasError('notUnique');
  }

  public getCodeAriaDescribedBy(): string | null {
    this.formEvents();
    const ids: string[] = [];
    if (!this.isEditMode()) {
      ids.push('subject-code-hint');
    }
    if (this.isCodeControlInvalid()) {
      ids.push('subject-code-error');
    }
    return ids.length > 0 ? ids.join(' ') : null;
  }

  public isCoefficientControlInvalid(): boolean {
    this.formEvents();
    const control = this.subjectForm.controls.defaultCoefficient;
    return control.invalid && control.touched;
  }

  public getCoefficientAriaDescribedBy(): string | null {
    this.formEvents();
    return this.isCoefficientControlInvalid() ? 'default-coefficient-error' : null;
  }

  public shouldShowTotalHoursError(): boolean {
    this.formEvents();
    const theory = this.subjectForm.controls.theoryHours;
    const practical = this.subjectForm.controls.practicalHours;
    return (
      this.subjectForm.hasError('totalHoursInvalid') &&
      (theory.touched || practical.touched)
    );
  }

  public isHoursControlInvalid(controlName: 'theoryHours' | 'practicalHours'): boolean {
    this.formEvents();
    const control = this.subjectForm.controls[controlName];
    return (control.invalid && control.touched) || this.shouldShowTotalHoursError();
  }

  public getHoursAriaDescribedBy(controlName: 'theoryHours' | 'practicalHours'): string | null {
    this.formEvents();
    const ids: string[] = [];
    const control = this.subjectForm.controls[controlName];

    if (control.invalid && control.touched) {
      ids.push(controlName === 'theoryHours' ? 'theory-hours-error' : 'practical-hours-error');
    }
    if (this.shouldShowTotalHoursError()) {
      ids.push('hours-total-error');
    }

    return ids.length > 0 ? ids.join(' ') : null;
  }

  public closeModal(): void {
    this.isModalOpen.set(false);
  }

  public onSubmitModal(): void {
    if (this.subjectForm.invalid) {
      this.subjectForm.markAllAsTouched();
      return;
    }

    this.isSubmitting.set(true);
    this.modalErrorMessage.set(null);

    const formValue = this.subjectForm.getRawValue();

    const apiCall = this.isEditMode()
      ? this.subjectApiService.updateSubject(this.editingSubject()!.id!, {
          name: formValue.name,
          description: formValue.description.trim(),
          defaultCoefficient: formValue.defaultCoefficient,
          theoryHours: formValue.theoryHours,
          practicalHours: formValue.practicalHours
        } satisfies SubjectUpdateRequest)
      : this.subjectApiService.createSubject({
          name: formValue.name,
          code: formValue.code.trim().toUpperCase(),
          trainingId: formValue.trainingId,
          defaultCoefficient: formValue.defaultCoefficient,
          theoryHours: formValue.theoryHours,
          practicalHours: formValue.practicalHours,
          description: formValue.description.trim()
        } satisfies SubjectRequest);

    apiCall.pipe(finalize(() => this.isSubmitting.set(false))).subscribe({
      next: () => {
        const isCreating = !this.isEditMode();
        this.closeModal();
        if (isCreating) {
          this.currentPage.set(0);
        }
        this.fetchSubjectsFromApi();
      },
      error: (err: HttpErrorResponse) => {
        const messageKey = err.error?.message;
        if (messageKey === 'SUBJECT_CODE_ALREADY_EXISTS') {
          this.modalErrorMessage.set(
            'Le code saisi existe déjà. Veuillez utiliser un code unique.'
          );
          this.subjectForm.controls.code.markAsTouched();
          this.subjectForm.controls.code.setErrors({notUnique: true});
        } else if (messageKey === 'SUBJECT_NAME_ALREADY_EXISTS_IN_TRAINING') {
          this.modalErrorMessage.set(
            this.translateBackendErrorKey(messageKey) ??
              'Une matière avec ce nom existe déjà dans cette formation.'
          );
          this.subjectForm.controls.name.markAsTouched();
          this.subjectForm.controls.name.setErrors({notUnique: true});
        } else {
          const resolvedMessage = this.resolveBackendErrorMessage(
            err,
            'Une erreur inattendue est survenue.'
          );
          this.modalErrorMessage.set(resolvedMessage);
          this.applyFieldServerErrors(err);
        }
      }
    });
  }

  private applyFieldServerErrors(err: HttpErrorResponse): void {
    const errors = err.error?.errors;
    if (!Array.isArray(errors)) {
      return;
    }

    const fieldFallbacks: Record<'code' | 'name' | 'defaultCoefficient', string> = {
      code: 'Code matière invalide.',
      name: 'Nom de matière invalide.',
      defaultCoefficient: 'Coefficient par défaut invalide.'
    };

    for (const detail of errors) {
      const field = detail?.field as keyof typeof fieldFallbacks | undefined;
      if (field && field in fieldFallbacks) {
        const msg = this.translateBackendErrorKey(detail.message) ?? fieldFallbacks[field];
        const control = this.subjectForm.controls[field];
        control.markAsTouched();
        control.setErrors({serverError: msg});
      }
    }
  }

  private translateBackendErrorKey(key: string | undefined): string | null {
    if (!key) {
      return null;
    }
    return SubjectList.BACKEND_ERROR_MESSAGES[key] ?? null;
  }

  private resolveBackendErrorMessage(err: HttpErrorResponse, fallback: string): string {
    const directMessage =
      this.translateBackendErrorKey(err.error?.message) ??
      this.translateBackendErrorKey(err.error?.errorCode);
    if (directMessage) {
      return directMessage;
    }

    const errors = err.error?.errors;
    if (Array.isArray(errors)) {
      for (const detail of errors) {
        const translated = this.translateBackendErrorKey(detail?.message);
        if (translated) {
          return translated;
        }
      }
    }

    return fallback;
  }
}
