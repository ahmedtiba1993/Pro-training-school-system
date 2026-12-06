import { Component, OnInit, inject, signal, computed, HostListener } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DatePipe, NgClass } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ToastService } from '../../../../../shared/services/toast.service';
import {
  AcademicYearControllerService,
  PeriodControllerService,
  PeriodRequest,
  PeriodResponse,
  AcademicYearResponse,
  ExamSessionControllerService,
  ExamSessionRequest,
  ExamSessionResponse
} from '../../../../../core/api';

@Component({
  selector: 'app-academic-years-period',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, DatePipe, NgClass],
  templateUrl: './academic-years-period.html',
  styleUrl: './academic-years-period.css'
})
export class AcademicYearsPeriod implements OnInit {
  private route = inject(ActivatedRoute);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  // --- API SERVICES ---
  private academicYearApi = inject(AcademicYearControllerService);
  private periodApi = inject(PeriodControllerService);
  private examSessionApi = inject(ExamSessionControllerService);

  // --- GLOBAL STATES ---
  academicYearId = signal<number | null>(null);
  academicYear = signal<AcademicYearResponse | null>(null);
  periods = signal<PeriodResponse[]>([]);

  // Computed: Parent academic year status
  isYearPlanned = computed(() => this.academicYear()?.status === 'PLANNED');
  isYearLocked = computed(() => !!this.academicYear()?.isLocked);
  canToggleLock = computed(() => {
    const status = this.academicYear()?.status;
    return status === 'IN_PROGRESS' || status === 'CLOSING';
  });

  isLoading = signal<boolean>(true);
  isSaving = signal<boolean>(false);
  errorMessage = signal<string>('');

  // --- PERIOD MODAL STATES ---
  showPeriodModal = signal<boolean>(false);
  editingPeriodId = signal<number | null>(null);

  // --- EXAM SESSION MODAL STATES ---
  showSessionModal = signal<boolean>(false);
  selectedPeriodIdForSession = signal<number | null>(null);
  editingSessionId = signal<number | null>(null);

  // --- TOGGLE LOCK (PERIOD) MODAL STATES ---
  showToggleLockModal = signal<boolean>(false);
  selectedPeriodForToggleLock = signal<PeriodResponse | null>(null);
  isTogglingLock = signal<boolean>(false);

  // --- TOGGLE LOCK (SESSION) MODAL STATES (ADDED) ---
  showSessionLockModal = signal<boolean>(false);
  selectedSessionForLock = signal<ExamSessionResponse | null>(null);
  isTogglingSessionLock = signal<boolean>(false);

  // --- DELETE (PERIOD) MODAL STATES ---
  showDeletePeriodModal = signal<boolean>(false);
  selectedPeriodForDelete = signal<PeriodResponse | null>(null);
  isDeletingPeriod = signal<boolean>(false);

  // --- DELETE (SESSION) MODAL STATES ---
  showDeleteSessionModal = signal<boolean>(false);
  selectedSessionForDelete = signal<ExamSessionResponse | null>(null);
  isDeletingSession = signal<boolean>(false);

  // --- FORMS  ---
  sessionForm = this.fb.group({
    label: ['', [Validators.required]],
    sessionType: ['MAIN', [Validators.required]],
    startDate: ['', [Validators.required]],
    endDate: ['', [Validators.required]]
  });

  periodForm = this.fb.group({
    label: ['', [Validators.required]],
    startDate: ['', [Validators.required]],
    endDate: ['', [Validators.required]]
  });

  ngOnInit() {
    const idParam = this.route.snapshot.paramMap.get('id');
    if (idParam) {
      this.academicYearId.set(Number(idParam));
      this.loadAcademicYear();
      this.loadPeriods();
    } else {
      this.errorMessage.set("ID de l'année académique manquant dans l'URL.");
      this.isLoading.set(false);
    }
  }

