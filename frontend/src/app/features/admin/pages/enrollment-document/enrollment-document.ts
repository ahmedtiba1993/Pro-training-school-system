import { Component, ElementRef, computed, effect, inject, signal, OnInit } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators
} from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { finalize } from 'rxjs';
import {
  ApiResponseListEnrollmentDocumentResponse,
  ApiResponseListLevelResponse,
  ApiResponseVoid,
  EnrollmentDocumentControllerService,
  LevelControllerService,
  EnrollmentDocumentResponse,
  EnrollmentDocumentRequest,
  ErrorDetail,
  LevelResponse,
  LevelSummaryResponse
} from '../../../../core/api';
import { ToastService } from '../../../../shared/services/toast.service';

/** Rejects whitespace-only strings so client validation aligns with backend `@NotBlank`. */
function nonBlankValidator(control: AbstractControl): ValidationErrors | null {
  const value = control.value;
  if (typeof value === 'string' && value.length > 0 && value.trim().length === 0) {
    return { required: true };
  }
  return null;
}

/** Validates that `levelIds` is a non-empty array of finite numeric IDs (no null/undefined elements). */
function validLevelIdsValidator(control: AbstractControl): ValidationErrors | null {
  const value = control.value;
  if (!Array.isArray(value) || value.length === 0) {
    return { required: true };
  }
  const hasInvalidElement = value.some(id => typeof id !== 'number' || !Number.isFinite(id));
  return hasInvalidElement ? { invalidElement: true } : null;
}

@Component({
  selector: 'app-enrollment-document',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './enrollment-document.html',
  styleUrl: './enrollment-document.css',
  host: {
    '(document:keydown.escape)': 'onEscapeKey()'
  }
})
export class EnrollmentDocumentComponent implements OnInit {
  // Service and utility injections
  private readonly documentService = inject(EnrollmentDocumentControllerService);
  private readonly levelService = inject(LevelControllerService);
  private readonly toastService = inject(ToastService);
  private readonly fb = inject(FormBuilder);
  private readonly hostRef = inject<ElementRef<HTMLElement>>(ElementRef);

  // Reactive signals (component state)
  documents = signal<EnrollmentDocumentResponse[]>([]);
  levels = signal<LevelResponse[]>([]);
  levelsLoaded = signal<boolean>(false);

  isLoading = signal<boolean>(false);
  isSubmitting = signal<boolean>(false);
  isExporting = signal<boolean>(false);
  isExportDropdownOpen = signal<boolean>(false);
  isModalOpen = signal<boolean>(false);

  // Track currently edited document and trigger element for modal focus restoration
  selectedDocId = signal<number | null>(null);
  private lastFocusedElement: HTMLElement | null = null;

  constructor() {
    let wasModalOpen = false;
    effect(() => {
      const isOpen = this.isModalOpen();
      if (isOpen && !wasModalOpen) {
        queueMicrotask(() => this.focusModalEntry());
      } else if (!isOpen && wasModalOpen) {
        const returnTarget = this.lastFocusedElement;
        this.lastFocusedElement = null;
        if (returnTarget && returnTarget.isConnected) {
          queueMicrotask(() => returnTarget.focus());
        }
      }
      wasModalOpen = isOpen;
    });
  }

  // Computed state
  isEditMode = computed(() => this.selectedDocId() !== null);
  activeLevelIds = computed(() => new Set(this.sanitizeLevelIds(this.levels().map(l => l.id))));
  totalDocuments = computed(() => this.documents().length);
  mandatoryDocuments = computed(() => this.documents().filter(doc => doc.mandatory).length);
  activeDocuments = computed(() => this.documents().filter(doc => doc.isActive).length);

  // Status toggle in-progress tracking
  togglingDocIds = signal<Set<number>>(new Set());

