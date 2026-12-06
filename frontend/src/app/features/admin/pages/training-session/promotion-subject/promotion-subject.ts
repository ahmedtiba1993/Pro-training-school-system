import { CommonModule, DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import {
  PeriodControllerService,
  PeriodResponse,
  PromotionStatsResponse,
  PromotionSubjectControllerService,
  PromotionSubjectRequest,
  PromotionSubjectResponse,
  SubjectControllerService,
  SubjectShortResponse
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';
import {
  coefficientValidator,
  promotionSubjectHoursValidator,
  translatePromotionError
} from '../utils/promotion-validators';

@Component({
  selector: 'app-promotion-subject',
  standalone: true,
  imports: [CommonModule, RouterLink, DatePipe, ReactiveFormsModule],
  templateUrl: './promotion-subject.html',
  styleUrl: './promotion-subject.css',
  host: {
    '(document:keydown.escape)': 'onEscapeKey()'
  }
})
export class PromotionSubject implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly promotionSubjectService = inject(PromotionSubjectControllerService);
  private readonly periodService = inject(PeriodControllerService);
  private readonly subjectService = inject(SubjectControllerService);
  private readonly fb = inject(FormBuilder);
  private readonly destroyRef = inject(DestroyRef);
  private readonly toastService = inject(ToastService);

  // DATA STATE SIGNALS
  public readonly promotionId = signal<number | null>(null);
  public readonly stats = signal<PromotionStatsResponse | null>(null);
  public readonly periods = signal<PeriodResponse[]>([]);
  public readonly subjectsByPeriod = signal<Record<number, PromotionSubjectResponse[]>>({});
  public readonly flatSubjects = signal<PromotionSubjectResponse[]>([]);
  public readonly availableSubjects = signal<SubjectShortResponse[]>([]);

  // UI STATE SIGNALS
  public readonly expandedPeriods = signal<Set<number>>(new Set());
  public readonly loadingSubjectsPeriods = signal<Set<number>>(new Set());

  // MODALS
  public readonly isAssignmentModalOpen = signal<boolean>(false);
  public readonly selectedPeriodForAssignment = signal<PeriodResponse | null>(null);
  public readonly isDeleteModalOpen = signal<boolean>(false);
  public readonly idSubjectToDelete = signal<number | null>(null);
  public readonly targetPeriodIdForDelete = signal<number | null>(null);

  // LOADING STATES
  public readonly isStatsLoading = signal<boolean>(true);
  public readonly isPeriodsLoading = signal<boolean>(false);
  public readonly isFlatSubjectsLoading = signal<boolean>(false);
  public readonly isSubjectsLoading = signal<boolean>(false);
  public readonly isSubmitting = signal<boolean>(false);
  public readonly isDeleting = signal<boolean>(false);
  public readonly error = signal<string | null>(null);

  public readonly assignmentForm = this.fb.group(
    {
      subjectId: ['', Validators.required],
      coefficient: ['', [coefficientValidator]],
      theoryHours: [
        0,
        [Validators.required, Validators.min(0), Validators.max(1000), Validators.pattern(/^\d+$/)]
      ],
      practicalHours: [
        0,
        [Validators.required, Validators.min(0), Validators.max(1000), Validators.pattern(/^\d+$/)]
      ]
    },
    { validators: [promotionSubjectHoursValidator] }
  );

  // COMPUTED SIGNALS
  public readonly backRoute = computed<string>(() => {
    const type = this.stats()?.promotionType;
    if (!type) return '/admin/promotions/accredited';
    return `/admin/promotions/${type.toLowerCase()}`;
  });

  public readonly isAccredited = computed<boolean>(
    () => this.stats()?.promotionType === 'ACCREDITED'
  );

  public readonly canAddSubject = computed<boolean>(() => {
    const status = this.stats()?.promotionStatus;
    return !status || status === 'PLANNED' || status === 'ENROLLMENT';
  });

  public readonly canDeleteSubject = computed<boolean>(() => {
    const status = this.stats()?.promotionStatus;
    return status === 'PLANNED' || status === 'ENROLLMENT';
  });

  public readonly flatTotalCoef = computed(() =>
    this.flatSubjects().reduce((sum, item) => sum + (item.coefficient ?? 0), 0)
  );

  public readonly flatTotalHours = computed(() =>
    this.flatSubjects().reduce((sum, item) => sum + (item.totalHours ?? 0), 0)
  );

  public ngOnInit(): void {
    this.setupSubjectChangeListener();
    this.observeRouteParams();
  }

  public onEscapeKey(): void {
    if (this.isDeleteModalOpen() && !this.isDeleting()) {
      this.closeDeleteModal();
      return;
    }
    if (this.isAssignmentModalOpen() && !this.isSubmitting()) {
      this.closeAssignmentModal();
    }
  }

  private setupSubjectChangeListener(): void {
    this.assignmentForm
      .get('subjectId')
      ?.valueChanges.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((id) => {
        if (!id) return;
        const selectedSubject = this.availableSubjects().find((s) => s.id === Number(id));
        if (!selectedSubject) return;
        this.assignmentForm.patchValue(
          {
            ...(selectedSubject.defaultCoefficient != null
              ? { coefficient: String(selectedSubject.defaultCoefficient) }
              : {}),
            theoryHours: selectedSubject.theoryHours ?? 0,
            practicalHours: selectedSubject.practicalHours ?? 0
          },
          { emitEvent: false }
        );
        this.assignmentForm.updateValueAndValidity({ emitEvent: false });
      });
  }

  private observeRouteParams(): void {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const rawId = params.get('id');
      const parsedId = rawId !== null ? Number(rawId) : NaN;
      if (!Number.isInteger(parsedId) || parsedId <= 0) {
        this.promotionId.set(null);
        this.isStatsLoading.set(false);
        this.error.set('Identifiant de session invalide.');
        return;
      }

      this.resetStateForPromotion(parsedId);
      this.loadInitialContext(parsedId);
    });
  }

  private resetStateForPromotion(promotionId: number): void {
    this.promotionId.set(promotionId);
    this.stats.set(null);
    this.periods.set([]);
    this.subjectsByPeriod.set({});
    this.flatSubjects.set([]);
    this.availableSubjects.set([]);
    this.expandedPeriods.set(new Set());
    this.loadingSubjectsPeriods.set(new Set());
    this.error.set(null);
  }

  public openAssignmentModal(period?: PeriodResponse): void {
    if (!this.canAddSubject()) return;
    this.selectedPeriodForAssignment.set(period ?? null);
    this.assignmentForm.enable({ emitEvent: false });
    this.assignmentForm.reset({
      subjectId: '',
      coefficient: '',
      theoryHours: 0,
      practicalHours: 0
    });
    this.isAssignmentModalOpen.set(true);

    const currentPromotionId = this.promotionId();
    if (currentPromotionId && this.availableSubjects().length === 0) {
      this.loadActiveSubjects(currentPromotionId);
    }
  }

  public closeAssignmentModal(): void {
    this.isAssignmentModalOpen.set(false);
    this.selectedPeriodForAssignment.set(null);
    this.assignmentForm.enable({ emitEvent: false });
  }

  private loadActiveSubjects(promotionId: number): void {
    this.isSubjectsLoading.set(true);
    this.assignmentForm.get('subjectId')?.disable({ emitEvent: false });

    this.subjectService
      .getCatalogSubjectsByPromotionId(promotionId)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => {
          this.isSubjectsLoading.set(false);
          this.assignmentForm.get('subjectId')?.enable({ emitEvent: false });
        })
      )
      .subscribe({
        next: (response) => {
          if (response?.success && response.data) {
            this.availableSubjects.set(response.data);
          }
        },
        error: (err) =>
          this.toastService.error(
            translatePromotionError(err, 'Impossible de charger les matières du catalogue.')
          )
      });
  }

  public onAssignmentSubmit(): void {
    if (this.assignmentForm.invalid || this.isSubmitting() || this.isSubjectsLoading()) {
      this.assignmentForm.markAllAsTouched();
      return;
    }

    const currentPromoId = this.promotionId();
    if (!currentPromoId) return;

    const periodId = this.selectedPeriodForAssignment()?.id;
    const raw = this.assignmentForm.getRawValue();
    const payload: PromotionSubjectRequest = {
      promotionId: currentPromoId,
      subjectId: Number(raw.subjectId),
      academicPeriodId: this.isAccredited() ? periodId : undefined,
      coefficient: Number(raw.coefficient),
      theoryHours: Number(raw.theoryHours),
      practicalHours: Number(raw.practicalHours)
    };

    this.isSubmitting.set(true);
    this.assignmentForm.disable({ emitEvent: false });
    this.error.set(null);

    this.promotionSubjectService
      .createPromotionSubject(payload)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => {
          this.isSubmitting.set(false);
          this.assignmentForm.enable({ emitEvent: false });
        })
      )
      .subscribe({
        next: (response) => {
          if (response && response.success === false) {
            this.handleBackendError(response);
            return;
          }

          this.toastService.success('La matière a été affectée avec succès !');
          this.closeAssignmentModal();

          if (this.isAccredited()) {
            if (periodId) {
              this.loadSubjectsForPeriod(periodId);
              if (!this.expandedPeriods().has(periodId)) {
                this.expandedPeriods.update((set) => new Set(set).add(periodId));
              }
            }
          } else {
            this.loadFlatSubjects(currentPromoId);
          }

          this.refreshPromotionStats(currentPromoId);
        },
        error: (err) => this.handleBackendError(err)
      });
  }

  public openDeleteModal(promotionSubjectId?: number, periodId?: number): void {
    if (!promotionSubjectId || !this.canDeleteSubject()) return;
    this.idSubjectToDelete.set(promotionSubjectId);
    this.targetPeriodIdForDelete.set(periodId ?? null);
    this.isDeleteModalOpen.set(true);
  }

  public closeDeleteModal(): void {
    this.isDeleteModalOpen.set(false);
    this.idSubjectToDelete.set(null);
    this.targetPeriodIdForDelete.set(null);
  }

  public onDeleteConfirm(): void {
    const idToDelete = this.idSubjectToDelete();
    const periodId = this.targetPeriodIdForDelete();
    const currentPromoId = this.promotionId();

    if (!idToDelete || !currentPromoId || this.isDeleting()) return;

    this.isDeleting.set(true);
    this.promotionSubjectService
      .deletePromotionSubject(idToDelete)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isDeleting.set(false))
      )
      .subscribe({
        next: (response) => {
          if (response && response.success === false) {
            this.handleDeleteBackendError(response);
            return;
          }

          this.toastService.success('La matière a été retirée avec succès !');
          this.closeDeleteModal();

          if (this.isAccredited()) {
            if (periodId) {
              this.loadSubjectsForPeriod(periodId);
            }
          } else {
            this.loadFlatSubjects(currentPromoId);
          }

          this.refreshPromotionStats(currentPromoId);
        },
        error: (err) => {
          this.handleDeleteBackendError(err);
          this.closeDeleteModal();
        }
      });
  }

  private handleDeleteBackendError(err: unknown): void {
    this.toastService.error(
      translatePromotionError(err, 'Une erreur est survenue lors du retrait.')
    );
  }

  private handleBackendError(err: unknown): void {
    this.toastService.error(
      translatePromotionError(err, "Erreur lors de l'affectation.")
    );
  }

  public togglePeriod(periodId: number): void {
    if (!periodId) return;
    const isExpanded = this.expandedPeriods().has(periodId);
    this.expandedPeriods.update((set) => {
      const nextSet = new Set(set);
      if (isExpanded) nextSet.delete(periodId);
      else nextSet.add(periodId);
      return nextSet;
    });

    if (!isExpanded && !this.subjectsByPeriod()[periodId]) {
      this.loadSubjectsForPeriod(periodId);
    }
  }

  private loadSubjectsForPeriod(periodId: number): void {
    const promoId = this.promotionId();
    if (!promoId) return;

    this.loadingSubjectsPeriods.update((set) => new Set(set).add(periodId));
    this.promotionSubjectService
      .getSubjectsByPromotionAndPeriod(promoId, periodId)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() =>
          this.loadingSubjectsPeriods.update((set) => {
            const nextSet = new Set(set);
            nextSet.delete(periodId);
            return nextSet;
          })
        )
      )
      .subscribe({
        next: (res) => {
          if (res?.success && res.data) {
            this.subjectsByPeriod.update((cache) => ({ ...cache, [periodId]: res.data! }));
          }
        },
        error: (err) =>
          this.toastService.error(
            translatePromotionError(err, 'Impossible de charger les matières de la période.')
          )
      });
  }

  private loadFlatSubjects(promotionId: number): void {
    this.isFlatSubjectsLoading.set(true);
    this.promotionSubjectService
      .getSubjectsByPromotionId(promotionId)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isFlatSubjectsLoading.set(false))
      )
      .subscribe({
        next: (res) => {
          if (res?.success && res.data) {
            this.flatSubjects.set(res.data);
          }
        },
        error: (err) =>
          this.toastService.error(
            translatePromotionError(err, 'Impossible de charger les matières du programme.')
          )
      });
  }

  private refreshPromotionStats(promotionId: number): void {
    this.promotionSubjectService
      .getPromotionStats(promotionId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (res) => {
          if (res?.success && res.data) {
            this.stats.set(res.data);
          }
        }
      });
  }

  public isPeriodExpanded(periodId: number): boolean {
    return this.expandedPeriods().has(periodId);
  }

  public isPeriodSubjectsLoading(periodId: number): boolean {
    return this.loadingSubjectsPeriods().has(periodId);
  }

  public getPeriodCoefTotal(periodId: number): number {
    return (this.subjectsByPeriod()[periodId] ?? []).reduce(
      (sum, item) => sum + (item.coefficient ?? 0),
      0
    );
  }

  public getPeriodHoursTotal(periodId: number): number {
    return (this.subjectsByPeriod()[periodId] ?? []).reduce(
      (sum, item) => sum + (item.totalHours ?? 0),
      0
    );
  }

  private loadInitialContext(promotionId: number): void {
    this.error.set(null);
    this.isStatsLoading.set(true);

    this.promotionSubjectService
      .getPromotionStats(promotionId)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isStatsLoading.set(false))
      )
      .subscribe({
        next: (res) => {
          if (res?.success && res.data) {
            this.stats.set(res.data);
            if (this.isAccredited()) {
              this.loadPeriodsStructure(promotionId);
            } else {
              this.loadFlatSubjects(promotionId);
            }
          }
        },
        error: (err) =>
          this.error.set(
            translatePromotionError(
              err,
              'Une erreur réseau est survenue lors du chargement des statistiques.'
            )
          )
      });
  }

  private loadPeriodsStructure(promotionId: number): void {
    this.isPeriodsLoading.set(true);
    this.periodService
      .getPeriodsByPromotionId(promotionId)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isPeriodsLoading.set(false))
      )
      .subscribe({
        next: (res) => {
          if (res?.success && res.data) {
            const sorted = [...res.data].sort(
              (a, b) => (a.orderIndex ?? 0) - (b.orderIndex ?? 0)
            );
            this.periods.set(sorted);
          }
        },
        error: (err) =>
          this.error.set(
            translatePromotionError(err, 'Impossible de charger les périodes académiques.')
          )
      });
  }
}