  @HostListener('document:keydown.escape')
  handleEscape(): void {
    if (this.showPeriodModal() && !this.isSaving()) {
      this.closePeriodModal();
    } else if (this.showSessionModal() && !this.isSaving()) {
      this.closeSessionModal();
    } else if (this.showToggleLockModal() && !this.isTogglingLock()) {
      this.closeToggleLockModal();
    } else if (this.showSessionLockModal() && !this.isTogglingSessionLock()) {
      this.closeToggleSessionLockModal();
    } else if (this.showDeletePeriodModal() && !this.isDeletingPeriod()) {
      this.closeDeletePeriodModal();
    } else if (this.showDeleteSessionModal() && !this.isDeletingSession()) {
      this.closeDeleteSessionModal();
    }
  }

  // DATA LOADING
  loadAcademicYear() {
    const yearId = this.academicYearId();
    if (!yearId) return;

    this.academicYearApi.getAcademicYearById(yearId).subscribe({
      next: (response: any) => {
        this.academicYear.set(response.data);
      },
      error: err => {
        console.error("Erreur lors du chargement de l'année académique.", err);
      }
    });
  }

  loadPeriods() {
    const yearId = this.academicYearId();
    if (!yearId) return;

    this.isLoading.set(true);
    this.errorMessage.set('');

    this.periodApi.getPeriodsByAcademicYearId(yearId).subscribe({
      next: (response: any) => {
        this.periods.set(response.data || []);
        this.isLoading.set(false);
      },
      error: err => {
        this.errorMessage.set('Impossible de charger les périodes.');
        this.isLoading.set(false);
      }
    });
  }

  // PERIOD ACTIONS (MODAL)
  openPeriodModal() {
    this.editingPeriodId.set(null);
    this.periodForm.reset();
    this.showPeriodModal.set(true);
  }

  closePeriodModal() {
    this.showPeriodModal.set(false);
  }

  submitPeriodForm() {
    if (this.periodForm.invalid) {
      this.periodForm.markAllAsTouched();
      return;
    }

    if (this.isYearLocked()) {
      this.toast.error("Opération impossible : l'année de formation parente est verrouillée.");
      return;
    }

    const yearId = this.academicYearId();
    if (!yearId) return;

    const periodId = this.editingPeriodId();
    if (periodId) {
      const existing = this.periods().find(p => p.id === periodId);
      if (existing?.isLocked) {
        this.toast.error('Impossible de modifier une période verrouillée.');
        return;
      }
    }

    this.isSaving.set(true);

    const payload: PeriodRequest = {
      label: this.periodForm.value.label!,
      startDate: this.periodForm.value.startDate!,
      endDate: this.periodForm.value.endDate!,
      academicYearId: yearId
    };

    if (periodId) {
      // UPDATE MODE
      this.periodApi.updatePeriod(periodId, payload).subscribe({
        next: () => {
          this.isSaving.set(false);
          this.closePeriodModal();
          this.loadPeriods();
          this.toast.success('Période modifiée avec succès !');
        },
        error: err => this.handleBackendError(err)
      });
    } else {
      // CREATION MODE
      this.periodApi.createPeriod(payload).subscribe({
        next: () => {
          this.isSaving.set(false);
          this.closePeriodModal();
          this.loadPeriods();
          this.toast.success('Période ajoutée avec succès !');
        },
        error: err => this.handleBackendError(err)
      });
    }
  }

  editPeriod(period: PeriodResponse) {
    if (period.isLocked) {
      this.toast.error('Impossible de modifier une période verrouillée.');
      return;
    }
    if (this.isYearLocked()) {
      this.toast.error("Impossible de modifier une période : l'année de formation parente est verrouillée.");
      return;
    }
    this.editingPeriodId.set(period.id!);
    this.periodForm.patchValue({
      label: period.label,
      startDate: period.startDate,
      endDate: period.endDate
    });
    this.showPeriodModal.set(true);
  }

