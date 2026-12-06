import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, ParamMap, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject, of } from 'rxjs';
import { vi } from 'vitest';
import { PromotionSubject } from './promotion-subject';
import {
  PeriodControllerService,
  PromotionSubjectControllerService,
  SubjectControllerService
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

describe('PromotionSubject', () => {
  let fixture: ComponentFixture<PromotionSubject>;
  let component: PromotionSubject;
  let paramMap$: BehaviorSubject<ParamMap>;

  let promotionSubjectServiceMock: {
    getPromotionStats: ReturnType<typeof vi.fn>;
    getSubjectsByPromotionAndPeriod: ReturnType<typeof vi.fn>;
    getSubjectsByPromotionId: ReturnType<typeof vi.fn>;
    createPromotionSubject: ReturnType<typeof vi.fn>;
    deletePromotionSubject: ReturnType<typeof vi.fn>;
  };

  let periodServiceMock: {
    getPeriodsByPromotionId: ReturnType<typeof vi.fn>;
  };

  let subjectServiceMock: {
    getCatalogSubjectsByPromotionId: ReturnType<typeof vi.fn>;
  };

  let toastMock: {
    success: ReturnType<typeof vi.fn>;
    error: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    paramMap$ = new BehaviorSubject<ParamMap>(convertToParamMap({ id: '1' }));

    promotionSubjectServiceMock = {
      getPromotionStats: vi.fn().mockReturnValue(
        of({
          success: true,
          data: {
            promotionId: 1,
            promotionName: 'Promo BTS 2026',
            promotionType: 'ACCREDITED',
            promotionStatus: 'PLANNED',
            subjectCount: 1,
            totalCoefficient: 1.5,
            globalHourlyVolume: 40
          }
        })
      ),
      getSubjectsByPromotionAndPeriod: vi.fn().mockReturnValue(
        of({
          success: true,
          data: [
            {
              id: 55,
              subjectId: 101,
              subjectCode: 'ALG-1',
              subjectName: 'Algorithmique',
              coefficient: 1.5,
              totalHours: 40
            }
          ]
        })
      ),
      getSubjectsByPromotionId: vi.fn().mockReturnValue(of({ success: true, data: [] })),
      createPromotionSubject: vi.fn().mockReturnValue(of({ success: true, data: { id: 56 } })),
      deletePromotionSubject: vi.fn().mockReturnValue(of({ success: true, data: {} }))
    };

    periodServiceMock = {
      getPeriodsByPromotionId: vi.fn().mockReturnValue(
        of({
          success: true,
          data: [
            {
              id: 11,
              name: 'Semestre 1',
              orderIndex: 1,
              startDate: '2026-09-01',
              endDate: '2027-01-31'
            }
          ]
        })
      )
    };

    subjectServiceMock = {
      getCatalogSubjectsByPromotionId: vi.fn().mockReturnValue(
        of({
          success: true,
          data: [
            {
              id: 102,
              code: 'BDD-1',
              name: 'Bases de données',
              defaultCoefficient: 2,
              theoryHours: 20,
              practicalHours: 10
            }
          ]
        })
      )
    };

    toastMock = {
      success: vi.fn(),
      error: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [PromotionSubject],
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { paramMap: paramMap$.asObservable() } },
        { provide: PromotionSubjectControllerService, useValue: promotionSubjectServiceMock },
        { provide: PeriodControllerService, useValue: periodServiceMock },
        { provide: SubjectControllerService, useValue: subjectServiceMock },
        { provide: ToastService, useValue: toastMock }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(PromotionSubject);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('renders P1 from orderIndex without double-offsetting and falls back backRoute safely', () => {
    const html = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(html).toContain('P1');
    expect(html).not.toContain('P2');

    component.stats.set(null);
    expect(component.backRoute()).toBe('/admin/promotions/accredited');
  });

  it('refreshes accredited period subjects after add and after delete', () => {
    const period = { id: 11, name: 'Semestre 1', orderIndex: 1 };

    component.openAssignmentModal(period);
    component.assignmentForm.patchValue({ subjectId: '102' });
    expect(component.assignmentForm.get('coefficient')?.value).toBe('2');
    expect(component.assignmentForm.get('theoryHours')?.value).toBe(20);
    expect(component.assignmentForm.get('practicalHours')?.value).toBe(10);

    component.assignmentForm.patchValue({
      coefficient: '1.5',
      theoryHours: 12,
      practicalHours: 8
    });
    component.onAssignmentSubmit();

    expect(promotionSubjectServiceMock.createPromotionSubject).toHaveBeenCalledWith({
      promotionId: 1,
      subjectId: 102,
      academicPeriodId: 11,
      coefficient: 1.5,
      theoryHours: 12,
      practicalHours: 8
    });
    expect(promotionSubjectServiceMock.getSubjectsByPromotionAndPeriod).toHaveBeenCalledWith(1, 11);

    promotionSubjectServiceMock.getSubjectsByPromotionAndPeriod.mockClear();

    component.openDeleteModal(55, 11);
    component.onDeleteConfirm();

    expect(promotionSubjectServiceMock.deletePromotionSubject).toHaveBeenCalledWith(55);
    expect(promotionSubjectServiceMock.getSubjectsByPromotionAndPeriod).toHaveBeenCalledWith(1, 11);
    expect(toastMock.success).toHaveBeenCalledTimes(2);
  });

  it('validates theoryHours and practicalHours bounds and positive total', () => {
    component.assignmentForm.patchValue({
      subjectId: '102',
      coefficient: '2',
      theoryHours: 0,
      practicalHours: 0
    });
    expect(component.assignmentForm.hasError('totalHoursMustBePositive')).toBe(true);
    expect(component.assignmentForm.invalid).toBe(true);

    component.assignmentForm.patchValue({ theoryHours: -1, practicalHours: 10 });
    expect(component.assignmentForm.get('theoryHours')?.hasError('min')).toBe(true);

    component.assignmentForm.patchValue({ theoryHours: 1001, practicalHours: 10 });
    expect(component.assignmentForm.get('theoryHours')?.hasError('max')).toBe(true);

    component.assignmentForm.patchValue({ theoryHours: 15, practicalHours: 10 });
    expect(component.assignmentForm.hasError('totalHoursMustBePositive')).toBe(false);
    expect(component.assignmentForm.valid).toBe(true);
  });

  it('accepts fractional coefficients in [0.5, 20] and rejects invalid ones', () => {
    const ctrl = component.assignmentForm.get('coefficient');
    ctrl?.setValue('0.5');
    expect(ctrl?.valid).toBe(true);

    ctrl?.setValue('1.75');
    expect(ctrl?.valid).toBe(true);

    ctrl?.setValue('0.4');
    expect(ctrl?.hasError('min')).toBe(true);

    ctrl?.setValue('20.5');
    expect(ctrl?.hasError('max')).toBe(true);

    ctrl?.setValue('1.234');
    expect(ctrl?.hasError('precision')).toBe(true);
  });

  it('drives canAddSubject and canDeleteSubject from promotionStatus', () => {
    expect(component.canAddSubject()).toBe(true);
    expect(component.canDeleteSubject()).toBe(true);

    component.stats.set({
      promotionName: 'Promo BTS 2026',
      promotionType: 'ACCREDITED',
      promotionStatus: 'ENROLLMENT'
    });
    expect(component.canAddSubject()).toBe(true);
    expect(component.canDeleteSubject()).toBe(true);

    component.stats.set({
      promotionName: 'Promo BTS 2026',
      promotionType: 'ACCREDITED',
      promotionStatus: 'IN_PROGRESS'
    });
    expect(component.canAddSubject()).toBe(false);
    expect(component.canDeleteSubject()).toBe(false);
  });

  it('sets French error state on invalid route id and avoids API calls', () => {
    promotionSubjectServiceMock.getPromotionStats.mockClear();

    paramMap$.next(convertToParamMap({ id: 'invalid' }));
    fixture.detectChanges();

    expect(component.promotionId()).toBeNull();
    expect(component.error()).toBe('Identifiant de session invalide.');
    expect(promotionSubjectServiceMock.getPromotionStats).not.toHaveBeenCalled();
  });
});
