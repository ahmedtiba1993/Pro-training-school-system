import { CommonModule, CurrencyPipe, DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { Observable, finalize } from 'rxjs';
import {
  AcceleratedPromotionControllerService,
  AcceleratedPromotionRequest,
  AcceleratedPromotionResponse,
  AcceleratedPromotionUpdateRequest,
  ApiResponseAcceleratedPromotionResponse,
  ApiResponseContinuousPromotionResponse,
  ApiResponseListAcceleratedPromotionResponse,
  ApiResponseListContinuousPromotionResponse,
  ApiResponsePageResponseAcceleratedPromotionResponse,
  ApiResponsePageResponseContinuousPromotionResponse,
  ContinuousPromotionControllerService,
  ContinuousPromotionRequest,
  ContinuousPromotionResponse,
  ContinuousPromotionUpdateRequest,
  Pageable,
  PromotionControllerService,
  PromotionStatisticsResponse,
  TrainingControllerService,
  TrainingResponse
} from '../../../../../../core/api';
import { PaginationComponent } from '../../../../../../shared/components/pagination/pagination';
import { ToastService } from '../../../../../../shared/services/toast.service';
import {
  calculateCapacityPercentage,
  minCapacityValidator,
  nonBlankValidator,
  sessionDatesValidator,
  translatePromotionError
} from '../../utils/promotion-validators';

export type NonAccreditedSessionType = 'ACCELERATED' | 'CONTINUOUS';
export type NonAccreditedPromotion = AcceleratedPromotionResponse | ContinuousPromotionResponse;
type SessionStatus = AcceleratedPromotionResponse.StatusEnum;

const FEATURED_LIMIT = 4;
const MODAL_ACTIVE_LIMIT = 100;

@Component({
  selector: 'app-non-accredited-session',
  standalone: true,
  imports: [CommonModule, DatePipe, CurrencyPipe, ReactiveFormsModule, PaginationComponent],
  templateUrl: './non-accredited-session.html',
  host: {
    '(document:keydown.escape)': 'onEscapeKey()'
  }
})
export class NonAccreditedSession implements OnInit {
  public readonly sessionType = input.required<NonAccreditedSessionType>();

  private readonly acceleratedService = inject(AcceleratedPromotionControllerService);
  private readonly continuousService = inject(ContinuousPromotionControllerService);
  private readonly promotionControllerService = inject(PromotionControllerService);
  private readonly trainingService = inject(TrainingControllerService);
  private readonly fb = inject(FormBuilder);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  public readonly isAccelerated = computed(() => this.sessionType() === 'ACCELERATED');
  public readonly isContinuous = computed(() => !this.isAccelerated());
  public readonly pageTitle = computed(() =>
    this.isAccelerated() ? 'Sessions de Formations Accélérées' : 'Sessions de Formations Continues'
  );
  public readonly pageSubtitle = computed(() =>
    this.isAccelerated()
      ? 'Vue globale de toutes les cohortes intensives et bootcamps'
      : 'Vue globale de toutes les promotions de formation continue'
  );
  public readonly createModalTitle = computed(() =>
    this.isAccelerated() ? 'Planifier une Session Accélérée' : 'Planifier une Formation Continue'
  );
  public readonly namePlaceholder = computed(() =>
    this.isAccelerated()
      ? 'ex: INTENSIVE JAVA BOOTCAMP 2026'
      : 'ex: FORMATION CONTINUE JAVA AVANCÉ 2026'
  );
  public readonly activeModalTitle = computed(() =>
    this.isAccelerated() ? 'Sessions Accélérées Actives' : 'Sessions Continues Actives'
  );

  // List & pagination
  public readonly sessions = signal<NonAccreditedPromotion[]>([]);
  public readonly isLoading = signal<boolean>(true);
  public readonly error = signal<string | null>(null);
  public readonly currentPage = signal<number>(0);
  public readonly pageSize = computed<number>(() => (this.isAccelerated() ? 5 : 10));
  public readonly totalElements = signal<number>(0);

  // Statistics
  public readonly stats = signal<PromotionStatisticsResponse | null>(null);
  public readonly plannedCount = computed(() => this.stats()?.planned ?? 0);
  public readonly enrollmentCount = computed(() => this.stats()?.enrollment ?? 0);
  public readonly inProgressCount = computed(() => this.stats()?.inProgress ?? 0);
  public readonly closingCount = computed(() => this.stats()?.closing ?? 0);
  public readonly totalEnrollmentsCount = computed(() => this.stats()?.totalEnrollments ?? 0);

  // Details & status workflow modal
  public readonly isDetailsModalOpen = signal<boolean>(false);
  public readonly isLoadingDetails = signal<boolean>(false);
  public readonly selectedSession = signal<NonAccreditedPromotion | null>(null);
  public readonly selectedContinuousSession = computed<ContinuousPromotionResponse | null>(() =>
    this.isContinuous() ? (this.selectedSession() as ContinuousPromotionResponse | null) : null
  );
  public readonly isConfirmModalOpen = signal<boolean>(false);
  public readonly pendingStatusChange = signal<SessionStatus | null>(null);
  public readonly requiresCancellationReason = computed(
    () => this.pendingStatusChange() === 'CANCELLED'
  );
  public readonly isChangingStatus = signal<boolean>(false);
  public readonly cancellationReasonControl = this.fb.nonNullable.control('', [
    nonBlankValidator,
    Validators.maxLength(500)
  ]);
  public readonly statusConfirmForm = this.fb.group({
    cancellationReason: this.cancellationReasonControl
  });

  // Form modal (create / edit)
  public readonly isFormModalOpen = signal<boolean>(false);
  public readonly isSubmitting = signal<boolean>(false);
  public readonly editingSessionId = signal<number | null>(null);
  public readonly currentEditSession = signal<NonAccreditedPromotion | null>(null);
  public readonly activeTrainings = signal<TrainingResponse[]>([]);
  public readonly isTrainingsLoading = signal<boolean>(false);

  // Active sessions modal
  public readonly isActiveSessionsModalOpen = signal<boolean>(false);
  public readonly allActiveSessions = signal<NonAccreditedPromotion[]>([]);
  public readonly isLoadingAllActive = signal<boolean>(false);
  public readonly activeSessions = signal<NonAccreditedPromotion[]>([]);

  public readonly sessionForm = this.fb.group(
    {
      name: ['', [nonBlankValidator, Validators.minLength(3), Validators.maxLength(255)]],
      trainingId: ['', [Validators.required]],
      startDate: ['', [Validators.required]],
      endDate: ['', [Validators.required]],
      registrationOpeningDate: ['', [Validators.required]],
      registrationDeadline: ['', [Validators.required]],
      registrationFee: [0, [Validators.required, Validators.min(0)]],
      tuitionFee: [0, [Validators.required, Validators.min(0)]],
      capacity: [1, [Validators.required, Validators.min(1)]],
      minCapacity: [1 as number | null, [Validators.required, Validators.min(1)]]
    },
    { validators: [sessionDatesValidator, minCapacityValidator] }
  );

  ngOnInit(): void {
    this.refreshAll();
  }

  public onEscapeKey(): void {
    if (this.isConfirmModalOpen() && !this.isChangingStatus()) {
      this.closeConfirmModal();
      return;
    }
    if (this.isFormModalOpen() && !this.isSubmitting()) {
      this.closeFormModal();
      return;
    }
    if (this.isDetailsModalOpen() && !this.isChangingStatus()) {
      this.closeDetailsModal();
      return;
    }
    if (this.isActiveSessionsModalOpen()) {
      this.closeActiveSessionsModal();
    }
  }

  public refreshAll(): void {
    this.loadSessions();
    this.loadStatusCounts();
    this.loadActiveSessions();
  }

  public loadSessions(): void {
    this.isLoading.set(true);
    this.error.set(null);
    const pageable: Pageable = { page: this.currentPage(), size: this.pageSize() };

    const request$: Observable<
      | ApiResponsePageResponseAcceleratedPromotionResponse
      | ApiResponsePageResponseContinuousPromotionResponse
    > = this.isAccelerated()
      ? this.acceleratedService.getAllAcceleratedPromotions(pageable)
      : this.continuousService.getAllContinuousPromotions(pageable);

    request$
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isLoading.set(false))
      )
      .subscribe({
        next: (response) => {
          if (response.success && response.data) {
            this.sessions.set(response.data.content ?? []);
            this.totalElements.set(response.data.totalElements ?? 0);
          }
        },
        error: (err) => {
          this.sessions.set([]);
          this.totalElements.set(0);
          const msg = translatePromotionError(err, 'Impossible de charger les sessions.');
          this.error.set(msg);
          this.toast.error(msg);
        }
      });
  }

  public loadStatusCounts(): void {
    this.promotionControllerService
      .getPromotionStatistics(this.sessionType())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          if (response.success && response.data) {
            this.stats.set(response.data);
          }
        },
        error: (err) =>
          this.toast.error(translatePromotionError(err, 'Impossible de charger les statistiques.'))
      });
  }

  public loadActiveSessions(): void {
    const request$: Observable<
      ApiResponseListAcceleratedPromotionResponse | ApiResponseListContinuousPromotionResponse
    > = this.isAccelerated()
      ? this.acceleratedService.getAcceleratedPromotionsByStatus('IN_PROGRESS', FEATURED_LIMIT)
      : this.continuousService.getContinuousPromotionsByStatus('IN_PROGRESS', FEATURED_LIMIT);

    request$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (response) => {
        if (response.success && response.data) {
          this.activeSessions.set(response.data.slice(0, FEATURED_LIMIT));
        }
      },
      error: () => this.activeSessions.set([])
    });
  }

  public openActiveSessionsModal(): void {
    this.isActiveSessionsModalOpen.set(true);
    this.isLoadingAllActive.set(true);

    const request$: Observable<
      ApiResponseListAcceleratedPromotionResponse | ApiResponseListContinuousPromotionResponse
    > = this.isAccelerated()
      ? this.acceleratedService.getAcceleratedPromotionsByStatus('IN_PROGRESS', MODAL_ACTIVE_LIMIT)
      : this.continuousService.getContinuousPromotionsByStatus('IN_PROGRESS', MODAL_ACTIVE_LIMIT);

    request$
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isLoadingAllActive.set(false))
      )
      .subscribe({
        next: (response) => {
          this.allActiveSessions.set(response.success && response.data ? response.data : []);
        },
        error: (err) => {
          this.allActiveSessions.set([]);
          this.toast.error(
            translatePromotionError(err, 'Impossible de charger les sessions actives.')
          );
        }
      });
  }

  public closeActiveSessionsModal(): void {
    this.isActiveSessionsModalOpen.set(false);
    this.allActiveSessions.set([]);
  }

  public loadActiveTrainings(): void {
    this.isTrainingsLoading.set(true);
    this.trainingService
      .getAllActiveTrainings(this.sessionType())
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isTrainingsLoading.set(false))
      )
      .subscribe({
        next: (response) => {
          if (response.success && response.data) {
            this.activeTrainings.set(response.data);
          }
        },
        error: (err) =>
          this.toast.error(translatePromotionError(err, 'Impossible de charger les formations.'))
      });
  }

  public onPageChange(newPage: number): void {
    if (newPage < 0 || newPage === this.currentPage()) {
      return;
    }
    this.currentPage.set(newPage);
    this.loadSessions();
  }

  public canEditSession(session: NonAccreditedPromotion): boolean {
    if (!session.id || session.status === 'COMPLETED' || session.status === 'CANCELLED') {
      return false;
    }
    if (this.isContinuous() && session.status === 'CLOSING') {
      return false;
    }
    return true;
  }

  public openCreateModal(): void {
    this.editingSessionId.set(null);
    this.currentEditSession.set(null);

    this.sessionForm.enable();
    this.sessionForm.reset({
      name: '',
      trainingId: '',
      startDate: '',
      endDate: '',
      registrationOpeningDate: '',
      registrationDeadline: '',
      registrationFee: 0,
      tuitionFee: 0,
      capacity: 1,
      minCapacity: this.isContinuous() ? 1 : null
    });

    if (this.isAccelerated()) {
      this.sessionForm.get('minCapacity')?.disable({ emitEvent: false });
    }

    this.loadActiveTrainings();
    this.isFormModalOpen.set(true);
  }

  public openEditModal(session: NonAccreditedPromotion): void {
    if (!this.canEditSession(session) || !session.id) {
      return;
    }

    this.editingSessionId.set(session.id);
    this.currentEditSession.set(session);
    this.sessionForm.enable();

    this.sessionForm.patchValue({
      name: session.name ?? '',
      trainingId: session.trainingId != null ? String(session.trainingId) : '',
      startDate: this.formatDateForInput(session.startDate),
      endDate: this.formatDateForInput(session.endDate),
      registrationOpeningDate: this.formatDateForInput(session.registrationOpeningDate),
      registrationDeadline: this.formatDateForInput(session.registrationDeadline),
      registrationFee: session.registrationFee ?? 0,
      tuitionFee: session.tuitionFee ?? 0,
      capacity: session.capacity ?? 1,
      minCapacity: this.isContinuous()
        ? ((session as ContinuousPromotionResponse).minCapacity ?? 1)
        : null
    });

    this.sessionForm.get('trainingId')?.disable({ emitEvent: false });

    if ((session.enrollmentCount ?? 0) > 0) {
      this.sessionForm.get('registrationFee')?.disable({ emitEvent: false });
      this.sessionForm.get('tuitionFee')?.disable({ emitEvent: false });
    }

    if (this.isAccelerated()) {
      this.sessionForm.get('minCapacity')?.disable({ emitEvent: false });
      if (session.status !== 'PLANNED' && session.status !== 'ENROLLMENT') {
        this.sessionForm.get('startDate')?.disable({ emitEvent: false });
      }
    } else {
      if (session.status === 'IN_PROGRESS') {
        this.sessionForm.get('registrationOpeningDate')?.disable({ emitEvent: false });
        this.sessionForm.get('registrationDeadline')?.disable({ emitEvent: false });
        this.sessionForm.get('startDate')?.disable({ emitEvent: false });
        this.sessionForm.get('minCapacity')?.disable({ emitEvent: false });
      } else if ((session.enrollmentCount ?? 0) > 0) {
        this.sessionForm.get('registrationOpeningDate')?.disable({ emitEvent: false });
      }
    }

    this.loadActiveTrainings();
    this.isDetailsModalOpen.set(false);
    this.isFormModalOpen.set(true);
  }

  public closeFormModal(): void {
    this.isFormModalOpen.set(false);
    this.editingSessionId.set(null);
    this.currentEditSession.set(null);
  }

  public submitForm(): void {
    if (this.sessionForm.invalid || this.isSubmitting()) {
      this.sessionForm.markAllAsTouched();
      this.toast.error('Veuillez corriger les champs invalides du formulaire.');
      return;
    }

    this.isSubmitting.set(true);
    const raw = this.sessionForm.getRawValue();
    const editId = this.editingSessionId();

    if (editId !== null) {
      const baseUpdatePayload = {
        name: (raw.name ?? '').trim(),
        registrationOpeningDate: raw.registrationOpeningDate ?? '',
        registrationDeadline: raw.registrationDeadline ?? '',
        startDate: raw.startDate ?? '',
        endDate: raw.endDate ?? '',
        registrationFee: Number(raw.registrationFee ?? 0),
        tuitionFee: Number(raw.tuitionFee ?? 0),
        capacity: Number(raw.capacity ?? 1)
      };

      const request$ = this.isAccelerated()
        ? this.acceleratedService.updateAcceleratedPromotion(
            editId,
            baseUpdatePayload as AcceleratedPromotionUpdateRequest
          )
        : this.continuousService.updateContinuousPromotion(editId, {
            ...baseUpdatePayload,
            minCapacity: Number(raw.minCapacity ?? 1)
          } as ContinuousPromotionUpdateRequest);

      request$
        .pipe(
          takeUntilDestroyed(this.destroyRef),
          finalize(() => this.isSubmitting.set(false))
        )
        .subscribe({
          next: (response) => {
            if (response.success) {
              this.toast.success('Session mise à jour avec succès !');
              this.closeFormModal();
              this.refreshAll();
            } else {
              this.toast.error(translatePromotionError(response, 'Erreur lors de la modification.'));
            }
          },
          error: (err) => {
            this.toast.error(translatePromotionError(err, 'Erreur lors de la modification.'));
          }
        });
      return;
    }

    const baseCreatePayload = {
      name: (raw.name ?? '').trim(),
      registrationOpeningDate: raw.registrationOpeningDate ?? '',
      registrationDeadline: raw.registrationDeadline ?? '',
      startDate: raw.startDate ?? '',
      endDate: raw.endDate ?? '',
      registrationFee: Number(raw.registrationFee ?? 0),
      tuitionFee: Number(raw.tuitionFee ?? 0),
      capacity: Number(raw.capacity ?? 1),
      trainingId: Number(raw.trainingId)
    };

    const create$ = this.isAccelerated()
      ? this.acceleratedService.createAcceleratedPromotion(
          baseCreatePayload as AcceleratedPromotionRequest
        )
      : this.continuousService.createContinuousPromotion({
          ...baseCreatePayload,
          minCapacity: Number(raw.minCapacity ?? 1)
        } as ContinuousPromotionRequest);

    create$
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isSubmitting.set(false))
      )
      .subscribe({
        next: (response) => {
          if (response.success) {
            this.toast.success('Session créée avec succès !');
            this.closeFormModal();
            this.refreshAll();
          } else {
            this.toast.error(translatePromotionError(response, 'Erreur lors de la création.'));
          }
        },
        error: (err) => {
          this.toast.error(translatePromotionError(err, 'Erreur lors de la création.'));
        }
      });
  }

  public openDetailsModal(session: NonAccreditedPromotion): void {
    if (!session.id) return;
    this.isDetailsModalOpen.set(true);
    this.isLoadingDetails.set(true);
    this.selectedSession.set(null);

    const request$: Observable<
      ApiResponseAcceleratedPromotionResponse | ApiResponseContinuousPromotionResponse
    > = this.isAccelerated()
      ? this.acceleratedService.getAcceleratedPromotionById(session.id)
      : this.continuousService.getContinuousPromotionById(session.id);

    request$
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isLoadingDetails.set(false))
      )
      .subscribe({
        next: (response) => {
          if (response.success && response.data) {
            this.selectedSession.set(response.data);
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
    this.selectedSession.set(null);
  }

  public getAvailableNextStatuses(currentStatus?: SessionStatus | string): SessionStatus[] {
    switch (currentStatus) {
      case 'PLANNED':
        return ['ENROLLMENT', 'CANCELLED'];
      case 'ENROLLMENT':
        return ['IN_PROGRESS', 'CANCELLED'];
      case 'IN_PROGRESS':
        return this.isAccelerated() ? ['CLOSING', 'CANCELLED'] : ['CLOSING'];
      case 'CLOSING':
        return ['COMPLETED'];
      default:
        return [];
    }
  }

  public getActionLabel(targetStatus: SessionStatus): string {
    switch (targetStatus) {
      case 'ENROLLMENT':
        return 'Ouvrir les inscriptions';
      case 'IN_PROGRESS':
        return 'Démarrer la session';
      case 'CLOSING':
        return 'Passer en clôture';
      case 'COMPLETED':
        return 'Clôturer la session';
      case 'CANCELLED':
        return 'Annuler la session';
      default:
        return targetStatus;
    }
  }

  public getActionStyle(targetStatus: SessionStatus): string {
    if (targetStatus === 'CANCELLED') {
      return 'bg-rose-50 text-rose-600 hover:bg-rose-100 hover:text-rose-700';
    }
    if (targetStatus === 'COMPLETED') {
      return 'bg-emerald-600 text-white hover:bg-emerald-700';
    }
    return 'bg-indigo-600 text-white hover:bg-indigo-700 shadow-sm';
  }

  public isStatusActionDisabled(
    targetStatus: SessionStatus,
    session?: NonAccreditedPromotion | null
  ): boolean {
    return (
      targetStatus === 'IN_PROGRESS' &&
      session?.status === 'ENROLLMENT' &&
      (session.enrollmentCount ?? 0) <= 0
    );
  }

  public getStatusActionTooltip(
    targetStatus: SessionStatus,
    session?: NonAccreditedPromotion | null
  ): string | null {
    if (this.isStatusActionDisabled(targetStatus, session)) {
      return 'Impossible de démarrer la session : au moins un apprenant inscrit est requis.';
    }
    return null;
  }

  public promptStatusChange(targetStatus: SessionStatus): void {
    const session = this.selectedSession();
    if (this.isStatusActionDisabled(targetStatus, session)) {
      this.toast.error(
        'Impossible de démarrer la session : au moins un apprenant inscrit est requis.'
      );
      return;
    }
    this.cancellationReasonControl.reset('');
    this.pendingStatusChange.set(targetStatus);
    this.isConfirmModalOpen.set(true);
  }

  public closeConfirmModal(): void {
    this.isConfirmModalOpen.set(false);
    this.pendingStatusChange.set(null);
    this.cancellationReasonControl.reset('');
  }

  public confirmStatusChange(): void {
    const targetStatus = this.pendingStatusChange();
    const session = this.selectedSession();

    if (!session?.id || !targetStatus || this.isChangingStatus()) return;

    if (this.isStatusActionDisabled(targetStatus, session)) {
      this.closeConfirmModal();
      this.toast.error(
        'Impossible de démarrer la session : au moins un apprenant inscrit est requis.'
      );
      return;
    }

    if (this.requiresCancellationReason() && this.cancellationReasonControl.invalid) {
      this.cancellationReasonControl.markAsTouched();
      this.toast.error("Veuillez saisir un motif d'annulation valide (max 500 caractères).");
      return;
    }

    this.isChangingStatus.set(true);
    const trimmedReason = this.requiresCancellationReason()
      ? this.cancellationReasonControl.value.trim()
      : undefined;

    const request$ = this.isAccelerated()
      ? trimmedReason !== undefined
        ? this.acceleratedService.changeAcceleratedStatus(session.id, targetStatus, trimmedReason)
        : this.acceleratedService.changeAcceleratedStatus(session.id, targetStatus)
      : trimmedReason !== undefined
        ? this.continuousService.changeContinuousStatus(session.id, targetStatus, trimmedReason)
        : this.continuousService.changeContinuousStatus(session.id, targetStatus);

    request$
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isChangingStatus.set(false))
      )
      .subscribe({
        next: () => {
          const updatedSession: NonAccreditedPromotion =
            trimmedReason !== undefined
              ? { ...session, status: targetStatus, cancellationReason: trimmedReason }
              : { ...session, status: targetStatus };
          this.selectedSession.set(updatedSession);
          this.toast.success(
            `Statut mis à jour : "${this.getStatusConfig(targetStatus).label}".`
          );
          this.closeConfirmModal();
          this.refreshAll();
        },
        error: (err) => {
          this.closeConfirmModal();
          this.toast.error(
            translatePromotionError(err, 'Erreur lors du changement de statut.')
          );
        }
      });
  }

  public navigateToSubjects(promotionId?: number): void {
    if (!promotionId) return;
    const segment = this.isAccelerated() ? 'accelerated' : 'continuous';
    this.router.navigate(['/admin/promotions', segment, promotionId, 'subjects']);
  }

  public getCapacityFillPercent(enrollment?: number, capacity?: number): number {
    return calculateCapacityPercentage(enrollment, capacity);
  }

  private formatDateForInput(dateVal?: string): string {
    if (!dateVal) return '';
    return dateVal.length >= 10 ? dateVal.slice(0, 10) : dateVal;
  }

  public getStatusConfig(status?: string): { label: string; classes: string } {
    switch (status) {
      case 'PLANNED':
        return { label: 'Planifiée', classes: 'bg-slate-100 text-slate-700 border-slate-200' };
      case 'ENROLLMENT':
        return { label: 'Inscriptions', classes: 'bg-sky-50 text-sky-700 border-sky-200' };
      case 'IN_PROGRESS':
        return { label: 'En cours', classes: 'bg-indigo-50 text-indigo-700 border-indigo-200' };
      case 'CLOSING':
        return { label: 'En clôture', classes: 'bg-amber-50 text-amber-700 border-amber-200' };
      case 'COMPLETED':
        return { label: 'Terminée', classes: 'bg-emerald-50 text-emerald-700 border-emerald-200' };
      case 'CANCELLED':
        return { label: 'Annulée', classes: 'bg-rose-50 text-rose-700 border-rose-200' };
      default:
        return {
          label: status || 'Non défini',
          classes: 'bg-gray-50 text-gray-700 border-gray-200'
        };
    }
  }

  public getDurationTranslation(unit?: string): string {
    switch (unit) {
      case 'YEARS':
        return 'Ans';
      case 'MONTHS':
        return 'Mois';
      case 'WEEKS':
        return 'Semaines';
      case 'DAYS':
        return 'Jours';
      case 'HOURS':
        return 'Heures';
      default:
        return unit ?? '';
    }
  }
}