  // EXAM SESSION HELPER QUERIES
  hasRetakeSession(period: PeriodResponse): boolean {
    return period.sessions?.some(s => s.sessionType === 'RETAKE') ?? false;
  }

  hasMainSession(period: PeriodResponse): boolean {
    return period.sessions?.some(s => s.sessionType === 'MAIN') ?? false;
  }

  canAddSession(period: PeriodResponse): boolean {
    if (this.isYearLocked()) return false;
    const hasMain = this.hasMainSession(period);
    const hasRetake = this.hasRetakeSession(period);
    if (hasMain && hasRetake) return false;
    if (period.isLocked) {
      return hasMain && !hasRetake;
    }
    return true;
  }

  // EXAM SESSION ACTIONS (MODAL)
  openSessionModal(periodId: number) {
    this.selectedPeriodIdForSession.set(periodId);
    this.editingSessionId.set(null); // Creation Mode
    const parentPeriod = this.periods().find(p => p.id === periodId);

    if (parentPeriod?.isLocked) {
      // If period is locked, only RETAKE session can be created
      this.sessionForm.reset({
        sessionType: 'RETAKE'
      });
      this.sessionForm.get('sessionType')?.disable();
    } else {
      const hasMain = this.hasMainSession(parentPeriod ?? {});
      this.sessionForm.reset({
        sessionType: hasMain ? 'RETAKE' : 'MAIN'
      });
      this.sessionForm.get('sessionType')?.enable();
    }
    this.showSessionModal.set(true);
  }

  editSession(session: ExamSessionResponse, periodId: number) {
    const parentPeriod = this.periods().find(p => p.id === periodId);
    if (session.isLocked) {
      this.toast.error("Impossible de modifier une session d'examen verrouillée.");
      return;
    }
    if (parentPeriod?.isLocked) {
      this.toast.error('Impossible de modifier une session dans une période verrouillée.');
      return;
    }
    if (this.isYearLocked()) {
      this.toast.error("Impossible de modifier une session : l'année de formation parente est verrouillée.");
      return;
    }

    this.selectedPeriodIdForSession.set(periodId);
    this.editingSessionId.set(session.id!);

    this.sessionForm.patchValue({
      label: session.label,
      sessionType: session.sessionType,
      startDate: session.startDate,
      endDate: session.endDate
    });
    // Bug B1 fix: sessionType is immutable on edit
    this.sessionForm.get('sessionType')?.disable();

    this.showSessionModal.set(true);
  }

  closeSessionModal() {
    this.showSessionModal.set(false);
    this.selectedPeriodIdForSession.set(null);
    this.editingSessionId.set(null);
    this.sessionForm.get('sessionType')?.enable();
  }

  submitSessionForm() {
    if (this.sessionForm.invalid) {
      this.sessionForm.markAllAsTouched();
      return;
    }

    if (this.isYearLocked()) {
      this.toast.error("Opération impossible : l'année de formation parente est verrouillée.");
      return;
    }

    const periodId = this.selectedPeriodIdForSession();
    if (!periodId) return;

    const parentPeriod = this.periods().find(p => p.id === periodId);
    const sessionId = this.editingSessionId();
    const formValues = this.sessionForm.getRawValue();

    if (sessionId) {
      if (parentPeriod?.isLocked) {
        this.toast.error('Impossible de modifier une session dans une période verrouillée.');
        return;
      }
      const existingSession = parentPeriod?.sessions?.find(s => s.id === sessionId);
      if (existingSession?.isLocked) {
        this.toast.error("Impossible de modifier une session d'examen verrouillée.");
        return;
      }
    } else {
      // Creation: MAIN session cannot be added to a locked period
      if (parentPeriod?.isLocked && formValues.sessionType === 'MAIN') {
        this.toast.error("Impossible d'ajouter une session principale dans une période verrouillée.");
        return;
      }
    }

    this.isSaving.set(true);

    const payload: ExamSessionRequest = {
      label: formValues.label!,
      sessionType: formValues.sessionType as ExamSessionRequest.SessionTypeEnum,
      startDate: formValues.startDate!,
      endDate: formValues.endDate!,
      periodId: periodId
    };

    if (sessionId) {
      this.examSessionApi.updateExamSession(sessionId, payload).subscribe({
        next: () => {
          this.isSaving.set(false);
          this.closeSessionModal();
          this.loadPeriods();
          this.toast.success('Session modifiée avec succès !');
        },
        error: err => this.handleSessionError(err)
      });
    } else {
      this.examSessionApi.createExamSession(payload).subscribe({
        next: () => {
          this.isSaving.set(false);
          this.closeSessionModal();
          this.loadPeriods();
          this.toast.success('Session ajoutée avec succès !');
        },
        error: err => this.handleSessionError(err)
      });
    }
  }

