import {Component, computed, inject, OnInit, signal} from '@angular/core';
import {CommonModule, DatePipe, CurrencyPipe} from '@angular/common';
import {FormBuilder, FormGroup, ReactiveFormsModule, Validators} from '@angular/forms';
import {PaginationComponent} from '../../../../../shared/components/pagination/pagination';
import {
  ContinuousPromotionControllerService,
  ContinuousPromotionResponse,
  TrainingControllerService,
  TrainingResponse,
  PromotionControllerService,
  PromotionStatisticsResponse
} from '../../../../../core/api';
import {Router} from '@angular/router';

@Component({
  selector: 'app-continuous',
  standalone: true,
  imports: [CommonModule, DatePipe, CurrencyPipe, ReactiveFormsModule, PaginationComponent],
  templateUrl: './continuous.html',
  styleUrl: './continuous.css'
})
export class Continuous implements OnInit {
  // --- INJECTIONS ---
  private continuousService = inject(ContinuousPromotionControllerService);
  private promotionControllerService = inject(PromotionControllerService);
  private trainingService = inject(TrainingControllerService);
  private fb = inject(FormBuilder);
  private readonly router = inject(Router);

  // --- STATE : LIST ---
  sessions = signal<ContinuousPromotionResponse[]>([]);
  isLoading = signal<boolean>(true);

  // --- STATE : STATISTICS ---
  stats = signal<PromotionStatisticsResponse | null>(null);
  plannedCount = computed(() => this.stats()?.planned ?? 0);
  enrollmentCount = computed(() => this.stats()?.enrollment ?? 0);
  inProgressCount = computed(() => this.stats()?.inProgress ?? 0);
  closingCount = computed(() => this.stats()?.closing ?? 0);
  totalEnrollmentsCount = computed(() => this.stats()?.totalEnrollments ?? 0);

  // --- PAGINATION ---
  currentPage = signal<number>(0);
  pageSize = signal<number>(10);
  totalElements = signal<number>(0);

  // --- STATE : DETAILS MODAL & WORKFLOW ---
  isDetailsModalOpen = signal<boolean>(false);
  isLoadingDetails = signal<boolean>(false);
  selectedSession = signal<ContinuousPromotionResponse | null>(null);

  isConfirmModalOpen = signal<boolean>(false);
  pendingStatusChange = signal<string | null>(null);
  isChangingStatus = signal<boolean>(false);

  // --- STATE : FORM MODAL (CREATION / MODIFICATION) ---
  isFormModalOpen = signal<boolean>(false);
  isSubmitting = signal<boolean>(false);
  editingSessionId = signal<number | null>(null);
  currentEditSession = signal<ContinuousPromotionResponse | null>(null);
  activeTrainings = signal<TrainingResponse[]>([]);

  // State for the modal listing ALL active sessions
  isActiveSessionsModalOpen = signal<boolean>(false);
  allActiveSessions = signal<ContinuousPromotionResponse[]>([]);
  isLoadingAllActive = signal<boolean>(false);
  activeSessions = signal<ContinuousPromotionResponse[]>([]);

  // Reactive Form
  sessionForm: FormGroup = this.fb.group({
    name: ['', [Validators.required, Validators.minLength(3)]],
    trainingId: ['', [Validators.required]],
    startDate: ['', [Validators.required]],
    endDate: ['', [Validators.required]],
    registrationOpeningDate: ['', [Validators.required]],
    registrationDeadline: ['', [Validators.required]],
    registrationFee: [0, [Validators.required, Validators.min(0)]],
    tuitionFee: [0, [Validators.required, Validators.min(0)]],
    capacity: [0, [Validators.required, Validators.min(1)]]
  });

  ngOnInit(): void {
    this.loadSessions();
    this.loadStatusCounts();
    this.loadActiveSessions();
  }

  // ==========================================
  // API READ (GET)
  // ==========================================

  loadSessions(): void {
    this.isLoading.set(true);
    this.continuousService
      .getAllContinuousPromotions(this.currentPage(), this.pageSize())
      .subscribe({
        next: (response: any) => {
          if (response.success && response.data) {
            this.sessions.set(response.data.content);
            this.totalElements.set(response.data.totalElements || 0);
          }
          this.isLoading.set(false);
        },
        error: err => {
          console.error('Error loading continuous sessions', err);
          this.isLoading.set(false);
          this.sessions.set([]);
        }
      });
  }

  loadStatusCounts(): void {
    this.promotionControllerService.getPromotionStatistics('CONTINUOUS').subscribe({
      next: (response) => {
        if (response.success && response.data) {
          this.stats.set(response.data);
        }
      },
      error: (err) => console.error('Error loading continuous statistics', err)
    });
  }

