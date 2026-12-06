import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { Accredited } from './accredited';
import {
  AcademicYearControllerService,
  AccreditedPromotionControllerService,
  LevelControllerService,
  PromotionControllerService,
  TrainingControllerService
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

describe('Accredited', () => {
  let fixture: ComponentFixture<Accredited>;
  let component: Accredited;

  let accreditedServiceMock: {
    getAllAccreditedPromotions: ReturnType<typeof vi.fn>;
    getOngoingPromotions: ReturnType<typeof vi.fn>;
    getAccreditedPromotionById: ReturnType<typeof vi.fn>;
    createAccreditedPromotion: ReturnType<typeof vi.fn>;
    updateAccreditedPromotion: ReturnType<typeof vi.fn>;
  };

  let promotionControllerMock: {
    getPromotionStatistics: ReturnType<typeof vi.fn>;
  };

  let academicYearServiceMock: {
    getOpenAcademicYears: ReturnType<typeof vi.fn>;
  };

  let levelServiceMock: {
    getActiveLevels: ReturnType<typeof vi.fn>;
  };

  let trainingServiceMock: {
    getActiveTrainingsByLevel: ReturnType<typeof vi.fn>;
  };

  let toastMock: {
    success: ReturnType<typeof vi.fn>;
    error: ReturnType<typeof vi.fn>;
  };

  let routerMock: {
    navigate: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    accreditedServiceMock = {
      getAllAccreditedPromotions: vi.fn().mockReturnValue(
        of({
          success: true,
          data: {
            content: [
              {
                id: 1,
                code: 'BTS-2026',
                name: 'Promo BTS 2026',
                status: 'ENROLLMENT',
                capacity: 30,
                enrollmentCount: 10
              }
            ],
            totalElements: 1,
            totalPages: 1
          }
        })
      ),
      getOngoingPromotions: vi.fn().mockReturnValue(of({ success: true, data: [] })),
      getAccreditedPromotionById: vi.fn().mockReturnValue(
        of({
          success: true,
          data: {
            id: 1,
            name: 'Promo BTS 2026',
            status: 'ENROLLMENT',
            capacity: 30,
            registrationFee: 1000,
            tuitionFee: 12000,
            registrationOpeningDate: '2026-06-01',
            registrationDeadline: '2026-09-15',
            enrollmentCount: 0
          }
        })
      ),
      createAccreditedPromotion: vi.fn().mockReturnValue(of({ success: true, data: { id: 2 } })),
      updateAccreditedPromotion: vi.fn().mockReturnValue(of({ success: true, data: { id: 1 } }))
    };

    promotionControllerMock = {
      getPromotionStatistics: vi.fn().mockReturnValue(
        of({
          success: true,
          data: {
            planned: 2,
            enrollment: 3,
            inProgress: 1,
            closing: 0,
            completed: 4,
            cancelled: 0,
            totalEnrollments: 58
          }
        })
      )
    };

    academicYearServiceMock = {
      getOpenAcademicYears: vi.fn().mockReturnValue(
        of({
          success: true,
          data: [
            { id: 100, label: '2026-2027', status: 'ENROLLMENT' },
            { id: 101, label: '2025-2026', status: 'IN_PROGRESS' }
          ]
        })
      )
    };

    levelServiceMock = {
      getActiveLevels: vi.fn().mockReturnValue(of({ success: true, data: [{ id: 5, name: 'BTS' }] }))
    };

    trainingServiceMock = {
      getActiveTrainingsByLevel: vi.fn().mockReturnValue(
        of({ success: true, data: [{ id: 10, name: 'BTS Informatique' }] })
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
      imports: [Accredited],
      providers: [
        { provide: AccreditedPromotionControllerService, useValue: accreditedServiceMock },
        { provide: PromotionControllerService, useValue: promotionControllerMock },
        { provide: AcademicYearControllerService, useValue: academicYearServiceMock },
        { provide: LevelControllerService, useValue: levelServiceMock },
        { provide: TrainingControllerService, useValue: trainingServiceMock },
        { provide: ToastService, useValue: toastMock },
        { provide: Router, useValue: routerMock }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Accredited);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should initialize with Pageable, ongoing limit=4, and statistics KPIs', () => {
    expect(accreditedServiceMock.getAllAccreditedPromotions).toHaveBeenCalledWith({
      page: 0,
      size: 5
    });
    expect(accreditedServiceMock.getOngoingPromotions).toHaveBeenCalledWith(4);
    expect(promotionControllerMock.getPromotionStatistics).toHaveBeenCalledWith('ACCREDITED');
    expect(component.plannedCount()).toBe(2);
    expect(component.enrollmentCount()).toBe(3);
    expect(component.totalEnrollmentsCount()).toBe(58);
  });

  it('should create accredited promotion without levelId in payload', () => {
    component.openModal();

    expect(component.openAcademicYears().map((y) => y.id)).toEqual([100]);

    component.createForm.patchValue({
      name: '  Promo BTS 2027  ',
      levelId: '5',
      trainingId: '10',
      academicYearId: '100',
      capacity: 40,
      registrationFee: 1200,
      tuitionFee: 14000,
      registrationOpeningDate: '2026-06-01',
      registrationDeadline: '2026-09-15'
    });

    component.onSubmit();

    expect(accreditedServiceMock.createAccreditedPromotion).toHaveBeenCalledTimes(1);
    const payload = accreditedServiceMock.createAccreditedPromotion.mock.calls[0][0];
    expect(payload).toEqual({
      name: 'Promo BTS 2027',
      trainingId: 10,
      academicYearId: 100,
      capacity: 40,
      registrationFee: 1200,
      tuitionFee: 14000,
      registrationOpeningDate: '2026-06-01',
      registrationDeadline: '2026-09-15'
    });
    expect('levelId' in payload).toBe(false);
    expect(toastMock.success).toHaveBeenCalled();
  });

  it('should lock fees on edit when enrollmentCount > 0 and submit AccreditedPromotionUpdateRequest', () => {
    accreditedServiceMock.getAccreditedPromotionById.mockReturnValueOnce(
      of({
        success: true,
        data: {
          id: 9,
          name: 'Promo BTS Locked',
          status: 'ENROLLMENT',
          capacity: 30,
          registrationFee: 1000,
          tuitionFee: 12000,
          registrationOpeningDate: '2026-06-01',
          registrationDeadline: '2026-09-15',
          enrollmentCount: 6
        }
      })
    );

    component.openEditModal(9);

    expect(component.editForm.get('registrationFee')?.disabled).toBe(true);
    expect(component.editForm.get('tuitionFee')?.disabled).toBe(true);

    component.editForm.patchValue({
      name: 'Promo BTS Capacity Up',
      capacity: 35
    });

    component.onEditSubmit();

    expect(accreditedServiceMock.updateAccreditedPromotion).toHaveBeenCalledWith(9, {
      name: 'Promo BTS Capacity Up',
      capacity: 35,
      registrationFee: 1000,
      tuitionFee: 12000,
      registrationOpeningDate: '2026-06-01',
      registrationDeadline: '2026-09-15'
    });
    expect(toastMock.success).toHaveBeenCalled();
  });

  it('should translate SESSION_* backend errors into French toast notifications', () => {
    accreditedServiceMock.updateAccreditedPromotion.mockReturnValueOnce(
      throwError(() => ({
        error: { message: 'SESSION_ACADEMIC_YEAR_IS_LOCKED' }
      }))
    );

    component.openEditModal(1);
    component.onEditSubmit();

    expect(toastMock.error).toHaveBeenCalledWith(
      "L'année académique associée est verrouillée et interdit toute modification."
    );
  });

  it('should disable registration dates on edit when status is IN_PROGRESS and still submit them', () => {
    accreditedServiceMock.getAccreditedPromotionById.mockReturnValueOnce(
      of({
        success: true,
        data: {
          id: 12,
          name: 'Promo In Progress',
          status: 'IN_PROGRESS',
          capacity: 30,
          registrationFee: 1000,
          tuitionFee: 12000,
          registrationOpeningDate: '2026-06-01',
          registrationDeadline: '2026-09-15',
          enrollmentCount: 0
        }
      })
    );

    component.openEditModal(12);

    expect(component.editForm.get('registrationOpeningDate')?.disabled).toBe(true);
    expect(component.editForm.get('registrationDeadline')?.disabled).toBe(true);

    component.editForm.patchValue({
      name: 'Promo In Progress Updated',
      capacity: 40
    });

    component.onEditSubmit();

    expect(accreditedServiceMock.updateAccreditedPromotion).toHaveBeenCalledWith(12, {
      name: 'Promo In Progress Updated',
      capacity: 40,
      registrationFee: 1000,
      tuitionFee: 12000,
      registrationOpeningDate: '2026-06-01',
      registrationDeadline: '2026-09-15'
    });
    expect(toastMock.success).toHaveBeenCalled();
  });
});