  // ==========================================
  // ERROR HANDLING
  // ==========================================

  private handleBackendError(err: any) {
    this.isSaving.set(false);
    const errorBody = err?.error;

    if (errorBody?.errors) {
      for (const erreur of errorBody.errors) {
        if (erreur.message === 'END_DATE_MUST_BE_AFTER_START_DATE') {
          this.toast.error('La date de fin doit être postérieure à la date de début.');
        }
      }
    } else if (errorBody?.message === 'PERIOD_LABEL_ALREADY_EXISTS_IN_THIS_YEAR') {
      this.toast.error('Le nom de cette période existe déjà pour cette année.');
    } else if (errorBody?.message === 'PERIOD_DATES_MUST_BE_WITHIN_ACADEMIC_YEAR_DATES') {
      this.toast.error(
        "Les dates de la période doivent être comprises dans celles de l'année de formation."
      );
    } else if (errorBody?.message === 'PERIOD_DATES_OVERLAP_EXISTING_PERIOD') {
      this.toast.error('Les dates se chevauchent avec une autre période déjà existante.');
    } else if (errorBody?.message === 'ACADEMIC_YEAR_IS_LOCKED') {
      this.toast.error("Opération impossible : l'année de formation parente est verrouillée.");
    } else if (errorBody?.message === 'CANNOT_UPDATE_LOCKED_PERIOD') {
      this.toast.error('Impossible de modifier une période verrouillée.');
    } else if (
      errorBody?.message === 'CREATION_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED' ||
      errorBody?.message === 'UPDATE_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED'
    ) {
      this.toast.error(
        "Opération impossible : l'année de formation est en cours de clôture ou clôturée."
      );
    } else {
      this.toast.error('Une erreur inattendue est survenue.');
      console.error('API Error:', err);
    }
  }