  // Limited to 4 for featured display via the "limit" API parameter
  loadActiveSessions(): void {
    this.continuousService.getContinuousPromotionByStatus('IN_PROGRESS' as any, 4).subscribe({
      next: (response: any) => {
        if (response.success && response.data) {
          // The API directly returns a List<> for this endpoint
          this.activeSessions.set(response.data);
        }
      },
      error: err => console.error('Error loading featured active sessions', err)
    });
  }

  // Displays all active sessions in the modal
  openActiveSessionsModal(): void {
    this.isActiveSessionsModalOpen.set(true);
    this.isLoadingAllActive.set(true);

    this.continuousService
      .getContinuousPromotionByStatus('IN_PROGRESS' as any, undefined)
      .subscribe({
        next: (response: any) => {
          if (response.success && response.data) {
            this.allActiveSessions.set(response.data);
          }
          this.isLoadingAllActive.set(false);
        },
        error: err => {
          console.error('Error loading all active sessions', err);
          this.isLoadingAllActive.set(false);
        }
      });
  }

  closeActiveSessionsModal(): void {
    this.isActiveSessionsModalOpen.set(false);
  }

  loadActiveTrainings(): void {
    // Change here: 'CONTINUOUS' level instead of 'ACCELERATED'
    this.trainingService.getAllActiveTrainings('CONTINUOUS' as any).subscribe({
      next: (response: any) => {
        if (response.success && response.data) {
          this.activeTrainings.set(response.data);
        }
      },
      error: err => console.error('Error loading trainings', err)
    });
  }

  onPageChange(newPage: number): void {
    this.currentPage.set(newPage);
    this.loadSessions();
  }

  // ==========================================
  // MODAL : FORM (POST / PUT)
  // ==========================================

