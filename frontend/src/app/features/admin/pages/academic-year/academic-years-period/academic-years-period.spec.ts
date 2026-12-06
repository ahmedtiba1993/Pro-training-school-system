import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of, throwError } from 'rxjs';
import { provideRouter } from '@angular/router';
import { AcademicYearsPeriod } from './academic-years-period';
import {
  AcademicYearControllerService,
  PeriodControllerService,
  ExamSessionControllerService,
  AcademicYearResponse,
  PeriodResponse,
  ExamSessionResponse
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

describe('AcademicYearsPeriod', () => {
  let component: AcademicYearsPeriod;
  let fixture: ComponentFixture<AcademicYearsPeriod>;
  let mockAcademicYearApi: Partial<AcademicYearControllerService>;
  let mockPeriodApi: Partial<PeriodControllerService>;
  let mockExamSessionApi: Partial<ExamSessionControllerService>;
  let mockToastService: Partial<ToastService>;

  beforeEach(async () => {
    mockAcademicYearApi = {
      getAcademicYearById: vi.fn().mockReturnValue(of({ success: true, data: null }))
    };

    mockPeriodApi = {
      getPeriodsByAcademicYearId: vi.fn().mockReturnValue(of({ success: true, data: [] })),
      createPeriod: vi.fn(),
      updatePeriod: vi.fn(),
      deletePeriod: vi.fn(),
      togglePeriodLock: vi.fn()
    };

    mockExamSessionApi = {
      createExamSession: vi.fn(),
      updateExamSession: vi.fn(),
      deleteExamSession: vi.fn(),
      toggleSessionLock: vi.fn()
    };

    mockToastService = {
      success: vi.fn(),
      error: vi.fn(),
      info: vi.fn(),
      warning: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [AcademicYearsPeriod],
      providers: [
        provideRouter([]),
        { provide: AcademicYearControllerService, useValue: mockAcademicYearApi },
        { provide: PeriodControllerService, useValue: mockPeriodApi },
        { provide: ExamSessionControllerService, useValue: mockExamSessionApi },
        { provide: ToastService, useValue: mockToastService }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(AcademicYearsPeriod);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('devrait calculer isYearLocked correctement selon academicYear', () => {
    expect(component.isYearLocked()).toBe(false);

    component.academicYear.set({
      id: 1,
      label: '2025-2026',
      isLocked: true
    } as AcademicYearResponse);

    expect(component.isYearLocked()).toBe(true);
  });

  it('devrait bloquer la suppression d une période si l année de formation est verrouillée', () => {
    component.academicYear.set({
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: true
    } as AcademicYearResponse);

    const period: PeriodResponse = {
      id: 10,
      label: 'Semestre 1',
      isLocked: false
    };

    component.selectedPeriodForDelete.set(period);
    component.confirmDeletePeriod();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer la période : l'année de formation parente est verrouillée."
    );
    expect(mockPeriodApi.deletePeriod).not.toHaveBeenCalled();
  });

  it('devrait bloquer la suppression d une session si l année de formation est verrouillée', () => {
    component.academicYear.set({
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: true
    } as AcademicYearResponse);

    const session: ExamSessionResponse = {
      id: 20,
      label: 'Session Principale',
      isLocked: false
    };

    component.selectedSessionForDelete.set(session);
    component.confirmDeleteSession();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer la session : l'année de formation parente est verrouillée."
    );
    expect(mockExamSessionApi.deleteExamSession).not.toHaveBeenCalled();
  });

  it('devrait afficher une erreur quand le backend renvoie ACADEMIC_YEAR_IS_LOCKED lors de la suppression de période', () => {
    component.academicYear.set({
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    } as AcademicYearResponse);

    const period: PeriodResponse = {
      id: 10,
      label: 'Semestre 1',
      isLocked: false
    };

    mockPeriodApi.deletePeriod = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'ACADEMIC_YEAR_IS_LOCKED' } }))
    );

    component.selectedPeriodForDelete.set(period);
    component.confirmDeletePeriod();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer la période : l'année de formation parente est verrouillée."
    );
  });

  it('devrait afficher une erreur quand le backend renvoie PERIOD_CANNOT_DELETE_LOCKED lors de la suppression de période', () => {
    component.academicYear.set({
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    } as AcademicYearResponse);

    const period: PeriodResponse = {
      id: 10,
      label: 'Semestre 1',
      isLocked: false
    };

    mockPeriodApi.deletePeriod = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'PERIOD_CANNOT_DELETE_LOCKED' } }))
    );

    component.selectedPeriodForDelete.set(period);
    component.confirmDeletePeriod();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer la période : elle ou l'année de formation parente est verrouillée."
    );
  });

  it('devrait afficher une erreur quand le backend renvoie PERIOD_CANNOT_BE_DELETED_HAS_EXAM_SESSIONS', () => {
    component.academicYear.set({
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    } as AcademicYearResponse);

    const period: PeriodResponse = {
      id: 10,
      label: 'Semestre 1',
      isLocked: false
    };

    mockPeriodApi.deletePeriod = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'PERIOD_CANNOT_BE_DELETED_HAS_EXAM_SESSIONS' } }))
    );

    component.selectedPeriodForDelete.set(period);
    component.confirmDeletePeriod();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer la période : elle contient encore des sessions d'examen."
    );
  });

  it('devrait afficher une erreur quand le backend renvoie PERIOD_CANNOT_DELETE_IN_USE', () => {
    component.academicYear.set({
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    } as AcademicYearResponse);

    const period: PeriodResponse = {
      id: 10,
      label: 'Semestre 1',
      isLocked: false
    };

    mockPeriodApi.deletePeriod = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'PERIOD_CANNOT_DELETE_IN_USE' } }))
    );

    component.selectedPeriodForDelete.set(period);
    component.confirmDeletePeriod();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer la période : elle est utilisée par d'autres modules."
    );
  });

  it('devrait afficher une erreur quand le backend renvoie ACADEMIC_YEAR_IS_LOCKED lors de la suppression de session', () => {
    component.academicYear.set({
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    } as AcademicYearResponse);

    const session: ExamSessionResponse = {
      id: 20,
      label: 'Session Principale',
      isLocked: false
    };

    mockExamSessionApi.deleteExamSession = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'ACADEMIC_YEAR_IS_LOCKED' } }))
    );

    component.selectedSessionForDelete.set(session);
    component.confirmDeleteSession();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer la session : l'année de formation parente est verrouillée."
    );
  });

  it('devrait afficher une erreur quand le backend renvoie EXAM_SESSION_CANNOT_DELETE_LOCKED lors de la suppression de session', () => {
    component.academicYear.set({
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    } as AcademicYearResponse);

    const session: ExamSessionResponse = {
      id: 20,
      label: 'Session Principale',
      isLocked: false
    };

    mockExamSessionApi.deleteExamSession = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'EXAM_SESSION_CANNOT_DELETE_LOCKED' } }))
    );

    component.selectedSessionForDelete.set(session);
    component.confirmDeleteSession();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer la session : elle ou son parent est verrouillé."
    );
  });

  it('devrait afficher une erreur quand le backend renvoie EXAM_SESSION_CANNOT_DELETE_IN_USE lors de la suppression de session', () => {
    component.academicYear.set({
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    } as AcademicYearResponse);

    const session: ExamSessionResponse = {
      id: 20,
      label: 'Session Principale',
      isLocked: false
    };

    mockExamSessionApi.deleteExamSession = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'EXAM_SESSION_CANNOT_DELETE_IN_USE' } }))
    );

    component.selectedSessionForDelete.set(session);
    component.confirmDeleteSession();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer la session : elle est utilisée par d'autres modules."
    );
  });

  it('devrait calculer canToggleLock correctement selon le statut de academicYear', () => {
    component.academicYear.set(null);
    expect(component.canToggleLock()).toBe(false);

    component.academicYear.set({ id: 1, status: 'PLANNED' } as AcademicYearResponse);
    expect(component.canToggleLock()).toBe(false);

    component.academicYear.set({ id: 1, status: 'ENROLLMENT' } as AcademicYearResponse);
    expect(component.canToggleLock()).toBe(false);

    component.academicYear.set({ id: 1, status: 'COMPLETED' } as AcademicYearResponse);
    expect(component.canToggleLock()).toBe(false);

    component.academicYear.set({ id: 1, status: 'IN_PROGRESS' } as AcademicYearResponse);
    expect(component.canToggleLock()).toBe(true);

    component.academicYear.set({ id: 1, status: 'CLOSING' } as AcademicYearResponse);
    expect(component.canToggleLock()).toBe(true);
  });

  it('devrait afficher une erreur quand togglePeriodLock renvoie CANNOT_MODIFY_PERIOD_LOCK_IN_PLANNED_OR_ENROLLMENT', () => {
    const period: PeriodResponse = { id: 10, label: 'Semestre 1', isLocked: false };
    mockPeriodApi.togglePeriodLock = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'CANNOT_MODIFY_PERIOD_LOCK_IN_PLANNED_OR_ENROLLMENT' } }))
    );

    component.selectedPeriodForToggleLock.set(period);
    component.confirmToggleLock();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de modifier le verrouillage d'une période pour une année en planification ou inscriptions."
    );
  });

  it('devrait afficher une erreur quand toggleSessionLock renvoie CANNOT_MODIFY_SESSION_LOCK_IN_PLANNED_OR_ENROLLMENT', () => {
    const session: ExamSessionResponse = { id: 20, label: 'Session Principale', isLocked: false };
    mockExamSessionApi.toggleSessionLock = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'CANNOT_MODIFY_SESSION_LOCK_IN_PLANNED_OR_ENROLLMENT' } }))
    );

    component.selectedSessionForLock.set(session);
    component.confirmToggleSessionLock();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de modifier le verrouillage d'une session pour une année en planification ou inscriptions."
    );
  });

  it('devrait afficher une erreur quand toggleSessionLock renvoie EXAM_SESSION_CANNOT_UNLOCK_WHEN_PERIOD_LOCKED', () => {
    const session: ExamSessionResponse = { id: 20, label: 'Session Principale', isLocked: true };
    mockExamSessionApi.toggleSessionLock = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'EXAM_SESSION_CANNOT_UNLOCK_WHEN_PERIOD_LOCKED' } }))
    );

    component.selectedSessionForLock.set(session);
    component.confirmToggleSessionLock();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de déverrouiller la session d'examen car sa période parente est verrouillée."
    );
  });

  describe('Protection de la structure par le parent (Edit Guards)', () => {
    it('devrait bloquer editPeriod si la période est verrouillée', () => {
      const period: PeriodResponse = { id: 10, label: 'S1', isLocked: true };
      component.editPeriod(period);

      expect(mockToastService.error).toHaveBeenCalledWith('Impossible de modifier une période verrouillée.');
      expect(component.showPeriodModal()).toBe(false);
    });

    it('devrait bloquer editPeriod si l année de formation est verrouillée', () => {
      component.academicYear.set({ id: 1, isLocked: true } as AcademicYearResponse);
      const period: PeriodResponse = { id: 10, label: 'S1', isLocked: false };
      component.editPeriod(period);

      expect(mockToastService.error).toHaveBeenCalledWith(
        "Impossible de modifier une période : l'année de formation parente est verrouillée."
      );
      expect(component.showPeriodModal()).toBe(false);
    });

    it('devrait bloquer editSession si la session est verrouillée', () => {
      const session: ExamSessionResponse = { id: 20, label: 'Exam 1', isLocked: true };
      component.periods.set([{ id: 10, isLocked: false } as PeriodResponse]);

      component.editSession(session, 10);

      expect(mockToastService.error).toHaveBeenCalledWith("Impossible de modifier une session d'examen verrouillée.");
      expect(component.showSessionModal()).toBe(false);
    });

    it('devrait bloquer editSession si la période parente est verrouillée', () => {
      const session: ExamSessionResponse = { id: 20, label: 'Exam 1', isLocked: false };
      component.periods.set([{ id: 10, isLocked: true } as PeriodResponse]);

      component.editSession(session, 10);

      expect(mockToastService.error).toHaveBeenCalledWith('Impossible de modifier une session dans une période verrouillée.');
      expect(component.showSessionModal()).toBe(false);
    });

    it('devrait bloquer editSession si l année de formation est verrouillée', () => {
      component.academicYear.set({ id: 1, isLocked: true } as AcademicYearResponse);
      const session: ExamSessionResponse = { id: 20, label: 'Exam 1', isLocked: false };
      component.periods.set([{ id: 10, isLocked: false } as PeriodResponse]);

      component.editSession(session, 10);

      expect(mockToastService.error).toHaveBeenCalledWith(
        "Impossible de modifier une session : l'année de formation parente est verrouillée."
      );
      expect(component.showSessionModal()).toBe(false);
    });

    it('devrait afficher l erreur appropriée quand l API renvoie CANNOT_UPDATE_LOCKED_PERIOD', () => {
      component.academicYearId.set(1);
      component.academicYear.set({ id: 1, isLocked: false } as AcademicYearResponse);
      component.editingPeriodId.set(10);
      component.periods.set([{ id: 10, isLocked: false } as PeriodResponse]);
      component.periodForm.setValue({
        label: 'Semestre 1',
        startDate: '2026-09-01',
        endDate: '2027-01-31'
      });

      mockPeriodApi.updatePeriod = vi.fn().mockReturnValue(
        throwError(() => ({ error: { message: 'CANNOT_UPDATE_LOCKED_PERIOD' } }))
      );

      component.submitPeriodForm();

      expect(mockToastService.error).toHaveBeenCalledWith('Impossible de modifier une période verrouillée.');
    });

    it('devrait afficher l erreur appropriée quand l API renvoie CANNOT_UPDATE_LOCKED_EXAM_SESSION', () => {
      component.academicYear.set({ id: 1, isLocked: false } as AcademicYearResponse);
      component.selectedPeriodIdForSession.set(10);
      component.editingSessionId.set(20);
      component.periods.set([{ id: 10, isLocked: false } as PeriodResponse]);
      component.sessionForm.setValue({
        label: 'Session Principale',
        sessionType: 'MAIN',
        startDate: '2026-10-01',
        endDate: '2026-10-15'
      });

      mockExamSessionApi.updateExamSession = vi.fn().mockReturnValue(
        throwError(() => ({ error: { message: 'CANNOT_UPDATE_LOCKED_EXAM_SESSION' } }))
      );

      component.submitSessionForm();

      expect(mockToastService.error).toHaveBeenCalledWith("Impossible de modifier une session d'examen verrouillée.");
    });

    it('devrait afficher l erreur appropriée quand l API renvoie CANNOT_UPDATE_SESSION_IN_LOCKED_PERIOD', () => {
      component.academicYear.set({ id: 1, isLocked: false } as AcademicYearResponse);
      component.selectedPeriodIdForSession.set(10);
      component.editingSessionId.set(20);
      component.periods.set([{ id: 10, isLocked: false } as PeriodResponse]);
      component.sessionForm.setValue({
        label: 'Session Principale',
        sessionType: 'MAIN',
        startDate: '2026-10-01',
        endDate: '2026-10-15'
      });

      mockExamSessionApi.updateExamSession = vi.fn().mockReturnValue(
        throwError(() => ({ error: { message: 'CANNOT_UPDATE_SESSION_IN_LOCKED_PERIOD' } }))
      );

      component.submitSessionForm();

      expect(mockToastService.error).toHaveBeenCalledWith('Impossible de modifier une session dans une période verrouillée.');
    });

    it('devrait soumettre la mise à jour d une période même avec des dates raccourcies', () => {
      component.academicYearId.set(1);
      component.academicYear.set({ id: 1, isLocked: false } as AcademicYearResponse);
      component.editingPeriodId.set(10);
      component.periods.set([{ id: 10, isLocked: false } as PeriodResponse]);
      component.periodForm.setValue({
        label: 'Semestre 1',
        startDate: '2026-11-01',
        endDate: '2027-01-31'
      });

      mockPeriodApi.updatePeriod = vi.fn().mockReturnValue(of({ success: true, data: { id: 10 } }));

      component.submitPeriodForm();

      expect(mockPeriodApi.updatePeriod).toHaveBeenCalledWith(10, {
        label: 'Semestre 1',
        startDate: '2026-11-01',
        endDate: '2027-01-31',
        academicYearId: 1
      });
      expect(mockToastService.success).toHaveBeenCalledWith('Période modifiée avec succès !');
    });

    it('devrait afficher l erreur appropriée quand l API renvoie CREATION_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED pour une session', () => {
      component.academicYear.set({ id: 1, isLocked: false } as AcademicYearResponse);
      component.selectedPeriodIdForSession.set(10);
      component.periods.set([{ id: 10, isLocked: false } as PeriodResponse]);
      component.sessionForm.setValue({
        label: 'Session Principale',
        sessionType: 'MAIN',
        startDate: '2026-10-01',
        endDate: '2026-10-15'
      });

      mockExamSessionApi.createExamSession = vi.fn().mockReturnValue(
        throwError(() => ({ error: { message: 'CREATION_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED' } }))
      );

      component.submitSessionForm();

      expect(mockToastService.error).toHaveBeenCalledWith(
        "Impossible d'ajouter une session : l'année de formation est en cours de clôture ou clôturée."
      );
    });

    it('devrait permettre de créer une session d examen avec des dates libres hors période et hors année', () => {
      component.academicYear.set({
        id: 1,
        startDate: '2026-09-01',
        endDate: '2027-06-30',
        isLocked: false
      } as AcademicYearResponse);
      component.selectedPeriodIdForSession.set(10);
      component.periods.set([
        {
          id: 10,
          startDate: '2026-09-01',
          endDate: '2027-01-31',
          isLocked: false
        } as PeriodResponse
      ]);
      component.sessionForm.setValue({
        label: 'Session Principale Libre',
        sessionType: 'MAIN',
        startDate: '2027-07-05',
        endDate: '2027-07-20'
      });

      mockExamSessionApi.createExamSession = vi.fn().mockReturnValue(of({ success: true, data: 99 }));

      component.submitSessionForm();

      expect(mockExamSessionApi.createExamSession).toHaveBeenCalledWith({
        label: 'Session Principale Libre',
        sessionType: 'MAIN',
        startDate: '2027-07-05',
        endDate: '2027-07-20',
        periodId: 10
      });
      expect(mockToastService.success).toHaveBeenCalledWith('Session ajoutée avec succès !');
    });

    it('devrait permettre de modifier une session d examen avec des dates libres hors période et hors année', () => {
      component.academicYear.set({
        id: 1,
        startDate: '2026-09-01',
        endDate: '2027-06-30',
        isLocked: false
      } as AcademicYearResponse);
      component.selectedPeriodIdForSession.set(10);
      component.editingSessionId.set(20);
      component.periods.set([
        {
          id: 10,
          startDate: '2026-09-01',
          endDate: '2027-01-31',
          isLocked: false,
          sessions: [{ id: 20, isLocked: false } as ExamSessionResponse]
        } as PeriodResponse
      ]);
      component.sessionForm.setValue({
        label: 'Session Principale Modifiée',
        sessionType: 'MAIN',
        startDate: '2026-08-10',
        endDate: '2027-07-15'
      });

      mockExamSessionApi.updateExamSession = vi.fn().mockReturnValue(of({ success: true, data: { id: 20 } }));

      component.submitSessionForm();

      expect(mockExamSessionApi.updateExamSession).toHaveBeenCalledWith(20, {
        label: 'Session Principale Modifiée',
        sessionType: 'MAIN',
        startDate: '2026-08-10',
        endDate: '2027-07-15',
        periodId: 10
      });
      expect(mockToastService.success).toHaveBeenCalledWith('Session modifiée avec succès !');
    });

    it('devrait désactiver le contrôle sessionType lors de editSession (Bug B1)', () => {
      const session: ExamSessionResponse = {
        id: 20,
        label: 'Session 1',
        sessionType: 'MAIN',
        startDate: '2026-06-01',
        endDate: '2026-06-10',
        isLocked: false
      };
      component.periods.set([{ id: 10, isLocked: false } as PeriodResponse]);

      component.editSession(session, 10);

      expect(component.sessionForm.get('sessionType')?.disabled).toBe(true);
      expect(component.sessionForm.getRawValue().sessionType).toBe('MAIN');
    });

    it('devrait réactiver le contrôle sessionType lors de closeSessionModal', () => {
      component.sessionForm.get('sessionType')?.disable();

      component.closeSessionModal();

      expect(component.sessionForm.get('sessionType')?.enabled).toBe(true);
    });

    it('openSessionModal sur période verrouillée devrait pré-sélectionner RETAKE et désactiver sessionType', () => {
      component.periods.set([{
        id: 10,
        isLocked: true,
        sessions: [{ id: 1, sessionType: 'MAIN' } as ExamSessionResponse]
      } as PeriodResponse]);

      component.openSessionModal(10);

      expect(component.sessionForm.getRawValue().sessionType).toBe('RETAKE');
      expect(component.sessionForm.get('sessionType')?.disabled).toBe(true);
    });

    it('canAddSession devrait autoriser RETAKE sur période verrouillée avec session MAIN existante', () => {
      component.academicYear.set({ id: 1, isLocked: false } as AcademicYearResponse);
      const period: PeriodResponse = {
        id: 10,
        isLocked: true,
        sessions: [{ id: 1, sessionType: 'MAIN' } as ExamSessionResponse]
      };

      expect(component.canAddSession(period)).toBe(true);
    });

    it('canAddSession devrait refuser l ajout si période a déjà MAIN et RETAKE', () => {
      component.academicYear.set({ id: 1, isLocked: false } as AcademicYearResponse);
      const period: PeriodResponse = {
        id: 10,
        isLocked: false,
        sessions: [
          { id: 1, sessionType: 'MAIN' } as ExamSessionResponse,
          { id: 2, sessionType: 'RETAKE' } as ExamSessionResponse
        ]
      };

      expect(component.canAddSession(period)).toBe(false);
    });

    it('devrait afficher l erreur appropriée quand l API renvoie ACADEMIC_EXAM_SESSION_CANNOT_CHANGE_TYPE', () => {
      component.academicYear.set({ id: 1, isLocked: false } as AcademicYearResponse);
      component.selectedPeriodIdForSession.set(10);
      component.editingSessionId.set(20);
      component.periods.set([{
        id: 10,
        isLocked: false,
        sessions: [{ id: 20, isLocked: false } as ExamSessionResponse]
      } as PeriodResponse]);
      component.sessionForm.setValue({
        label: 'Session Modifiée',
        sessionType: 'RETAKE',
        startDate: '2026-06-01',
        endDate: '2026-06-10'
      });

      mockExamSessionApi.updateExamSession = vi.fn().mockReturnValue(
        throwError(() => ({ error: { message: 'ACADEMIC_EXAM_SESSION_CANNOT_CHANGE_TYPE' } }))
      );

      component.submitSessionForm();

      expect(mockToastService.error).toHaveBeenCalledWith(
        "Le type d'une session d'examen ne peut pas être modifié après sa création."
      );
    });

    it('devrait afficher l erreur appropriée quand l API renvoie MAIN_SESSION_END_DATE_MUST_BE_BEFORE_RETAKE_START_DATE', () => {
      component.academicYear.set({ id: 1, isLocked: false } as AcademicYearResponse);
      component.selectedPeriodIdForSession.set(10);
      component.editingSessionId.set(20);
      component.periods.set([{
        id: 10,
        isLocked: false,
        sessions: [{ id: 20, isLocked: false } as ExamSessionResponse]
      } as PeriodResponse]);
      component.sessionForm.setValue({
        label: 'Session Principale Modifiée',
        sessionType: 'MAIN',
        startDate: '2026-06-01',
        endDate: '2026-06-25'
      });

      mockExamSessionApi.updateExamSession = vi.fn().mockReturnValue(
        throwError(() => ({
          error: { message: 'MAIN_SESSION_END_DATE_MUST_BE_BEFORE_RETAKE_START_DATE' }
        }))
      );

      component.submitSessionForm();

      expect(mockToastService.error).toHaveBeenCalledWith(
        'La session Principale doit obligatoirement se terminer avant le début de la session de Rattrapage.'
      );
    });

    it('devrait afficher l erreur appropriée quand l API renvoie RETAKE_START_DATE_MUST_BE_AFTER_MAIN_SESSION_END_DATE', () => {
      component.academicYear.set({ id: 1, isLocked: false } as AcademicYearResponse);
      component.selectedPeriodIdForSession.set(10);
      component.periods.set([{ id: 10, isLocked: false } as PeriodResponse]);
      component.sessionForm.setValue({
        label: 'Session Rattrapage',
        sessionType: 'RETAKE',
        startDate: '2026-06-10',
        endDate: '2026-06-20'
      });

      mockExamSessionApi.createExamSession = vi.fn().mockReturnValue(
        throwError(() => ({
          error: { message: 'RETAKE_START_DATE_MUST_BE_AFTER_MAIN_SESSION_END_DATE' }
        }))
      );

      component.submitSessionForm();

      expect(mockToastService.error).toHaveBeenCalledWith(
        'Le Rattrapage doit obligatoirement commencer après la fin de la session Principale.'
      );
    });
  });

  describe('Accessibilité et gestion clavier (Escape, ARIA, Icônes cadenas)', () => {
    it('devrait fermer les modales lors de l appui sur Escape si aucune opération n est en cours', () => {
      // 1. Period Modal
      component.showPeriodModal.set(true);
      component.handleEscape();
      expect(component.showPeriodModal()).toBe(false);

      // 2. Session Modal
      component.showSessionModal.set(true);
      component.handleEscape();
      expect(component.showSessionModal()).toBe(false);

      // 3. Toggle Lock Period Modal
      component.showToggleLockModal.set(true);
      component.handleEscape();
      expect(component.showToggleLockModal()).toBe(false);

      // 4. Toggle Lock Session Modal
      component.showSessionLockModal.set(true);
      component.handleEscape();
      expect(component.showSessionLockModal()).toBe(false);

      // 5. Delete Period Modal
      component.showDeletePeriodModal.set(true);
      component.handleEscape();
      expect(component.showDeletePeriodModal()).toBe(false);

      // 6. Delete Session Modal
      component.showDeleteSessionModal.set(true);
      component.handleEscape();
      expect(component.showDeleteSessionModal()).toBe(false);
    });

    it('ne devrait pas fermer les modales lors de l appui sur Escape si une opération est en cours', () => {
      // Period modal saving in progress
      component.showPeriodModal.set(true);
      component.isSaving.set(true);
      component.handleEscape();
      expect(component.showPeriodModal()).toBe(true);

      // Toggle lock period in progress
      component.isSaving.set(false);
      component.closePeriodModal();
      component.showToggleLockModal.set(true);
      component.isTogglingLock.set(true);
      component.handleEscape();
      expect(component.showToggleLockModal()).toBe(true);

      // Delete period in progress
      component.isTogglingLock.set(false);
      component.closeToggleLockModal();
      component.showDeletePeriodModal.set(true);
      component.isDeletingPeriod.set(true);
      component.handleEscape();
      expect(component.showDeletePeriodModal()).toBe(true);
    });

    it('devrait rendre les attributs ARIA role="dialog" et aria-modal="true" sur les modales ouvertes', () => {
      component.showPeriodModal.set(true);
      fixture.detectChanges();

      const dialog = fixture.nativeElement.querySelector('[role="dialog"]');
      expect(dialog).toBeTruthy();
      expect(dialog.getAttribute('aria-modal')).toBe('true');
      expect(dialog.getAttribute('aria-labelledby')).toBe('period-modal-title');
    });

    it('devrait afficher l icône cadenas ouvert et le libellé Déverrouiller quand la période est verrouillée', () => {
      component.isLoading.set(false);
      component.errorMessage.set('');
      component.academicYear.set({ id: 1, status: 'IN_PROGRESS', isLocked: false } as AcademicYearResponse);
      component.periods.set([{ id: 10, label: 'Semestre 1', isLocked: true, sessions: [] }]);
      fixture.detectChanges();

      const lockBtn = fixture.nativeElement.querySelector('button[title="Déverrouiller la période"]');
      expect(lockBtn).toBeTruthy();
      const svgPath = lockBtn.querySelector('svg path').getAttribute('d');
      expect(svgPath).toContain('M8 11V7');
    });

    it('devrait afficher l icône cadenas fermé et le libellé Verrouiller quand la période est ouverte', () => {
      component.isLoading.set(false);
      component.errorMessage.set('');
      component.academicYear.set({ id: 1, status: 'IN_PROGRESS', isLocked: false } as AcademicYearResponse);
      component.periods.set([{ id: 10, label: 'Semestre 1', isLocked: false, sessions: [] }]);
      fixture.detectChanges();

      const lockBtn = fixture.nativeElement.querySelector('button[title="Verrouiller la période"]');
      expect(lockBtn).toBeTruthy();
      const svgPath = lockBtn.querySelector('svg path').getAttribute('d');
      expect(svgPath).toContain('M12 15v2');
    });
  });
});