  private handleSessionError(err: any) {
    this.isSaving.set(false);
    const errorBody = err?.error;

    // Handling validation errors array (e.g.: END_DATE_MUST_BE_AFTER_START_DATE)
    if (errorBody?.errors) {
      for (const erreur of errorBody.errors) {
        if (erreur.message === 'END_DATE_MUST_BE_AFTER_START_DATE') {
          this.toast.error('La date de fin de session doit être postérieure à la date de début.');
        }
      }
      return;
    }

    // Dictionary of Session-specific errors
    const errorMessages: Record<string, string> = {
      ACADEMIC_YEAR_IS_LOCKED:
        "Opération impossible : l'année de formation parente est verrouillée.",
      // Period / Year related errors
      CREATION_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED:
        "Impossible d'ajouter une session : l'année de formation est en cours de clôture ou clôturée.",
      UPDATE_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED:
        "Impossible de modifier une session : l'année de formation est en cours de clôture ou clôturée.",
      CANNOT_CREATE_MAIN_SESSION_IN_LOCKED_PERIOD:
        "Impossible d'ajouter une session dans une période verrouillée.",
      CANNOT_UPDATE_LOCKED_EXAM_SESSION:
        "Impossible de modifier une session d'examen verrouillée.",
      CANNOT_UPDATE_SESSION_IN_LOCKED_PERIOD:
        'Impossible de modifier une session dans une période verrouillée.',
      ACADEMIC_EXAM_SESSION_CANNOT_CHANGE_TYPE:
        "Le type d'une session d'examen ne peut pas être modifié après sa création.",

      // Duplication errors
      MAIN_SESSION_ALREADY_EXISTS_FOR_THIS_PERIOD:
        'Une session Principale existe déjà pour cette période.',
      RETAKE_SESSION_ALREADY_EXISTS_FOR_THIS_PERIOD:
        'Une session de Rattrapage existe déjà pour cette période.',
      EXAM_SESSION_LABEL_ALREADY_EXISTS_IN_THIS_PERIOD:
        'Ce nom de session existe déjà dans cette période.',

      // Retake rules
      CANNOT_CREATE_RETAKE_WITHOUT_MAIN_SESSION:
        "Vous devez d'abord créer une session Principale avant d'ajouter un Rattrapage.",
      RETAKE_START_DATE_MUST_BE_AFTER_MAIN_SESSION_END_DATE:
        'Le Rattrapage doit obligatoirement commencer après la fin de la session Principale.',
      MAIN_SESSION_END_DATE_MUST_BE_BEFORE_RETAKE_START_DATE:
        'La session Principale doit obligatoirement se terminer avant le début de la session de Rattrapage.'
    };

    // Display the translated message if found in the dictionary
    const errorCode = errorBody?.message;
    if (errorCode && errorMessages[errorCode]) {
      this.toast.error(errorMessages[errorCode]);
    }
    // Default error message
    else {
      this.toast.error("Erreur inattendue lors de l'opération sur la session.");
      console.error('Session API Error:', err);
    }
  }

  // ==========================================
  // LOCK / UNLOCK ACTIONS (PERIOD)
  // ==========================================
  openToggleLockModal(period: PeriodResponse) {
    this.selectedPeriodForToggleLock.set(period);
    this.showToggleLockModal.set(true);
  }

  closeToggleLockModal() {
    this.showToggleLockModal.set(false);
    this.selectedPeriodForToggleLock.set(null);
  }

  confirmToggleLock() {
    const period = this.selectedPeriodForToggleLock();
    if (!period || !period.id) return;

    this.isTogglingLock.set(true);

    this.periodApi.togglePeriodLock(period.id).subscribe({
      next: () => {
        const actionMessage = period.isLocked ? 'déverrouillée' : 'verrouillée';
        this.toast.success(`La période ${period.label} a été ${actionMessage} avec succès.`);
        this.isTogglingLock.set(false);
        this.closeToggleLockModal();
        this.loadPeriods();
      },
      error: err => {
        this.isTogglingLock.set(false);
        this.closeToggleLockModal();

        const errorMessage = err?.error?.message;

        if (errorMessage === 'CANNOT_MODIFY_PERIOD_LOCK_IN_PLANNED_OR_ENROLLMENT') {
          this.toast.error(
            "Impossible de modifier le verrouillage d'une période pour une année en planification ou inscriptions."
          );
        } else if (errorMessage === 'CANNOT_LOCK_PERIOD_BEFORE_ITS_END_DATE') {
          this.toast.error('Impossible de verrouiller cette période avant sa date de fin.');
        } else if (errorMessage === 'CANNOT_UNLOCK_PERIOD_OF_COMPLETED_YEAR') {
          this.toast.error(
            "Impossible de modifier le verrouillage d'une période si l'année de formation est définitivement terminée."
          );
        } else {
          this.toast.error('Erreur lors de la modification du verrouillage de la période.');
        }
        console.error('Erreur API ToggleLock Période:', err);
      }
    });
  }

  // ==========================================
  // LOCK / UNLOCK ACTIONS (SESSION)
  // ==========================================
  openToggleSessionLockModal(session: ExamSessionResponse) {
    this.selectedSessionForLock.set(session);
    this.showSessionLockModal.set(true);
  }

