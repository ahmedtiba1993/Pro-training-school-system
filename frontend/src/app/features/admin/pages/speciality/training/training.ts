import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import {
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  Validators
} from '@angular/forms';
import { Observable } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { ToastService } from '../../../../../shared/services/toast.service';
import {
  TrainingControllerService,
  LevelControllerService,
  SpecialtyControllerService,
  SpecialtyResponse,
  LevelResponse,
  TrainingResponse,
  TrainingRequest,
  TrainingTypeCountResponse,
  ApiResponsePageResponseTrainingResponse,
  ApiResponseListTrainingTypeCountResponse,
  ApiResponseListLevelResponse,
  ApiResponseListSpecialtyResponse,
  ApiResponseLong,
  Pageable
} from '../../../../../core/api';
import { PaginationComponent } from '../../../../../shared/components/pagination/pagination';

@Component({
  selector: 'app-training',
  standalone: true,
  imports: [ReactiveFormsModule, PaginationComponent],
  templateUrl: './training.html',
  styleUrl: './training.css'
})
export class Training implements OnInit {
  private trainingService = inject(TrainingControllerService);
  private levelService = inject(LevelControllerService);
  private specialtyService = inject(SpecialtyControllerService);
  private toastService = inject(ToastService);
  private fb = inject(FormBuilder);
  private destroyRef = inject(DestroyRef);

  trainings = signal<TrainingResponse[]>([]);
  levels = signal<LevelResponse[]>([]);
  specialties = signal<SpecialtyResponse[]>([]);

  isLoading = signal<boolean>(true);
  isModalOpen = signal<boolean>(false);
  isSubmitting = signal<boolean>(false);

  editingTrainingId = signal<number | null>(null);
  viewingTraining = signal<TrainingResponse | null>(null);
  isRestrictedEdit = signal<boolean>(false);

  // --- STATUS MANAGEMENT ---
  isStatusModalOpen = signal<boolean>(false);
  trainingForStatus = signal<TrainingResponse | null>(null);
  statusControl = this.fb.control<TrainingResponse.StatusEnum | ''>('', {
    validators: [Validators.required],
    nonNullable: true
  });

  availableStatuses = signal<{ value: TrainingResponse.StatusEnum; label: string }[]>([
    { value: TrainingResponse.StatusEnum.Active, label: 'Actif' },
    { value: TrainingResponse.StatusEnum.Suspended, label: 'Suspendu' },
    { value: TrainingResponse.StatusEnum.Archived, label: 'Archivé' }
  ]);

  currentPage = signal<number>(0);
  pageSize = signal<number>(5);
  totalElements = signal<number>(0);

  trainingStats = signal<Record<'ACCREDITED' | 'CONTINUOUS' | 'ACCELERATED', number>>({
    ACCREDITED: 0,
    CONTINUOUS: 0,
    ACCELERATED: 0
  });

  readonly UNIT_MAP: Record<string, { value: string; label: string }[]> = {
    ACCELERATED: [
      { value: 'HOURS', label: 'Heures' },
      { value: 'DAYS', label: 'Jours' }
    ],
    ACCREDITED: [
      { value: 'MONTHS', label: 'Mois' },
      { value: 'YEARS', label: 'Années' }
    ],
    CONTINUOUS: [
      { value: 'MONTHS', label: 'Mois' },
      { value: 'WEEKS', label: 'Semaines' }
    ]
  };

  availableDurationUnits = signal(this.UNIT_MAP['ACCREDITED']);

  trainingForm: FormGroup = this.fb.group({
    description: ['', [Validators.maxLength(1000)]],
    levelId: ['', [Validators.required]],
    specialtyId: ['', [Validators.required]],
    trainingType: ['ACCREDITED', [Validators.required]],
    durationValue: [1, [Validators.required, Validators.min(1)]],
    durationUnit: ['MONTHS', [Validators.required]]
  });

  ngOnInit(): void {
    this.loadTrainings();
    this.loadStats();
    this.loadLevels();
    this.loadSpecialties();

    this.trainingForm
      .get('trainingType')
      ?.valueChanges.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(type => {
        if (type) {
          const newUnits = this.UNIT_MAP[type] || [];
          this.availableDurationUnits.set(newUnits);
          if (newUnits.length > 0) {
            this.trainingForm.patchValue({ durationUnit: newUnits[0].value }, { emitEvent: false });
          }
        }
      });
  }