  openCreateModal(): void {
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
      tuitionFee: 0, // Default value adjusted for continuous training
      capacity: 0
    });

    this.loadActiveTrainings();
    this.isFormModalOpen.set(true);
  }

  openEditModal(session: ContinuousPromotionResponse): void {
    if (session.status === 'COMPLETED' || session.status === 'CANCELLED') return;

    this.editingSessionId.set(session.id!);
    this.currentEditSession.set(session);
    this.sessionForm.enable();

    this.sessionForm.patchValue({
      name: session.name,
      trainingId: session.trainingId,
      startDate: this.formatDateForInput(session.startDate),
      endDate: this.formatDateForInput(session.endDate),
      registrationOpeningDate: this.formatDateForInput(session.registrationOpeningDate),
      registrationDeadline: this.formatDateForInput(session.registrationDeadline),
      registrationFee: session.registrationFee,
      tuitionFee: session.tuitionFee,
      capacity: session.capacity
    });

    if (session.enrollmentCount! > 0) {
      this.sessionForm.get('registrationFee')?.disable();
      this.sessionForm.get('tuitionFee')?.disable();
    }
    if (session.status !== 'PLANNED' && session.status !== 'ENROLLMENT') {
      this.sessionForm.get('startDate')?.disable();
    }

    this.loadActiveTrainings();
    this.isDetailsModalOpen.set(false);
    this.isFormModalOpen.set(true);
  }

  closeFormModal(): void {
    this.isFormModalOpen.set(false);
  }

  submitForm(): void {
    if (this.sessionForm.invalid) {
      this.sessionForm.markAllAsTouched();
      return;
    }

    this.isSubmitting.set(true);
    const payload = this.sessionForm.getRawValue();

    if (this.editingSessionId()) {
      this.continuousService
        .updateContinuousPromotion(this.editingSessionId()!, payload)
        .subscribe({
          next: (response: any) => {
            if (response.success) {
              this.loadSessions();
              this.closeFormModal();
            }
            this.isSubmitting.set(false);
          },
          error: err => {
            console.error('Error during modification', err);
            this.isSubmitting.set(false);
          }
        });
    } else {
      this.continuousService.createContinuousPromotion(payload).subscribe({
        next: (response: any) => {
          if (response.success) {
            this.loadSessions();
            this.loadStatusCounts();
            this.closeFormModal();
          }
          this.isSubmitting.set(false);
        },
        error: err => {
          console.error('Error during creation', err);
          this.isSubmitting.set(false);
        }
      });
    }
  }

  // ==========================================
  // MODAL : DETAILS & WORKFLOW (PATCH)
  // ==========================================

  openDetailsModal(session: ContinuousPromotionResponse): void {
    this.isDetailsModalOpen.set(true);
    this.isLoadingDetails.set(true);
    this.selectedSession.set(null);

    this.continuousService.getContinuousPromotionById(session.id!).subscribe({
      next: (response: any) => {
        if (response.success && response.data) {
          this.selectedSession.set(response.data);
        }
        this.isLoadingDetails.set(false);
      },
      error: () => this.isLoadingDetails.set(false)
    });
  }

  closeDetailsModal(): void {
    this.isDetailsModalOpen.set(false);
    setTimeout(() => this.selectedSession.set(null), 300);
  }

  getAvailableNextStatuses(currentStatus: string): string[] {
    switch (currentStatus) {
      case 'PLANNED':
      case 'DRAFT':
        return ['ENROLLMENT', 'CANCELLED'];
      case 'ENROLLMENT':
        return ['IN_PROGRESS', 'CANCELLED'];
      case 'IN_PROGRESS':
        return ['CLOSING', 'CANCELLED'];
      case 'CLOSING':
      case 'EVALUATION':
        return ['COMPLETED'];
      default:
        return [];
    }
  }

  getActionLabel(targetStatus: string): string {
    switch (targetStatus) {
      case 'ENROLLMENT':
        return 'Ouvrir les inscriptions';
      case 'IN_PROGRESS':
        return 'Démarrer la session';
      case 'CLOSING':
      case 'EVALUATION':
        return 'Passer en clôture';
      case 'COMPLETED':
        return 'Clôturer la session';
      case 'CANCELLED':
        return 'Annuler la session';
      default:
        return targetStatus;
    }
  }

  getActionStyle(targetStatus: string): string {
    if (targetStatus === 'CANCELLED')
      return 'bg-rose-50 text-rose-600 hover:bg-rose-100 hover:text-rose-700';
    if (targetStatus === 'COMPLETED') return 'bg-emerald-600 text-white hover:bg-emerald-700';
    return 'bg-indigo-600 text-white hover:bg-indigo-700 shadow-sm';
  }

  promptStatusChange(targetStatus: string): void {
    this.pendingStatusChange.set(targetStatus);
    this.isConfirmModalOpen.set(true);
  }

  closeConfirmModal(): void {
    this.isConfirmModalOpen.set(false);
    setTimeout(() => this.pendingStatusChange.set(null), 200);
  }

  confirmStatusChange(): void {
    const targetStatus = this.pendingStatusChange();
    const session = this.selectedSession();

    if (!session || !session.id || !targetStatus) return;
    this.isChangingStatus.set(true);

    // The Java API expects 'status' as a @RequestParam
    this.continuousService.changeContinuousStatus(session.id, targetStatus as any).subscribe({
      next: () => {
        this.selectedSession.set({
          ...session,
          status: targetStatus as ContinuousPromotionResponse['status']
        });
        this.loadSessions();
        this.loadStatusCounts();
        this.isChangingStatus.set(false);
        this.closeConfirmModal();
        this.loadActiveSessions();
      },
      error: err => {
        console.error('Error changing status', err);
        this.isChangingStatus.set(false);
      }
    });
  }


  public navigateToSubjects(promotionId: number): void {
    if (!promotionId) return;
    this.router.navigate(['/admin/promotions/continuous', promotionId, 'subjects']);
  }

  // ==========================================
  // UTILS & HELPERS
  // ==========================================

  private formatDateForInput(dateVal: any): string {
    if (!dateVal) return '';
    if (typeof dateVal === 'string') return dateVal.split('T')[0];
    if (dateVal instanceof Date) {
      const y = dateVal.getFullYear();
      const m = String(dateVal.getMonth() + 1).padStart(2, '0');
      const d = String(dateVal.getDate()).padStart(2, '0');
      return `${y}-${m}-${d}`;
    }
    return '';
  }

  getStatusConfig(status: string) {
    switch (status) {
      case 'PLANNED':
      case 'DRAFT':
        return {label: 'Planifiée', classes: 'bg-slate-100 text-slate-700 border-slate-200'};
      case 'ENROLLMENT':
        return {label: 'Inscriptions', classes: 'bg-sky-50 text-sky-700 border-sky-200'};
      case 'IN_PROGRESS':
        return {label: 'En cours', classes: 'bg-indigo-50 text-indigo-700 border-indigo-200'};
      case 'CLOSING':
      case 'EVALUATION':
        return {label: 'En clôture', classes: 'bg-amber-50 text-amber-700 border-amber-200'};
      case 'COMPLETED':
        return {label: 'Terminée', classes: 'bg-emerald-50 text-emerald-700 border-emerald-200'};
      case 'CANCELLED':
        return {label: 'Annulée', classes: 'bg-rose-50 text-rose-700 border-rose-200'};
      default:
        return {label: status, classes: 'bg-gray-50 text-gray-700 border-gray-200'};
    }
  }

  getDurationTranslation(unit: string): string {
    switch (unit) {
      case 'MONTHS':
        return 'Mois';
      case 'WEEKS':
        return 'Semaines';
      case 'DAYS':
        return 'Jours';
      case 'HOURS':
        return 'Heures';
      default:
        return unit;
    }
  }
}