  closeToggleSessionLockModal() {
    this.showSessionLockModal.set(false);
    this.selectedSessionForLock.set(null);
  }

  confirmToggleSessionLock() {
    const session = this.selectedSessionForLock();
    if (!session || !session.id) return;

    this.isTogglingSessionLock.set(true);

    this.examSessionApi.toggleSessionLock(session.id).subscribe({
      next: () => {
        const actionMessage = session.isLocked ? 'déverrouillée' : 'verrouillée';
        this.toast.success(`La session a été ${actionMessage} avec succès.`);
        this.isTogglingSessionLock.set(false);
        this.closeToggleSessionLockModal();
        this.loadPeriods();
      },
      error: err => {
        this.isTogglingSessionLock.set(false);
        this.closeToggleSessionLockModal();

        const errorMessage = err?.error?.message;

        if (errorMessage === 'CANNOT_MODIFY_SESSION_LOCK_IN_PLANNED_OR_ENROLLMENT') {
          this.toast.error(
            "Impossible de modifier le verrouillage d'une session pour une année en planification ou inscriptions."
          );
        } else if (
          errorMessage === 'EXAM_SESSION_CANNOT_UNLOCK_WHEN_PERIOD_LOCKED' ||
          errorMessage === 'CANNOT_MODIFY_SESSION_LOCK_IN_LOCKED_PERIOD'
        ) {
          this.toast.error(
            "Impossible de déverrouiller la session d'examen car sa période parente est verrouillée."
          );
        } else if (
          errorMessage === 'CANNOT_UNLOCK_SESSION_OF_COMPLETED_YEAR' ||
          errorMessage === 'CANNOT_MODIFY_LOCK_ON_COMPLETED_YEAR'
        ) {
          this.toast.error("Impossible de modifier une session car l'année est terminée.");
        } else if (errorMessage === 'CANNOT_UNLOCK_MAIN_SESSION_WHILE_RETAKE_IS_LOCKED') {
          this.toast.error(
            "Impossible de déverrouiller la session principale tant que la session de rattrapage est verrouillée."
          );
        } else {
          this.toast.error('Erreur lors de la modification du verrouillage de la session.');
        }
        console.error('Erreur API ToggleSessionLock:', err);
      }
    });
  }

  // ==========================================
  // DELETE ACTIONS (PERIOD)
  // ==========================================
  openDeletePeriodModal(period: PeriodResponse) {
    this.selectedPeriodForDelete.set(period);
    this.showDeletePeriodModal.set(true);
  }

  closeDeletePeriodModal() {
    this.showDeletePeriodModal.set(false);
    this.selectedPeriodForDelete.set(null);
  }

  confirmDeletePeriod() {
    const period = this.selectedPeriodForDelete();
    if (!period || !period.id) return;

    if (this.isYearLocked()) {
      this.toast.error("Impossible de supprimer la période : l'année de formation parente est verrouillée.");
      return;
    }

    if (period.isLocked) {
      this.toast.error("Impossible de supprimer une période verrouillée.");
      return;
    }

    this.isDeletingPeriod.set(true);

    this.periodApi.deletePeriod(period.id).subscribe({
      next: () => {
        this.toast.success('Période supprimée avec succès !');
        this.isDeletingPeriod.set(false);
        this.closeDeletePeriodModal();
        this.loadPeriods();
      },
      error: err => {
        this.isDeletingPeriod.set(false);
        const errorCode = err?.error?.message;

        if (errorCode === 'ACADEMIC_YEAR_IS_LOCKED') {
          this.toast.error("Impossible de supprimer la période : l'année de formation parente est verrouillée.");
        } else if (
          errorCode === 'PERIOD_CANNOT_DELETE_LOCKED' ||
          errorCode === 'ACADEMIC_PERIOD_CANNOT_BE_DELETED_LOCKED'
        ) {
          this.toast.error("Impossible de supprimer la période : elle ou l'année de formation parente est verrouillée.");
        } else if (
          errorCode === 'PERIOD_CANNOT_BE_DELETED_HAS_EXAM_SESSIONS' ||
          errorCode === 'ACADEMIC_PERIOD_CANNOT_BE_DELETED_HAS_SESSIONS'
        ) {
          this.toast.error("Impossible de supprimer la période : elle contient encore des sessions d'examen.");
        } else if (errorCode === 'PERIOD_CANNOT_DELETE_IN_USE') {
          this.toast.error("Impossible de supprimer la période : elle est utilisée par d'autres modules.");
        } else if (errorCode === 'ACADEMIC_PERIOD_CANNOT_BE_DELETED_NOT_PLANNED') {
          this.toast.error("Impossible de supprimer la période : l'année de formation parente doit être au statut Planifiée.");
        } else {
          this.toast.error('Erreur lors de la suppression de la période.');
          console.error('Erreur API DeletePeriod:', err);
        }
      }
    });
  }