  // Reactive form
  documentForm = this.fb.nonNullable.group({
    code: [
      '',
      [
        Validators.required,
        nonBlankValidator,
        Validators.minLength(2),
        Validators.maxLength(50),
        Validators.pattern(/^\s*[a-zA-Z0-9][a-zA-Z0-9_\s]*$/)
      ]
    ],
    label: ['', [Validators.required, nonBlankValidator, Validators.minLength(3), Validators.maxLength(255)]],
    labelAr: ['', [Validators.required, nonBlankValidator, Validators.minLength(3), Validators.maxLength(255)]],
    quantity: [1, [Validators.required, Validators.min(1), Validators.max(20)]],
    nature: [
      EnrollmentDocumentRequest.NatureEnum.Original as EnrollmentDocumentRequest.NatureEnum,
      Validators.required
    ],
    condition: [
      EnrollmentDocumentRequest.ConditionEnum.AllRegistrations as EnrollmentDocumentRequest.ConditionEnum,
      Validators.required
    ],
    levelIds: [[] as number[], [validLevelIdsValidator]],
    mandatory: [true, Validators.required]
  });
  private readonly formEvents = toSignal(this.documentForm.events, { initialValue: null });
  isSubmitDisabled = computed(() => {
    this.formEvents();
    return this.isSubmitting() || this.documentForm.invalid;
  });

  // OpenAPI enum options & UI label dictionaries
  readonly natureOptions = Object.values(EnrollmentDocumentRequest.NatureEnum);
  readonly conditionOptions = Object.values(EnrollmentDocumentRequest.ConditionEnum);

  readonly natureLabels: Record<EnrollmentDocumentRequest.NatureEnum, string> = {
    [EnrollmentDocumentRequest.NatureEnum.Original]: 'Original',
    [EnrollmentDocumentRequest.NatureEnum.SimpleCopy]: 'Copie simple',
    [EnrollmentDocumentRequest.NatureEnum.CertifiedCopy]: 'Copie conforme',
    [EnrollmentDocumentRequest.NatureEnum.PhysicalFormat]: 'Format physique'
  };

  readonly conditionLabels: Record<EnrollmentDocumentRequest.ConditionEnum, string> = {
    [EnrollmentDocumentRequest.ConditionEnum.AllRegistrations]: 'Général (Tous)',
    [EnrollmentDocumentRequest.ConditionEnum.ForeignStudent]: 'Étudiants Étrangers',
    [EnrollmentDocumentRequest.ConditionEnum.AdultStudent]: 'Majeurs uniquement'
  };

  readonly errorMessages: Record<string, string> = {
    DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_ALREADY_EXISTS: 'Un document avec ce libellé existe déjà.',
    DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_AR_ALREADY_EXISTS:
      'Un document avec ce libellé en arabe existe déjà.',
    DOCUMENT_LABEL_ALREADY_EXISTS: 'Un document avec ce libellé existe déjà.',
    DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_ALREADY_EXISTS: 'Un document avec ce code existe déjà.',
    DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_IMMUTABLE: 'Le code du document ne peut pas être modifié.',
    DOCUMENTS_ENROLLMENT_DOCUMENT_NOT_FOUND: 'Le document demandé est introuvable.',
    DOCUMENT_NOT_FOUND: 'Le document demandé est introuvable.',
    DOCUMENTS_LEVEL_NOT_FOUND: 'Un ou plusieurs niveaux sélectionnés sont introuvables.',
    DOCUMENTS_LEVEL_NOT_ACTIVE: 'Un ou plusieurs niveaux sélectionnés sont désactivés.',
    DOCUMENTS_LEVEL_IDS_REQUIRED: 'Sélectionnez au moins un niveau.',
    DOCUMENTS_LEVEL_ID_REQUIRED: 'Chaque niveau sélectionné doit être valide.',
    DOCUMENTS_LABEL_REQUIRED: 'Le nom du document est requis.',
    DOCUMENTS_LABEL_SIZE_EXCEEDED: 'Le nom du document ne doit pas dépasser 255 caractères.',
    DOCUMENTS_LABEL_AR_REQUIRED: 'Le nom du document en arabe est requis.',
    DOCUMENTS_LABEL_AR_SIZE_EXCEEDED:
      'Le nom du document en arabe ne doit pas dépasser 255 caractères.',
    DOCUMENTS_CODE_REQUIRED: 'Le code du document est requis.',
    DOCUMENTS_CODE_SIZE_EXCEEDED: 'Le code ne doit pas dépasser 50 caractères.',
    DOCUMENTS_CODE_INVALID_FORMAT:
      'Le code doit commencer par une lettre ou un chiffre et ne contenir que des lettres, des chiffres et des underscores.',
    DOCUMENTS_QUANTITY_REQUIRED: 'La quantité est requise.',
    DOCUMENTS_QUANTITY_MUST_BE_POSITIVE: 'La quantité doit être strictement positive.',
    DOCUMENTS_QUANTITY_MAX_EXCEEDED: 'La quantité ne doit pas dépasser 20.',
    DOCUMENTS_NATURE_REQUIRED: 'La nature du document est requise.',
    DOCUMENTS_CONDITION_REQUIRED: 'La condition du document est requise.',
    DOCUMENTS_MANDATORY_REQUIRED: 'Le caractère obligatoire du document est requis.',
    ERR_JSON_PARSE: 'Les données envoyées sont invalides ou mal formées.'
  };