  loadStats(): void {
    this.trainingService
      .getActiveTrainingStats()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (res: ApiResponseListTrainingTypeCountResponse) => {
          if (res.success && res.data) {
            const newStats: Record<'ACCREDITED' | 'CONTINUOUS' | 'ACCELERATED', number> = {
              ACCREDITED: 0,
              CONTINUOUS: 0,
              ACCELERATED: 0
            };
            res.data.forEach((item: TrainingTypeCountResponse) => {
              if (item.trainingType === 'ACCREDITED' && item.count != null) newStats.ACCREDITED = item.count;
              if (item.trainingType === 'CONTINUOUS' && item.count != null) newStats.CONTINUOUS = item.count;
              if (item.trainingType === 'ACCELERATED' && item.count != null) newStats.ACCELERATED = item.count;
            });
            this.trainingStats.set(newStats);
          }
        },
        error: err => console.error('Erreur stats', err)
      });
  }

  loadTrainings(): void {
    this.isLoading.set(true);
    const pageable: Pageable = {
      page: this.currentPage(),
      size: this.pageSize()
    };
    this.trainingService
      .getAllPaged(pageable)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response: ApiResponsePageResponseTrainingResponse) => {
          if (response.success && response.data) {
            this.trainings.set(response.data.content || []);
            this.totalElements.set(response.data.totalElements || 0);
          } else {
            this.toastService.error(response.message || 'Erreur chargement formations');
          }
          this.isLoading.set(false);
        },
        error: () => {
          this.toastService.error('Erreur de connexion au serveur');
          this.isLoading.set(false);
        }
      });
  }

  loadLevels(): void {
    this.levelService
      .getActiveLevels()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (res: ApiResponseListLevelResponse) => {
          if (res.success && res.data) this.levels.set(res.data);
        }
      });
  }

  loadSpecialties(): void {
    this.specialtyService
      .getActiveSpecialties()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (res: ApiResponseListSpecialtyResponse) => {
          if (res.success && res.data) this.specialties.set(res.data);
        }
      });
  }

  // --- ADD MODAL ---
  openAddModal(): void {
    this.editingTrainingId.set(null);
    this.isRestrictedEdit.set(false);
    this.trainingForm.enable();
    this.availableDurationUnits.set(this.UNIT_MAP['ACCREDITED']);
    this.trainingForm.reset({
      description: '',
      levelId: '',
      specialtyId: '',
      trainingType: 'ACCREDITED',
      durationValue: 1,
      durationUnit: 'MONTHS'
    });
    this.isModalOpen.set(true);
  }

  // --- EDIT MODAL ---
  openEditModal(training: TrainingResponse): void {
    if (training.status === 'ARCHIVED') {
      this.toastService.error('Action interdite : cette formation est gelée (Archivée).');
      return;
    }

    this.editingTrainingId.set(training.id ?? null);
    const isRestricted = training.status === 'ACTIVE' || training.status === 'SUSPENDED';
    this.isRestrictedEdit.set(isRestricted);

    const trainingType = training.trainingType || 'ACCREDITED';
    this.availableDurationUnits.set(this.UNIT_MAP[trainingType] || []);
    this.trainingForm.enable();

    this.trainingForm.patchValue(
      {
        description: training.description || '',
        levelId: training.levelId,
        specialtyId: training.specialtyId,
        trainingType: training.trainingType,
        durationValue: training.durationValue,
        durationUnit: training.durationUnit
      },
      { emitEvent: false }
    );

    if (isRestricted) {
      this.trainingForm.controls['levelId'].disable();
      this.trainingForm.controls['specialtyId'].disable();
      this.trainingForm.controls['trainingType'].disable();
      this.trainingForm.controls['durationValue'].disable();
      this.trainingForm.controls['durationUnit'].disable();
    }

    this.isModalOpen.set(true);
  }

  closeModal(): void {
    this.isModalOpen.set(false);
    this.editingTrainingId.set(null);
    this.isRestrictedEdit.set(false);
  }

  // --- DETAILS MODAL ---
  openViewModal(training: TrainingResponse): void {
    this.viewingTraining.set(training);
  }

  closeViewModal(): void {
    this.viewingTraining.set(null);
  }

  // --- STATUS CHANGE MODAL ---
  openStatusModal(training: TrainingResponse): void {
    if (training.status === 'ARCHIVED') {
      this.toastService.warning('Cette formation est archivée (état définitif) et ne peut plus être modifiée.');
      return;
    }

    this.trainingForStatus.set(training);

    let targets: { value: TrainingResponse.StatusEnum; label: string }[] = [];
    if (training.status === 'DRAFT') {
      targets = [
        { value: TrainingResponse.StatusEnum.Active, label: 'Actif' },
        { value: TrainingResponse.StatusEnum.Archived, label: 'Archivé' }
      ];
    } else if (training.status === 'ACTIVE') {
      targets = [
        { value: TrainingResponse.StatusEnum.Suspended, label: 'Suspendu' },
        { value: TrainingResponse.StatusEnum.Archived, label: 'Archivé' }
      ];
    } else if (training.status === 'SUSPENDED') {
      targets = [
        { value: TrainingResponse.StatusEnum.Active, label: 'Actif' },
        { value: TrainingResponse.StatusEnum.Archived, label: 'Archivé' }
      ];
    }

    this.availableStatuses.set(targets);
    this.statusControl.setValue(targets.length > 0 ? targets[0].value : '');
    this.isStatusModalOpen.set(true);
  }

  closeStatusModal(): void {
    this.isStatusModalOpen.set(false);
    this.trainingForStatus.set(null);
  }

  submitStatusChange(): void {
    if (this.statusControl.invalid) return;

    const currentTraining = this.trainingForStatus();
    if (!currentTraining || currentTraining.id == null) return;

    const newStatus = this.statusControl.value as TrainingResponse.StatusEnum;

    if (currentTraining.status === newStatus) {
      this.toastService.success('Le statut sélectionné est déjà le statut actuel.');
      this.closeStatusModal();
      return;
    }

    this.isSubmitting.set(true);

    let action$: Observable<ApiResponseLong>;
    switch (newStatus) {
      case 'ACTIVE':
        action$ = this.trainingService.activateTraining(currentTraining.id);
        break;
      case 'SUSPENDED':
        action$ = this.trainingService.suspendTraining(currentTraining.id);
        break;
      case 'ARCHIVED':
        action$ = this.trainingService.archiveTraining(currentTraining.id);
        break;
      default:
        this.toastService.error('Transition de statut non supportée.');
        this.isSubmitting.set(false);
        return;
    }

    action$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (res: ApiResponseLong) => {
        if (res.success) {
          const statusLabels: Record<string, string> = {
            ACTIVE: 'activée',
            SUSPENDED: 'suspendue',
            ARCHIVED: 'archivée'
          };
          this.toastService.success(`Formation ${statusLabels[newStatus] || 'mise à jour'} avec succès.`);
          this.closeStatusModal();
          this.loadTrainings(); // Reload table
          this.loadStats(); // Reload stats
        } else {
          this.toastService.error(res.message || 'Erreur lors de la mise à jour du statut.');
        }
        this.isSubmitting.set(false);
      },
      error: (err: HttpErrorResponse) => {
        console.error('Erreur API Statut:', err);
        const errorBody = err.error as { message?: string } | undefined;
        if (errorBody?.message === 'SPECIALTY_TRAINING_ARCHIVED_CANNOT_BE_ACTIVATED') {
          this.toastService.error('Action interdite : une formation archivée ne peut pas être réactivée.');
        } else if (errorBody?.message === 'SPECIALTY_LEVEL_NOT_ACTIVE') {
          this.toastService.error("Impossible d'activer la formation : le niveau associé est inactif.");
        } else if (errorBody?.message === 'SPECIALTY_NOT_ACTIVE') {
          this.toastService.error("Impossible d'activer la formation : la spécialité associée est inactive.");
        } else if (errorBody?.message === 'SPECIALTY_TRAINING_DRAFT_CANNOT_BE_SUSPENDED') {
          this.toastService.error('Une formation en brouillon ne peut pas être suspendue.');
        } else if (errorBody?.message === 'SPECIALTY_TRAINING_ARCHIVED_CANNOT_BE_MODIFIED') {
          this.toastService.error('Cette formation est archivée et ne peut plus être modifiée.');
        } else {
          this.toastService.error(errorBody?.message || 'Erreur serveur lors de la mise à jour du statut.');
        }
        this.isSubmitting.set(false);
      }
    });
  }

  // --- CREATE / UPDATE SUBMISSION ---
  onSubmit(): void {
    if (this.trainingForm.invalid) {
      this.trainingForm.markAllAsTouched();
      return;
    }

    this.isSubmitting.set(true);
    const formValue = this.trainingForm.getRawValue();
    const currentId = this.editingTrainingId();

    const request: TrainingRequest = {
      description: formValue.description || '',
      trainingType: formValue.trainingType as TrainingRequest.TrainingTypeEnum,
      durationValue: Number(formValue.durationValue),
      durationUnit: formValue.durationUnit as TrainingRequest.DurationUnitEnum,
      levelId: Number(formValue.levelId),
      specialtyId: Number(formValue.specialtyId)
    };

    const action$ = currentId !== null
      ? this.trainingService.updateTraining(currentId, request)
      : this.trainingService.createTraining(request);

    action$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (res: ApiResponseLong) => {
        if (res.success) {
          const successMessages: Record<string, string> = {
            SPECIALTY_TRAINING_CREATED: 'Formation créée avec succès',
            SPECIALTY_TRAINING_UPDATED: 'Formation modifiée avec succès',
            TRAINING_CREATED_SUCCESSFULLY: 'Formation créée avec succès',
            TRAINING_UPDATED_SUCCESSFULLY: 'Formation modifiée avec succès'
          };
          const successToast = (res.message && successMessages[res.message]) ||
            `Formation ${currentId !== null ? 'modifiée' : 'créée'} avec succès`;
          this.toastService.success(successToast);
          this.closeModal();
          this.loadTrainings();
          this.loadStats();
        } else {
          this.toastService.error(res.message || 'Erreur lors de la sauvegarde');
        }
        this.isSubmitting.set(false);
      },
      error: (err: HttpErrorResponse) => {
        console.error('Erreur API:', err);
        this.isSubmitting.set(false);
        const errorBody = err?.error as { message?: string; errorCode?: string } | undefined;
        const message = errorBody?.message;

        if (
          message === 'SPECIALTY_TRAINING_COMBINATION_ALREADY_EXISTS' ||
          message === 'TRAINING_COMBINATION_ALREADY_EXISTS' ||
          message === 'SPECIALTY_TRAINING_ALREADY_EXISTS' ||
          errorBody?.errorCode === 'ENTITY_ALREADY_EXISTS'
        ) {
          this.toastService.error('Cette combinaison (Spécialité + Niveau + Type) existe déjà.');
        } else if (message === 'SPECIALTY_TRAINING_PROMOTIONS_EXIST_TYPE_LOCKED') {
          this.toastService.error('Impossible de modifier le type : des promotions sont déjà rattachées à cette formation.');
        } else if (message === 'SPECIALTY_TRAINING_ACTIVE_CORE_FIELDS_LOCKED') {
          this.toastService.error('Les paramètres fondamentaux d’une formation active ou suspendue sont verrouillés.');
        } else if (
          message === 'SPECIALTY_TRAINING_INVALID_ACCELERATED_DURATION_UNIT' ||
          message === 'SPECIALTY_TRAINING_INVALID_ACCREDITED_DURATION_UNIT' ||
          message === 'SPECIALTY_TRAINING_INVALID_CONTINUOUS_DURATION_UNIT'
        ) {
          this.toastService.error("L'unité de durée sélectionnée n'est pas valide pour ce type de formation.");
        } else if (message === 'SPECIALTY_LEVEL_NOT_ACTIVE') {
          this.toastService.error('Le niveau sélectionné est inactif.');
        } else if (message === 'SPECIALTY_NOT_ACTIVE') {
          this.toastService.error('La spécialité sélectionnée est inactive.');
        } else if (message === 'SPECIALTY_TRAINING_ARCHIVED_CANNOT_BE_MODIFIED') {
          this.toastService.error('Cette formation est archivée et ne peut plus être modifiée.');
        } else if (message === 'SPECIALTY_TRAINING_DESCRIPTION_TOO_LONG') {
          this.toastService.error('La description ne doit pas dépasser 1000 caractères.');
        } else if (message === 'SPECIALTY_TRAINING_DURATION_VALUE_POSITIVE') {
          this.toastService.error('La durée doit être supérieure à 0.');
        } else if (message === 'SPECIALTY_TRAINING_DURATION_VALUE_REQUIRED') {
          this.toastService.error('La durée est obligatoire.');
        } else {
          this.toastService.error(message || 'Erreur lors de la sauvegarde de la formation.');
        }
      }
    });
  }

  onPageChange(newPage: number): void {
    this.currentPage.set(newPage);
    this.loadTrainings();
  }

  formatDuration(value: number | undefined, unit: string | undefined): string {
    if (value == null || !unit) return '-';
    const unitsLabels: Record<string, string> = {
      YEARS: value > 1 ? 'Années' : 'Année',
      MONTHS: 'Mois',
      WEEKS: value > 1 ? 'Semaines' : 'Semaine',
      DAYS: value > 1 ? 'Jours' : 'Jour',
      HOURS: value > 1 ? 'Heures' : 'Heure'
    };
    return `${value} ${unitsLabels[unit] || unit}`;
  }
}
