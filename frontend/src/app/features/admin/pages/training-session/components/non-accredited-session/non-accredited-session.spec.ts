import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { NonAccreditedSession } from './non-accredited-session';
import {
  AcceleratedPromotionControllerService,
  ContinuousPromotionControllerService,
  PromotionControllerService,
  TrainingControllerService
} from '../../../../../../core/api';
import { ToastService } from '../../../../../../shared/services/toast.service';

describe('NonAccreditedSession', () => {
  let fixture: ComponentFixture<NonAccreditedSession>;
  let component: NonAccreditedSession;

  let acceleratedServiceMock: {
    getAllAcceleratedPromotions: ReturnType<typeof vi.fn>;
    getAcceleratedPromotionsByStatus: ReturnType<typeof vi.fn>;
    getAcceleratedPromotionById: ReturnType<typeof vi.fn>;
    createAcceleratedPromotion: ReturnType<typeof vi.fn>;
    updateAcceleratedPromotion: ReturnType<typeof vi.fn>;
    changeAcceleratedStatus: ReturnType<typeof vi.fn>;
  };

  let continuousServiceMock: {
    getAllContinuousPromotions: ReturnType<typeof vi.fn>;
    getContinuousPromotionsByStatus: ReturnType<typeof vi.fn>;
    getContinuousPromotionById: ReturnType<typeof vi.fn>;
    createContinuousPromotion: ReturnType<typeof vi.fn>;
    updateContinuousPromotion: ReturnType<typeof vi.fn>;
    changeContinuousStatus: ReturnType<typeof vi.fn>;
  };

  let promotionServiceMock: {
    getPromotionStatistics: ReturnType<typeof vi.fn>;
  };

  let trainingServiceMock: {
    getAllActiveTrainings: ReturnType<typeof vi.fn>;
  };

  let toastMock: {
    success: ReturnType<typeof vi.fn>;
    error: ReturnType<typeof vi.fn>;
  };

  let routerMock: {
    navigate: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    acceleratedServiceMock = {
      getAllAcceleratedPromotions: vi.fn().mockReturnValue(
        of({
          success: true,
          data: {
            content: [
              {
                id: 1,
                code: 'ACC-01',
                name: 'Bootcamp Java',
                status: 'ENROLLMENT',
                trainingId: 10,
                trainingName: 'Java Fullstack',
                startDate: '2026-06-01',
                endDate: '2026-08-30',
                registrationOpeningDate: '2026-04-01',
                registrationDeadline: '2026-05-25',
                registrationFee: 500,
                tuitionFee: 4500,
                capacity: 25,
                enrollmentCount: 5
              }
            ],
            totalElements: 1,
            totalPages: 1
          }
        })
      ),
      getAcceleratedPromotionsByStatus: vi.fn().mockReturnValue(of({ success: true, data: [] })),
      getAcceleratedPromotionById: vi.fn().mockReturnValue(
        of({
          success: true,
          data: { id: 1, name: 'Bootcamp Java', status: 'ENROLLMENT' }
        })
      ),
      createAcceleratedPromotion: vi.fn().mockReturnValue(of({ success: true, data: { id: 2 } })),
      updateAcceleratedPromotion: vi.fn().mockReturnValue(of({ success: true, data: { id: 1 } })),
      changeAcceleratedStatus: vi.fn().mockReturnValue(of({ success: true, data: {} }))
    };

    continuousServiceMock = {
      getAllContinuousPromotions: vi.fn().mockReturnValue(
        of({
          success: true,
          data: { content: [], totalElements: 0, totalPages: 0 }
        })
      ),
      getContinuousPromotionsByStatus: vi.fn().mockReturnValue(of({ success: true, data: [] })),
      getContinuousPromotionById: vi.fn().mockReturnValue(of({ success: true, data: {} })),
      createContinuousPromotion: vi.fn().mockReturnValue(of({ success: true, data: { id: 3 } })),
      updateContinuousPromotion: vi.fn().mockReturnValue(of({ success: true, data: { id: 3 } })),
      changeContinuousStatus: vi.fn().mockReturnValue(of({ success: true, data: {} }))
    };

    promotionServiceMock = {
      getPromotionStatistics: vi.fn().mockReturnValue(
        of({
          success: true,
          data: {
            planned: 2,
            enrollment: 3,
            inProgress: 4,
            closing: 1,
            completed: 5,
            cancelled: 0,
            totalEnrollments: 42
          }
        })
      )
    };

    trainingServiceMock = {
      getAllActiveTrainings: vi.fn().mockReturnValue(
        of({
          success: true,
          data: [{ id: 10, name: 'Java Fullstack' }]
        })
      )
    };

    toastMock = {
      success: vi.fn(),
      error: vi.fn()
    };

    routerMock = {
      navigate: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [NonAccreditedSession],
      providers: [
        { provide: AcceleratedPromotionControllerService, useValue: acceleratedServiceMock },
        { provide: ContinuousPromotionControllerService, useValue: continuousServiceMock },
        { provide: PromotionControllerService, useValue: promotionServiceMock },
        { provide: TrainingControllerService, useValue: trainingServiceMock },
        { provide: ToastService, useValue: toastMock },
        { provide: Router, useValue: routerMock }
      ]
    }).compileComponents();
  });

  function createWithType(sessionType: 'ACCELERATED' | 'CONTINUOUS'): void {
    fixture = TestBed.createComponent(NonAccreditedSession);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('sessionType', sessionType);
    fixture.detectChanges();
  }

  it('initializes ACCELERATED mode with Pageable, limit=4 active query, and 5 KPIs', () => {
    createWithType('ACCELERATED');

    expect(acceleratedServiceMock.getAllAcceleratedPromotions).toHaveBeenCalledWith({
      page: 0,
      size: 5
    });
    expect(acceleratedServiceMock.getAcceleratedPromotionsByStatus).toHaveBeenCalledWith(
      'IN_PROGRESS',
      4
    );
    expect(promotionServiceMock.getPromotionStatistics).toHaveBeenCalledWith('ACCELERATED');
    expect(component.plannedCount()).toBe(2);
    expect(component.enrollmentCount()).toBe(3);
    expect(component.inProgressCount()).toBe(4);
    expect(component.closingCount()).toBe(1);
    expect(component.totalEnrollmentsCount()).toBe(42);
  });

  it('initializes CONTINUOUS mode using ContinuousPromotionControllerService with size=10', () => {
    createWithType('CONTINUOUS');

    expect(continuousServiceMock.getAllContinuousPromotions).toHaveBeenCalledWith({
      page: 0,
      size: 10
    });
    expect(continuousServiceMock.getContinuousPromotionsByStatus).toHaveBeenCalledWith(
      'IN_PROGRESS',
      4
    );
    expect(promotionServiceMock.getPromotionStatistics).toHaveBeenCalledWith('CONTINUOUS');
  });

  it('rejects whitespace-only name and invalid cross-field dates', () => {
    createWithType('ACCELERATED');
    component.openCreateModal();

    component.sessionForm.patchValue({
      name: '   ',
      trainingId: '10',
      registrationOpeningDate: '2026-05-10',
      registrationDeadline: '2026-05-01',
      startDate: '2026-04-01',
      endDate: '2026-03-01',
      registrationFee: 100,
      tuitionFee: 1000,
      capacity: 10
    });

    expect(component.sessionForm.get('name')?.hasError('required')).toBe(true);
    expect(component.sessionForm.hasError('registrationDateRange')).toBe(true);
    expect(component.sessionForm.hasError('sessionDateRange')).toBe(true);

    component.submitForm();
    expect(acceleratedServiceMock.createAcceleratedPromotion).not.toHaveBeenCalled();
    expect(toastMock.error).toHaveBeenCalled();
  });

  it('disables trainingId, fees when enrollmentCount > 0, and startDate when IN_PROGRESS on edit, and sends UpdateRequest without trainingId', () => {
    createWithType('ACCELERATED');

    component.openEditModal({
      id: 7,
      name: 'Bootcamp Java',
      trainingId: 10,
      status: 'IN_PROGRESS',
      startDate: '2026-03-01',
      endDate: '2026-07-01',
      registrationOpeningDate: '2026-01-01',
      registrationDeadline: '2026-02-15',
      registrationFee: 500,
      tuitionFee: 3000,
      capacity: 20,
      enrollmentCount: 4
    });

    expect(component.sessionForm.get('trainingId')?.disabled).toBe(true);
    expect(component.sessionForm.get('registrationFee')?.disabled).toBe(true);
    expect(component.sessionForm.get('tuitionFee')?.disabled).toBe(true);
    expect(component.sessionForm.get('startDate')?.disabled).toBe(true);

    component.sessionForm.patchValue({
      name: '  Bootcamp Java Updated  ',
      capacity: 30
    });

    component.submitForm();

    expect(acceleratedServiceMock.updateAcceleratedPromotion).toHaveBeenCalledTimes(1);
    const [editId, payload] = acceleratedServiceMock.updateAcceleratedPromotion.mock.calls[0];
    expect(editId).toBe(7);
    expect(payload).toEqual({
      name: 'Bootcamp Java Updated',
      registrationOpeningDate: '2026-01-01',
      registrationDeadline: '2026-02-15',
      startDate: '2026-03-01',
      endDate: '2026-07-01',
      registrationFee: 500,
      tuitionFee: 3000,
      capacity: 30
    });
    expect('trainingId' in payload).toBe(false);
    expect(toastMock.success).toHaveBeenCalled();
  });

  it('refreshes activeSessions and shows translated error toast when status change fails', () => {
    createWithType('CONTINUOUS');

    component.selectedSession.set({ id: 5, name: 'Cont Session', status: 'IN_PROGRESS' });
    component.promptStatusChange('CLOSING');
    component.confirmStatusChange();

    expect(continuousServiceMock.changeContinuousStatus).toHaveBeenCalledWith(5, 'CLOSING');
    expect(continuousServiceMock.getContinuousPromotionsByStatus).toHaveBeenCalledTimes(2);
    expect(toastMock.success).toHaveBeenCalled();

    continuousServiceMock.changeContinuousStatus.mockReturnValueOnce(
      throwError(() => ({
        error: { message: 'SESSION_PROMOTION_CANNOT_CANCEL_WITH_ACTIVE_CLASSES' }
      }))
    );

    component.selectedSession.set({ id: 5, name: 'Cont Session', status: 'ENROLLMENT' });
    component.promptStatusChange('CANCELLED');
    component.cancellationReasonControl.setValue('  Effectif insuffisant  ');
    component.confirmStatusChange();

    expect(continuousServiceMock.changeContinuousStatus).toHaveBeenLastCalledWith(
      5,
      'CANCELLED',
      'Effectif insuffisant'
    );
    expect(toastMock.error).toHaveBeenCalledWith(
      'Impossible d’annuler une session rattachée à des classes non archivées.'
    );
  });

  it('hides CANCELLED action in IN_PROGRESS and blocks editing in CLOSING for CONTINUOUS mode only', () => {
    createWithType('CONTINUOUS');
    expect(component.getAvailableNextStatuses('IN_PROGRESS')).toEqual(['CLOSING']);
    expect(component.canEditSession({ id: 1, status: 'CLOSING' })).toBe(false);

    component.openEditModal({ id: 1, status: 'CLOSING' });
    expect(component.isFormModalOpen()).toBe(false);

    createWithType('ACCELERATED');
    expect(component.getAvailableNextStatuses('IN_PROGRESS')).toEqual(['CLOSING', 'CANCELLED']);
    expect(component.canEditSession({ id: 1, status: 'CLOSING' })).toBe(true);
  });

  it('applies CONTINUOUS edit locking rules for ENROLLMENT with enrollments and IN_PROGRESS', () => {
    createWithType('CONTINUOUS');

    component.openEditModal({
      id: 10,
      name: 'Cont Enrollment',
      trainingId: 4,
      status: 'ENROLLMENT',
      startDate: '2026-10-01',
      endDate: '2027-03-31',
      registrationOpeningDate: '2026-08-15',
      registrationDeadline: '2026-09-28',
      registrationFee: 120,
      tuitionFee: 1800,
      capacity: 25,
      minCapacity: 6,
      enrollmentCount: 3
    });

    expect(component.sessionForm.get('registrationOpeningDate')?.disabled).toBe(true);
    expect(component.sessionForm.get('registrationDeadline')?.disabled).toBe(false);
    expect(component.sessionForm.get('startDate')?.disabled).toBe(false);
    expect(component.sessionForm.get('registrationFee')?.disabled).toBe(true);
    expect(component.sessionForm.get('tuitionFee')?.disabled).toBe(true);
    expect(component.sessionForm.get('minCapacity')?.disabled).toBe(false);

    component.openEditModal({
      id: 11,
      name: 'Cont In Progress',
      trainingId: 4,
      status: 'IN_PROGRESS',
      startDate: '2026-10-01',
      endDate: '2027-03-31',
      registrationOpeningDate: '2026-08-15',
      registrationDeadline: '2026-09-28',
      registrationFee: 120,
      tuitionFee: 1800,
      capacity: 25,
      minCapacity: 6,
      enrollmentCount: 3
    });

    expect(component.sessionForm.get('registrationOpeningDate')?.disabled).toBe(true);
    expect(component.sessionForm.get('registrationDeadline')?.disabled).toBe(true);
    expect(component.sessionForm.get('startDate')?.disabled).toBe(true);
    expect(component.sessionForm.get('minCapacity')?.disabled).toBe(true);

    component.sessionForm.patchValue({ capacity: 30 });
    component.submitForm();

    expect(continuousServiceMock.updateContinuousPromotion).toHaveBeenCalledWith(11, {
      name: 'Cont In Progress',
      registrationOpeningDate: '2026-08-15',
      registrationDeadline: '2026-09-28',
      startDate: '2026-10-01',
      endDate: '2027-03-31',
      registrationFee: 120,
      tuitionFee: 1800,
      capacity: 30,
      minCapacity: 6
    });
  });

  it('validates minCapacity <= capacity and includes minCapacity on CONTINUOUS create', () => {
    createWithType('CONTINUOUS');
    component.openCreateModal();

    component.sessionForm.patchValue({
      name: 'Formation Continue Angular',
      trainingId: '10',
      registrationOpeningDate: '2026-08-01',
      registrationDeadline: '2026-08-20',
      startDate: '2026-09-01',
      endDate: '2026-12-15',
      registrationFee: 150,
      tuitionFee: 1500,
      capacity: 10,
      minCapacity: 12
    });

    expect(component.sessionForm.hasError('minCapacityExceedsCapacity')).toBe(true);
    component.submitForm();
    expect(continuousServiceMock.createContinuousPromotion).not.toHaveBeenCalled();

    component.sessionForm.patchValue({ minCapacity: 5 });
    expect(component.sessionForm.valid).toBe(true);

    component.submitForm();
    expect(continuousServiceMock.createContinuousPromotion).toHaveBeenCalledWith({
      name: 'Formation Continue Angular',
      registrationOpeningDate: '2026-08-01',
      registrationDeadline: '2026-08-20',
      startDate: '2026-09-01',
      endDate: '2026-12-15',
      registrationFee: 150,
      tuitionFee: 1500,
      capacity: 10,
      minCapacity: 5,
      trainingId: 10
    });
  });

  it('requires non-blank cancellationReason when cancelling a CONTINUOUS session', () => {
    createWithType('CONTINUOUS');
    component.selectedSession.set({ id: 5, name: 'Cont Session', status: 'PLANNED' });
    component.promptStatusChange('CANCELLED');
    component.cancellationReasonControl.setValue('   ');

    component.confirmStatusChange();

    expect(continuousServiceMock.changeContinuousStatus).not.toHaveBeenCalled();
    expect(toastMock.error).toHaveBeenCalledWith(
      "Veuillez saisir un motif d'annulation valide (max 500 caractères)."
    );
  });

  it('blocks ENROLLMENT -> IN_PROGRESS when enrollmentCount is 0 and allows it when enrollmentCount > 0 in CONTINUOUS mode', () => {
    createWithType('CONTINUOUS');

    const emptySession = {
      id: 12,
      name: 'Cont Empty',
      status: 'ENROLLMENT' as const,
      enrollmentCount: 0
    };
    component.selectedSession.set(emptySession);

    expect(component.isStatusActionDisabled('IN_PROGRESS', emptySession)).toBe(true);
    expect(
      component.isStatusActionDisabled('IN_PROGRESS', {
        id: 12,
        name: 'Cont Null',
        status: 'ENROLLMENT'
      })
    ).toBe(true);
    expect(component.isStatusActionDisabled('CANCELLED', emptySession)).toBe(false);

    component.promptStatusChange('IN_PROGRESS');
    expect(component.isConfirmModalOpen()).toBe(false);
    expect(toastMock.error).toHaveBeenCalledWith(
      'Impossible de démarrer la session : au moins un apprenant inscrit est requis.'
    );

    component.pendingStatusChange.set('IN_PROGRESS');
    component.confirmStatusChange();
    expect(continuousServiceMock.changeContinuousStatus).not.toHaveBeenCalled();

    const populatedSession = {
      id: 12,
      name: 'Cont Ready',
      status: 'ENROLLMENT' as const,
      enrollmentCount: 2
    };
    component.selectedSession.set(populatedSession);
    expect(component.isStatusActionDisabled('IN_PROGRESS', populatedSession)).toBe(false);

    component.promptStatusChange('IN_PROGRESS');
    expect(component.isConfirmModalOpen()).toBe(true);
    component.confirmStatusChange();
    expect(continuousServiceMock.changeContinuousStatus).toHaveBeenCalledWith(12, 'IN_PROGRESS');
  });

  it('blocks ENROLLMENT -> IN_PROGRESS when enrollmentCount is 0 and allows it when enrollmentCount > 0 in ACCELERATED mode', () => {
    createWithType('ACCELERATED');

    const emptySession = {
      id: 15,
      name: 'Accel Empty',
      status: 'ENROLLMENT' as const,
      enrollmentCount: 0
    };
    component.selectedSession.set(emptySession);

    expect(component.isStatusActionDisabled('IN_PROGRESS', emptySession)).toBe(true);
    component.promptStatusChange('IN_PROGRESS');
    expect(component.isConfirmModalOpen()).toBe(false);
    expect(toastMock.error).toHaveBeenCalledWith(
      'Impossible de démarrer la session : au moins un apprenant inscrit est requis.'
    );

    component.pendingStatusChange.set('IN_PROGRESS');
    component.confirmStatusChange();
    expect(acceleratedServiceMock.changeAcceleratedStatus).not.toHaveBeenCalled();

    const populatedSession = {
      id: 15,
      name: 'Accel Ready',
      status: 'ENROLLMENT' as const,
      enrollmentCount: 1
    };
    component.selectedSession.set(populatedSession);
    expect(component.isStatusActionDisabled('IN_PROGRESS', populatedSession)).toBe(false);

    component.promptStatusChange('IN_PROGRESS');
    expect(component.isConfirmModalOpen()).toBe(true);
    component.confirmStatusChange();
    expect(acceleratedServiceMock.changeAcceleratedStatus).toHaveBeenCalledWith(15, 'IN_PROGRESS');
  });

  it('translates SESSION_PROMOTION_REQUIRES_ENROLLMENTS_BEFORE_START error from backend', () => {
    createWithType('CONTINUOUS');

    continuousServiceMock.changeContinuousStatus.mockReturnValueOnce(
      throwError(() => ({
        error: { message: 'SESSION_PROMOTION_REQUIRES_ENROLLMENTS_BEFORE_START' }
      }))
    );

    component.selectedSession.set({
      id: 18,
      name: 'Cont Stale',
      status: 'ENROLLMENT',
      enrollmentCount: 1
    });
    component.promptStatusChange('IN_PROGRESS');
    component.confirmStatusChange();

    expect(toastMock.error).toHaveBeenCalledWith(
      'Impossible de démarrer la session : au moins un apprenant inscrit est requis.'
    );
  });

  it('requires non-blank cancellationReason and passes trimmed reason when cancelling an ACCELERATED session', () => {
    createWithType('ACCELERATED');
    component.selectedSession.set({ id: 22, name: 'Accel Session', status: 'PLANNED' });
    component.promptStatusChange('CANCELLED');

    expect(component.requiresCancellationReason()).toBe(true);

    component.cancellationReasonControl.setValue('   ');
    component.confirmStatusChange();

    expect(acceleratedServiceMock.changeAcceleratedStatus).not.toHaveBeenCalled();
    expect(toastMock.error).toHaveBeenCalledWith(
      "Veuillez saisir un motif d'annulation valide (max 500 caractères)."
    );

    component.cancellationReasonControl.setValue('  Session reportée  ');
    component.confirmStatusChange();

    expect(acceleratedServiceMock.changeAcceleratedStatus).toHaveBeenCalledWith(
      22,
      'CANCELLED',
      'Session reportée'
    );
    expect(component.selectedSession()?.status).toBe('CANCELLED');
    expect(component.selectedSession()?.cancellationReason).toBe('Session reportée');
  });

  it('submits confirmation modal form from the DOM to start an ACCELERATED session', () => {
    createWithType('ACCELERATED');
    component.selectedSession.set({
      id: 30,
      name: 'Accel Start',
      status: 'ENROLLMENT',
      enrollmentCount: 2
    });
    component.promptStatusChange('IN_PROGRESS');
    fixture.detectChanges();

    const submitBtn = fixture.nativeElement.querySelector(
      'button[type="submit"]'
    ) as HTMLButtonElement | null;
    expect(submitBtn).not.toBeNull();
    expect(submitBtn?.disabled).toBe(false);

    submitBtn?.click();

    expect(acceleratedServiceMock.changeAcceleratedStatus).toHaveBeenCalledWith(30, 'IN_PROGRESS');
  });
});