  private readonly fieldErrorMessages: Record<string, Partial<Record<string, string>>> = {
    code: {
      required: 'Le code du document est requis.',
      minlength: 'Le code doit contenir au moins 2 caractères.',
      maxlength: 'Le code ne doit pas dépasser 50 caractères.',
      pattern:
        'Le code doit commencer par une lettre ou un chiffre et ne contenir que des lettres, chiffres, espaces ou underscores.'
    },
    label: {
      required: 'Le nom du document est requis.',
      minlength: 'Le nom doit contenir au moins 3 caractères.',
      maxlength: 'Le nom du document ne doit pas dépasser 255 caractères.'
    },
    labelAr: {
      required: 'Le nom du document en arabe est requis.',
      minlength: 'Le nom en arabe doit contenir au moins 3 caractères.',
      maxlength: 'Le nom du document en arabe ne doit pas dépasser 255 caractères.'
    },
    quantity: {
      required: 'La quantité est requise.',
      min: "La quantité doit être d'au moins 1.",
      max: 'La quantité ne doit pas dépasser 20.'
    }
  };

  ngOnInit(): void {
    this.loadDocuments();
    this.loadLevels();
  }

  loadDocuments(): void {
    this.isLoading.set(true);
    this.documentService
      .getAllDocuments()
      .pipe(finalize(() => this.isLoading.set(false)))
      .subscribe({
        next: (response: ApiResponseListEnrollmentDocumentResponse) => {
          this.documents.set(Array.isArray(response.data) ? response.data : []);
        },
        error: () => this.toastService.error('Erreur lors du chargement des documents')
      });
  }

  loadLevels(): void {
    this.levelService.getActiveLevels().subscribe({
      next: (response: ApiResponseListLevelResponse) => {
        const list: LevelResponse[] = Array.isArray(response.data) ? response.data : [];
        this.levels.set(list.filter(level => level.isActive !== false));
        this.levelsLoaded.set(true);
      },
      error: () => this.toastService.error('Impossible de charger les niveaux')
    });
  }

  getActiveLevelsForDocument(doc: EnrollmentDocumentResponse): LevelSummaryResponse[] {
    const docLevels = doc.levels ?? [];
    if (!this.levelsLoaded()) {
      return docLevels;
    }
    const activeIds = this.activeLevelIds();
    return docLevels.filter(level => level.id != null && activeIds.has(level.id));
  }

  toggleExportDropdown(): void {
    this.isExportDropdownOpen.update(open => !open);
  }

  exportArabicPdf(level?: LevelResponse): void {
    this.isExporting.set(true);
    this.isExportDropdownOpen.set(false);

    const levelId = level?.id;

    this.documentService
      .exportArabicForm(levelId, 'body', false, {
        httpHeaderAccept: 'application/pdf' as unknown as 'application/json'
      })
      .pipe(finalize(() => this.isExporting.set(false)))
      .subscribe({
        next: (response: Blob | string) => {
          const blob =
            response instanceof Blob
              ? response
              : new Blob([response], { type: 'application/pdf' });
          const url = window.URL.createObjectURL(blob);

          const now = new Date();
          const timestamp = now
            .toISOString()
            .replace(/T/, '_')
            .replace(/:/g, '-')
            .slice(0, 19);

          const levelSuffix = level?.code ? `_${level.code}` : '_tous_niveaux';
          const link = document.createElement('a');
          link.href = url;
          link.download = `fiche_inscription${levelSuffix}_${timestamp}.pdf`;

          document.body.appendChild(link);
          link.click();
          document.body.removeChild(link);

          window.URL.revokeObjectURL(url);
          this.toastService.success('Fichier PDF téléchargé avec succès');
        },
        error: (err: HttpErrorResponse) => {
          console.error('Erreur Export PDF:', err);
          this.handleBackendError(err, 'Erreur lors du téléchargement du fichier PDF');
        }
      });
  }

