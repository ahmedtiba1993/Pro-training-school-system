import { CommonModule, DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import {
  AcademicYearControllerService,
  AcademicYearResponse,
  AccreditedPromotionControllerService,
  AccreditedPromotionRequest,
  AccreditedPromotionResponse,
  AccreditedPromotionUpdateRequest,
  LevelControllerService,
  LevelResponse,
  OngoingPromotionResponse,
  Pageable,
  PromotionControllerService,
  PromotionStatisticsResponse,
  TrainingControllerService,
  TrainingResponse
} from '../../../../../core/api';
import { PaginationComponent } from '../../../../../shared/components/pagination/pagination';
import { ToastService } from '../../../../../shared/services/toast.service';
import {
  nonBlankValidator,
  registrationDatesValidator,
  translatePromotionError
} from '../utils/promotion-validators';

const FEATURED_ONGOING_LIMIT = 4;
const ALL_ONGOING_LIMIT = 100;

@Component({
  selector: 'app-accredited',
  standalone: true,
  imports: [CommonModule, DatePipe, ReactiveFormsModule, PaginationComponent],
  templateUrl: './accredited.html',
  host: {
    '(document:keydown.escape)': 'onEscapeKey()'
  }
})
export class Accredited implements OnInit {
  private readonly promotionService = inject(AccreditedPromotionControllerService);
  private readonly promotionControllerService = inject(PromotionControllerService);
  private readonly academicYearService = inject(AcademicYearControllerService);
  private readonly levelService = inject(LevelControllerService);
  private readonly trainingService = inject(TrainingControllerService);
  private readonly fb = inject(FormBuilder);
  private readonly destroyRef = inject(DestroyRef);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);

  public readonly promotions = signal<AccreditedPromotionResponse[]>([]);
  public readonly isLoading = signal<boolean>(false);
  public readonly error = signal<string | null>(null);

  public readonly currentPage = signal<number>(0);
  public readonly pageSize = signal<number>(5);
  public readonly totalElements = signal<number>(0);

  public readonly hasData = computed(() => this.promotions().length > 0);

  // STATISTICS
  public readonly isStatsLoading = signal<boolean>(false);
  public readonly promotionStats = signal<PromotionStatisticsResponse | null>(null);
  public readonly plannedCount = computed(() => this.promotionStats()?.planned ?? 0);
  public readonly enrollmentCount = computed(() => this.promotionStats()?.enrollment ?? 0);
  public readonly inProgressCount = computed(() => this.promotionStats()?.inProgress ?? 0);
  public readonly closingCount = computed(() => this.promotionStats()?.closing ?? 0);
  public readonly totalEnrollmentsCount = computed(
    () => this.promotionStats()?.totalEnrollments ?? 0
  );

  // CURRENT PROMOTIONS (ONGOING)
  public readonly ongoingPromotions = signal<OngoingPromotionResponse[]>([]);
  public readonly isOngoingLoading = signal<boolean>(false);

  // ALL ACTIVE PROMOTIONS (Modal)
  public readonly isOngoingModalOpen = signal<boolean>(false);
  public readonly isAllOngoingLoading = signal<boolean>(false);
  public readonly allOngoingPromotions = signal<OngoingPromotionResponse[]>([]);

  // CREATE MODAL STATES
  public readonly isModalOpen = signal<boolean>(false);
  public readonly isModalLoading = signal<boolean>(false);
  public readonly openAcademicYears = signal<AcademicYearResponse[]>([]);
  public readonly activeLevels = signal<LevelResponse[]>([]);
  public readonly activeTrainings = signal<TrainingResponse[]>([]);
  public readonly isTrainingsLoading = signal<boolean>(false);

  // DETAILS MODAL STATES
  public readonly isDetailsModalOpen = signal<boolean>(false);
  public readonly isDetailsLoading = signal<boolean>(false);
  public readonly selectedPromotion = signal<AccreditedPromotionResponse | null>(null);

  // EDIT MODAL STATES
  public readonly isEditModalOpen = signal<boolean>(false);
  public readonly isEditLoading = signal<boolean>(false);
  public readonly isEditFetching = signal<boolean>(false);
  public readonly currentEditId = signal<number | null>(null);
  public readonly editEnrollmentCount = signal<number>(0);

  public readonly createForm = this.fb.group(
    {
      name: ['', [nonBlankValidator, Validators.maxLength(255)]],
      levelId: ['', Validators.required],
      trainingId: [{ value: '', disabled: true }, Validators.required],
      academicYearId: ['', Validators.required],
      capacity: [1, [Validators.required, Validators.min(1)]],
      registrationFee: [0, [Validators.required, Validators.min(0)]],
      tuitionFee: [0, [Validators.required, Validators.min(0)]],
      registrationOpeningDate: ['', Validators.required],
      registrationDeadline: ['', Validators.required]
    },
    { validators: [registrationDatesValidator] }
  );

  public readonly editForm = this.fb.group(
    {
      name: ['', [nonBlankValidator, Validators.maxLength(255)]],
      capacity: [1, [Validators.required, Validators.min(1)]],
      registrationFee: [0, [Validators.required, Validators.min(0)]],
      tuitionFee: [0, [Validators.required, Validators.min(0)]],
      registrationOpeningDate: ['', Validators.required],
      registrationDeadline: ['', Validators.required]
    },
    { validators: [registrationDatesValidator] }
  );

  ngOnInit(): void {
    this.setupFormListeners();
    this.refreshData();
  }

  public onEscapeKey(): void {
    if (this.isEditModalOpen() && !this.isEditLoading() && !this.isEditFetching()) {
      this.closeEditModal();
      return;
    }
    if (this.isModalOpen() && !this.isModalLoading()) {
      this.closeModal();
      return;
    }
    if (this.isDetailsModalOpen()) {
      this.closeDetailsModal();
      return;
    }
    if (this.isOngoingModalOpen()) {
      this.closeOngoingModal();
    }
  }

  public navigateToSubjects(promotionId?: number): void {
    if (!promotionId) return;
    this.router.navigate(['/admin/promotions/accredited', promotionId, 'subjects']);
  }

  public refreshData(): void {
    this.loadPromotions();
    this.loadStatistics();
    this.loadOngoingPromotions();
  }

  public setupFormListeners(): void {
    this.createForm
      .get('levelId')
      ?.valueChanges.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((id) => {
        if (id) {
          this.loadTrainingsByLevel(Number(id));
        } else {
          this.activeTrainings.set([]);
          this.createForm.get('trainingId')?.disable({ emitEvent: false });
          this.createForm.get('trainingId')?.setValue('', { emitEvent: false });
        }
      });
  }

  public loadOngoingPromotions(): void {
    this.isOngoingLoading.set(true);
    this.promotionService
      .getOngoingPromotions(FEATURED_ONGOING_LIMIT)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isOngoingLoading.set(false))
      )
      .subscribe({
        next: (response) => {
          if (response.success && response.data) {
            this.ongoingPromotions.set(response.data);
          }
        },
        error: () => this.ongoingPromotions.set([])
      });
  }

  public loadStatistics(): void {
    this.isStatsLoading.set(true);
    this.promotionControllerService
      .getPromotionStatistics('ACCREDITED')
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isStatsLoading.set(false))
      )
      .subscribe({
        next: (response) => {
          if (response.success && response.data) {
            this.promotionStats.set(response.data);
          }
        },
        error: (err) =>
          this.toast.error(translatePromotionError(err, 'Impossible de charger les statistiques.'))
      });
  }

  public loadPromotions(): void {
    this.isLoading.set(true);
    this.error.set(null);
    const pageable: Pageable = { page: this.currentPage(), size: this.pageSize() };

    this.promotionService
      .getAllAccreditedPromotions(pageable)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isLoading.set(false))
      )
      .subscribe({
        next: (response) => {
          if (response.success && response.data) {
            this.promotions.set(response.data.content ?? []);
            this.totalElements.set(response.data.totalElements ?? 0);
          }
        },
        error: (err) => {
          this.promotions.set([]);
          this.totalElements.set(0);
          this.error.set(translatePromotionError(err, 'Impossible de charger les données.'));
        }
      });
  }

  public onPageChange(newPage: number): void {
    if (newPage < 0 || newPage === this.currentPage()) return;
    this.currentPage.set(newPage);
    this.loadPromotions();
  }

  public openOngoingModal(): void {
    this.isOngoingModalOpen.set(true);
    this.loadAllOngoingPromotions();
  }

  public closeOngoingModal(): void {
    this.isOngoingModalOpen.set(false);
    this.allOngoingPromotions.set([]);
  }

  public loadAllOngoingPromotions(): void {
    this.isAllOngoingLoading.set(true);
    this.promotionService
      .getOngoingPromotions(ALL_ONGOING_LIMIT)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isAllOngoingLoading.set(false))
      )
      .subscribe({
        next: (response) => {
          this.allOngoingPromotions.set(response.success && response.data ? response.data : []);
        },
        error: (err) =>
          this.toast.error(
            translatePromotionError(err, 'Impossible de charger les sessions actives.')
          )
      });
  }

  public openModal(): void {
    this.isModalOpen.set(true);
    if (this.openAcademicYears().length === 0 || this.activeLevels().length === 0) {
      this.loadModalInitialData();
    }
  }

  public closeModal(): void {
    this.isModalOpen.set(false);
    this.createForm.reset({
      name: '',
      levelId: '',
      academicYearId: '',
      capacity: 1,
      registrationFee: 0,
      tuitionFee: 0,
      registrationOpeningDate: '',
      registrationDeadline: ''
    });
    this.activeTrainings.set([]);
    this.createForm.get('trainingId')?.setValue('', { emitEvent: false });
    this.createForm.get('trainingId')?.disable({ emitEvent: false });
  }

  public loadModalInitialData(): void {
    this.isModalLoading.set(true);
    forkJoin({
      academicYears: this.academicYearService.getOpenAcademicYears(),
      levels: this.levelService.getActiveLevels()
    })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isModalLoading.set(false))
      )
      .subscribe({
        next: (res) => {
          if (res.academicYears?.success && res.academicYears.data) {
            this.openAcademicYears.set(
              res.academicYears.data.filter(
                (year) => year.status === 'PLANNED' || year.status === 'ENROLLMENT'
              )
            );
          }
          if (res.levels?.success && res.levels.data) {
            this.activeLevels.set(res.levels.data);
          }
        },
        error: (err) =>
          this.toast.error(
            translatePromotionError(err, 'Impossible de charger les données du formulaire.')
          )
      });
  }

  public loadTrainingsByLevel(levelId: number): void {
    this.isTrainingsLoading.set(true);
    this.createForm.get('trainingId')?.disable({ emitEvent: false });
    this.trainingService
      .getActiveTrainingsByLevel(levelId, 'ACCREDITED')
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => {
          this.isTrainingsLoading.set(false);
          this.createForm.get('trainingId')?.enable({ emitEvent: false });
        })
      )
      .subscribe({
        next: (res) => {
          if (res.success && res.data) {
            this.activeTrainings.set(res.data);
          }
        },
        error: (err) =>
          this.toast.error(translatePromotionError(err, 'Impossible de charger les formations.'))
      });
  }

  public onSubmit(): void {
    if (this.createForm.invalid || this.isModalLoading()) {
      this.createForm.markAllAsTouched();
      this.toast.error('Veuillez corriger les champs invalides du formulaire.');
      return;
    }

    const raw = this.createForm.getRawValue();
    const payload: AccreditedPromotionRequest = {
      name: (raw.name ?? '').trim(),
      registrationOpeningDate: raw.registrationOpeningDate ?? '',
      registrationDeadline: raw.registrationDeadline ?? '',
      registrationFee: Number(raw.registrationFee ?? 0),
      tuitionFee: Number(raw.tuitionFee ?? 0),
      capacity: Number(raw.capacity ?? 1),
      trainingId: Number(raw.trainingId),
      academicYearId: Number(raw.academicYearId)
    };

    this.isModalLoading.set(true);
    this.promotionService
      .createAccreditedPromotion(payload)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isModalLoading.set(false))
      )
      .subscribe({
        next: () => {
          this.toast.success('Session créée avec succès !');
          this.closeModal();
          this.refreshData();
        },
        error: (err) => {
          this.toast.error(translatePromotionError(err, 'Erreur lors de la création.'));
        }
      });
  }

  public openEditModal(id?: number): void {
    if (!id) return;
    this.currentEditId.set(id);
    this.isEditModalOpen.set(true);
    this.isEditFetching.set(true);
    this.editForm.enable({ emitEvent: false });

    this.promotionService
      .getAccreditedPromotionById(id)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isEditFetching.set(false))
      )
      .subscribe({
        next: (response) => {
          if (response.success && response.data) {
            const data = response.data;
            const enrolled = data.enrollmentCount ?? 0;
            this.editEnrollmentCount.set(enrolled);

            this.editForm.patchValue({
              name: data.name ?? '',
              capacity: data.capacity ?? 1,
              registrationFee: data.registrationFee ?? 0,
              tuitionFee: data.tuitionFee ?? 0,
              registrationOpeningDate: this.formatDateForInput(data.registrationOpeningDate),
              registrationDeadline: this.formatDateForInput(data.registrationDeadline)
            });

            if (enrolled > 0) {
              this.editForm.get('registrationFee')?.disable({ emitEvent: false });
              this.editForm.get('tuitionFee')?.disable({ emitEvent: false });
            }

            if (data.status === 'IN_PROGRESS') {
              this.editForm.get('registrationOpeningDate')?.disable({ emitEvent: false });
              this.editForm.get('registrationDeadline')?.disable({ emitEvent: false });
            }
          }
        },
        error: (err) => {
          this.toast.error(translatePromotionError(err, 'Erreur lors du chargement des données.'));
          this.closeEditModal();
        }
      });
  }

  public closeEditModal(): void {
    this.isEditModalOpen.set(false);
    this.editForm.enable({ emitEvent: false });
    this.editForm.reset({
      name: '',
      capacity: 1,
      registrationFee: 0,
      tuitionFee: 0,
      registrationOpeningDate: '',
      registrationDeadline: ''
    });
    this.currentEditId.set(null);
    this.editEnrollmentCount.set(0);
  }

  public onEditSubmit(): void {
    if (this.editForm.invalid || this.isEditLoading() || this.isEditFetching()) {
      this.editForm.markAllAsTouched();
      this.toast.error('Veuillez corriger les champs invalides du formulaire.');
      return;
    }

    const id = this.currentEditId();
    if (!id) return;

    const raw = this.editForm.getRawValue();
    const payload: AccreditedPromotionUpdateRequest = {
      name: (raw.name ?? '').trim(),
      capacity: Number(raw.capacity ?? 1),
      registrationFee: Number(raw.registrationFee ?? 0),
      tuitionFee: Number(raw.tuitionFee ?? 0),
      registrationOpeningDate: raw.registrationOpeningDate ?? '',
      registrationDeadline: raw.registrationDeadline ?? ''
    };

    this.isEditLoading.set(true);
    this.promotionService
      .updateAccreditedPromotion(id, payload)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isEditLoading.set(false))
      )
      .subscribe({
        next: () => {
          this.toast.success('Session mise à jour !');
          this.closeEditModal();
          this.refreshData();
        },
        error: (err) =>
          this.toast.error(translatePromotionError(err, 'Erreur lors de la modification.'))
      });
  }

  public openDetailsModal(id?: number): void {
    if (!id) return;
    this.isDetailsModalOpen.set(true);
    this.isDetailsLoading.set(true);
    this.selectedPromotion.set(null);

    this.promotionService
      .getAccreditedPromotionById(id)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isDetailsLoading.set(false))
      )
      .subscribe({
        next: (response) => {
          if (response.success && response.data) {
            this.selectedPromotion.set(response.data);
          }
        },
        error: (err) => {
          this.toast.error(translatePromotionError(err, 'Impossible de charger les détails.'));
          this.closeDetailsModal();
        }
      });
  }

  public closeDetailsModal(): void {
    this.isDetailsModalOpen.set(false);
    this.selectedPromotion.set(null);
  }

  public getCardTheme(index: number): {
    border: string;
    bg: string;
    lightBg: string;
    text: string;
    hoverBg: string;
  } {
    const themes = [
      {
        border: 'border-indigo-500',
        bg: 'bg-indigo-500',
        lightBg: 'bg-indigo-50',
        text: 'text-indigo-600',
        hoverBg: 'hover:bg-indigo-100'
      },
      {
        border: 'border-amber-500',
        bg: 'bg-amber-500',
        lightBg: 'bg-amber-50',
        text: 'text-amber-600',
        hoverBg: 'hover:bg-amber-100'
      },
      {
        border: 'border-emerald-500',
        bg: 'bg-emerald-500',
        lightBg: 'bg-emerald-50',
        text: 'text-emerald-600',
        hoverBg: 'hover:bg-emerald-100'
      },
      {
        border: 'border-rose-500',
        bg: 'bg-rose-500',
        lightBg: 'bg-rose-50',
        text: 'text-rose-600',
        hoverBg: 'hover:bg-rose-100'
      }
    ];
    return themes[index % themes.length];
  }

  public getStatusStyle(status?: string | null): string {
    if (!status) return 'bg-gray-100 text-gray-500 border-gray-200';
    switch (status.toUpperCase()) {
      case 'PLANNED':
        return 'bg-slate-100 text-slate-600 border-slate-200';
      case 'ENROLLMENT':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'IN_PROGRESS':
        return 'bg-indigo-50 text-indigo-700 border-indigo-100';
      case 'CLOSING':
        return 'bg-purple-50 text-purple-700 border-purple-200';
      case 'COMPLETED':
        return 'bg-slate-100 text-slate-700 border-slate-200';
      case 'CANCELLED':
        return 'bg-rose-50 text-rose-700 border-rose-200';
      default:
        return 'bg-gray-100 text-gray-700 border-gray-200';
    }
  }

  public getStatusLabel(status?: string | null): string {
    if (!status) return 'Non défini';
    switch (status.toUpperCase()) {
      case 'PLANNED':
        return 'Planifiée';
      case 'ENROLLMENT':
        return 'Inscriptions Ouvertes';
      case 'IN_PROGRESS':
        return 'En Cours';
      case 'CLOSING':
        return 'En Clôture';
      case 'COMPLETED':
        return 'Clôturée';
      case 'CANCELLED':
        return 'Annulée';
      default:
        return status;
    }
  }

  private formatDateForInput(dateVal?: string): string {
    if (!dateVal) return '';
    return dateVal.length >= 10 ? dateVal.slice(0, 10) : dateVal;
  }
}