  // ==========================================
  // DELETE ACTIONS (SESSION)
  // ==========================================
  openDeleteSessionModal(session: ExamSessionResponse) {
    this.selectedSessionForDelete.set(session);
    this.showDeleteSessionModal.set(true);
  }

  closeDeleteSessionModal() {
    this.showDeleteSessionModal.set(false);
    this.selectedSessionForDelete.set(null);
  }

  confirmDeleteSession() {
    const session = this.selectedSessionForDelete();
    if (!session || !session.id) return;

    if (this.isYearLocked()) {
      this.toast.error("Impossible de supprimer la session : l'année de formation parente est verrouillée.");
      return;
    }

    const parentPeriod = this.periods().find(p => p.sessions?.some(s => s.id === session.id));
    if (parentPeriod?.isLocked) {
      this.toast.error("Impossible de supprimer une session dans une période verrouillée.");
      return;
    }

    if (session.isLocked) {
      this.toast.error("Impossible de supprimer une session d'examen verrouillée.");
      return;
    }

    this.isDeletingSession.set(true);

    this.examSessionApi.deleteExamSession(session.id).subscribe({
      next: () => {
        this.toast.success("Session d'examen supprimée avec succès !");
        this.isDeletingSession.set(false);
        this.closeDeleteSessionModal();
        this.loadPeriods();
      },
      error: err => {
        this.isDeletingSession.set(false);
        const errorCode = err?.error?.message;

        if (errorCode === 'ACADEMIC_YEAR_IS_LOCKED') {
          this.toast.error("Impossible de supprimer la session : l'année de formation parente est verrouillée.");
        } else if (
          errorCode === 'EXAM_SESSION_CANNOT_DELETE_LOCKED' ||
          errorCode === 'ACADEMIC_EXAM_SESSION_CANNOT_BE_DELETED_LOCKED'
        ) {
          this.toast.error("Impossible de supprimer la session : elle ou son parent est verrouillé.");
        } else if (errorCode === 'EXAM_SESSION_CANNOT_DELETE_IN_USE') {
          this.toast.error("Impossible de supprimer la session : elle est utilisée par d'autres modules.");
        } else if (errorCode === 'ACADEMIC_EXAM_SESSION_CANNOT_BE_DELETED_NOT_PLANNED') {
          this.toast.error("Impossible de supprimer la session : l'année de formation parente doit être au statut Planifiée.");
        } else if (errorCode === 'ACADEMIC_EXAM_SESSION_CANNOT_DELETE_MAIN_WITH_RETAKE') {
          this.toast.error("Impossible de supprimer la session principale tant qu'une session de rattrapage existe.");
        } else {
          this.toast.error("Erreur lors de la suppression de la session d'examen.");
          console.error('Erreur API DeleteExamSession:', err);
        }
      }
    });
  }
}