  openModal(doc?: EnrollmentDocumentResponse): void {
    if (!this.isModalOpen()) {
      const active = this.hostRef.nativeElement.ownerDocument?.activeElement;
      this.lastFocusedElement = active instanceof HTMLElement ? active : null;
    }

    if (doc) {
      // EDIT MODE
      this.selectedDocId.set(doc.id!);
      const extractedLevelIds = this.sanitizeLevelIds(
        this.getActiveLevelsForDocument(doc).map(l => l.id)
      );

      this.documentForm.patchValue({
        code: doc.code ?? '',
        label: doc.label ?? '',
        labelAr: doc.labelAr || '',
        quantity: doc.quantity ?? 1,
        nature: doc.nature ?? EnrollmentDocumentRequest.NatureEnum.Original,
        condition: doc.condition ?? EnrollmentDocumentRequest.ConditionEnum.AllRegistrations,
        levelIds: extractedLevelIds,
        mandatory: doc.mandatory ?? true
      });
      this.documentForm.get('code')?.disable();
    } else {
      // CREATE MODE
      this.selectedDocId.set(null);
      // Enable the field for a new document
      this.documentForm.get('code')?.enable();

      this.documentForm.reset({
        code: '',
        label: '',
        labelAr: '',
        quantity: 1,
        nature: EnrollmentDocumentRequest.NatureEnum.Original,
        condition: EnrollmentDocumentRequest.ConditionEnum.AllRegistrations,
        levelIds: [],
        mandatory: true
      });
    }
    this.isModalOpen.set(true);
  }

  closeModal(): void {
    this.isModalOpen.set(false);
    this.selectedDocId.set(null);
  }

  onEscapeKey(): void {
    if (this.isModalOpen()) {
      this.closeModal();
      return;
    }
    if (this.isExportDropdownOpen()) {
      this.isExportDropdownOpen.set(false);
    }
  }

  private focusModalEntry(): void {
    if (!this.isModalOpen()) {
      return;
    }
    const root = this.hostRef.nativeElement;
    const preferredSelector = this.isEditMode() ? '#doc-label' : '#doc-code';
    const target =
      (root.querySelector(preferredSelector) as HTMLElement | null) ??
      (root.querySelector('[role="dialog"]') as HTMLElement | null);
    target?.focus();
  }

  onSubmit(): void {
    if (this.documentForm.invalid || this.isSubmitting()) {
      this.documentForm.markAllAsTouched();
      if (this.documentForm.invalid) {
        this.toastService.error('Veuillez remplir correctement tous les champs obligatoires');
        this.focusFirstInvalidField();
      }
      return;
    }

    // Use getRawValue() to retrieve all controls consistently (including disabled `code` in edit mode).
    const raw = this.documentForm.getRawValue();
    const sanitizedLevelIds = this.sanitizeLevelIds(raw.levelIds);
    if (sanitizedLevelIds.length === 0) {
      this.documentForm.get('levelIds')?.setValue([]);
      this.documentForm.get('levelIds')?.markAsTouched();
      this.toastService.error('Veuillez remplir correctement tous les champs obligatoires');
      return;
    }

    this.isSubmitting.set(true);

    const requestPayload: EnrollmentDocumentRequest = {
      code: raw.code,
      label: raw.label,
      labelAr: raw.labelAr,
      quantity: raw.quantity,
      nature: raw.nature,
      condition: raw.condition,
      levelIds: sanitizedLevelIds as unknown as Set<number>,
      mandatory: raw.mandatory
    };

    if (this.isEditMode()) {
      this.documentService
        .updateDocument(this.selectedDocId()!, requestPayload)
        .pipe(finalize(() => this.isSubmitting.set(false)))
        .subscribe({
          next: () => {
            this.toastService.success('Document mis à jour avec succès');
            this.closeModal();
            this.loadDocuments();
          },
          error: (err: HttpErrorResponse) => {
            this.handleBackendError(err, 'Erreur lors de la mise à jour');
          }
        });
    } else {
      this.documentService
        .createDocument(requestPayload)
        .pipe(finalize(() => this.isSubmitting.set(false)))
        .subscribe({
          next: () => {
            this.toastService.success('Document ajouté avec succès');
            this.closeModal();
            this.loadDocuments();
          },
          error: (err: HttpErrorResponse) => {
            this.handleBackendError(err, "Erreur lors de l'enregistrement");
          }
        });
    }
  }

  /**
   * Centralizes and maps backend technical error messages to user-friendly notifications.
   * Decodes Blob error payloads (e.g., from responseType: 'blob' endpoints) before processing.
   */
  handleBackendError(err: unknown, fallbackMessage: string): void {
    const { status, error: rawError } = this.extractHttpError(err);

    if (this.isBlobError(rawError)) {
      const mimeType = (rawError.type ?? '').toLowerCase();
      const isTextualBlob = !mimeType || mimeType.includes('json') || mimeType.includes('text');

      if (!isTextualBlob) {
        this.toastService.error(fallbackMessage);
        return;
      }

      this.readBlobAsText(rawError)
        .then((text) => {
          try {
            const parsedBody: unknown = JSON.parse(text);
            this.processErrorBody(status, parsedBody, fallbackMessage);
          } catch {
            this.toastService.error(fallbackMessage);
          }
        })
        .catch(() => {
          this.toastService.error(fallbackMessage);
        });
      return;
    }

    this.processErrorBody(status, rawError, fallbackMessage);
  }

  private extractHttpError(err: unknown): { status?: number; error?: unknown } {
    if (err instanceof HttpErrorResponse) {
      return { status: err.status, error: err.error };
    }
    if (err && typeof err === 'object') {
      const candidate = err as { status?: unknown; error?: unknown };
      return {
        status: typeof candidate.status === 'number' ? candidate.status : undefined,
        error: candidate.error
      };
    }
    return {};
  }

  private isBlobError(value: unknown): value is Blob {
    return (
      (typeof Blob !== 'undefined' && value instanceof Blob) ||
      Object.prototype.toString.call(value) === '[object Blob]'
    );
  }

  private readBlobAsText(blob: Blob): Promise<string> {
    if (typeof blob.text === 'function') {
      return blob.text();
    }

    if (typeof FileReader !== 'undefined') {
      return new Promise<string>((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(typeof reader.result === 'string' ? reader.result : '');
        reader.onerror = () => reject(reader.error);
        reader.readAsText(blob);
      });
    }

    return Promise.reject(new Error('Blob text reading is unavailable'));
  }

  private processErrorBody(
    status: number | undefined,
    rawBody: unknown,
    fallbackMessage: string
  ): void {
    const errorBody: ApiResponseVoid | undefined =
      rawBody && typeof rawBody === 'object' ? (rawBody as ApiResponseVoid) : undefined;

    const translatedMessage =
      (errorBody?.message && this.errorMessages[errorBody.message]) ||
      (errorBody?.errorCode && this.errorMessages[errorBody.errorCode]);

    if (errorBody?.errors && Array.isArray(errorBody.errors) && errorBody.errors.length > 0) {
      errorBody.errors.forEach((e: ErrorDetail) => {
        const msg = (e.message && this.errorMessages[e.message]) || e.message || fallbackMessage;
        const controlName = e.field ? e.field.replace(/\[.*\]$/, '') : undefined;
        const control = controlName ? this.documentForm.get(controlName) : null;
        if (control) {
          control.setErrors({ ...(control.errors ?? {}), serverError: msg });
          control.markAsTouched();
        }
        this.toastService.error(msg);
      });
      return;
    }

    if (translatedMessage) {
      this.toastService.error(translatedMessage);
      return;
    }

    if (status === 409) {
      this.toastService.error('Un conflit est survenu : ce document existe déjà.');
      return;
    }

    if (errorBody?.message) {
      this.toastService.error(errorBody.message);
      return;
    }

    this.toastService.error(fallbackMessage);
  }

  isFieldInvalid(controlName: string): boolean {
    this.formEvents();
    const control = this.documentForm.get(controlName);
    return !!(control && control.invalid && control.touched);
  }

  getFieldErrorMessage(controlName: string): string | null {
    this.formEvents();
    const control = this.documentForm.get(controlName);
    if (!control || !control.invalid || !control.touched) {
      return null;
    }

    const serverError = control.getError('serverError');
    if (typeof serverError === 'string' && serverError.length > 0) {
      return serverError;
    }

    const messages = this.fieldErrorMessages[controlName];
    if (!messages) {
      return null;
    }

    const errorPriority = ['required', 'minlength', 'maxlength', 'pattern', 'min', 'max'];
    for (const key of errorPriority) {
      if (control.hasError(key) && messages[key]) {
        return messages[key]!;
      }
    }

    return null;
  }

  private focusFirstInvalidField(): void {
    const fieldOrder = ['code', 'label', 'labelAr', 'quantity', 'nature', 'condition'];
    const firstInvalidName = fieldOrder.find(name => this.documentForm.get(name)?.invalid);
    if (firstInvalidName) {
      const element = this.hostRef.nativeElement.querySelector(
        `[formControlName="${firstInvalidName}"]`
      ) as HTMLElement | null;
      element?.focus();
      return;
    }

    if (this.documentForm.get('levelIds')?.invalid) {
      const firstCheckbox = this.hostRef.nativeElement.querySelector(
        'input[id^="doc-level-"]'
      ) as HTMLElement | null;
      firstCheckbox?.focus();
    }
  }

  // Level selection handlers
  onLevelChange(event: Event, levelId?: number | null): void {
    if (typeof levelId !== 'number' || !Number.isFinite(levelId)) {
      return;
    }
    const checkbox = event.target as HTMLInputElement;
    const currentLevelIds = this.sanitizeLevelIds(this.documentForm.get('levelIds')?.value);
    const nextLevelIds = checkbox.checked
      ? Array.from(new Set([...currentLevelIds, levelId]))
      : currentLevelIds.filter(id => id !== levelId);
    this.documentForm.patchValue({ levelIds: nextLevelIds });
    this.documentForm.get('levelIds')?.markAsTouched();
  }

  isLevelSelected(levelId?: number | null): boolean {
    if (typeof levelId !== 'number' || !Number.isFinite(levelId)) {
      return false;
    }
    const currentLevelIds = this.sanitizeLevelIds(this.documentForm.get('levelIds')?.value);
    return currentLevelIds.includes(levelId);
  }

  private sanitizeLevelIds(ids: unknown): number[] {
    if (!Array.isArray(ids)) {
      return [];
    }
    return Array.from(
      new Set(ids.filter((id): id is number => typeof id === 'number' && Number.isFinite(id)))
    );
  }

  isToggling(docId?: number): boolean {
    return docId !== undefined && docId !== null ? this.togglingDocIds().has(docId) : false;
  }

  toggleDocumentStatus(doc: EnrollmentDocumentResponse): void {
    if (!doc.id || this.isToggling(doc.id)) {
      return;
    }

    const docId = doc.id;
    const newStatus = !doc.isActive;

    this.togglingDocIds.update(set => new Set(set).add(docId));

    this.documentService
      .updateDocumentStatus(docId, newStatus)
      .pipe(
        finalize(() => {
          this.togglingDocIds.update(set => {
            const next = new Set(set);
            next.delete(docId);
            return next;
          });
        })
      )
      .subscribe({
        next: () => {
          this.toastService.success(`Document ${newStatus ? 'activé' : 'désactivé'} avec succès`);
          this.documents.update(docs =>
            docs.map(d => (d.id === docId ? { ...d, isActive: newStatus } : d))
          );
        },
        error: (err: HttpErrorResponse) => {
          this.handleBackendError(err, 'Erreur lors du changement de statut');
        }
      });
  }
}
