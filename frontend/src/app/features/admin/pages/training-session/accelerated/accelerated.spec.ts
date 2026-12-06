import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { Accelerated } from './accelerated';
import {
  AcceleratedPromotionControllerService,
  ContinuousPromotionControllerService,
  PromotionControllerService,
  TrainingControllerService
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

describe('Accelerated', () => {
  let fixture: ComponentFixture<Accelerated>;
  let acceleratedServiceMock: {
    getAllAcceleratedPromotions: ReturnType<typeof vi.fn>;
    getAcceleratedPromotionsByStatus: ReturnType<typeof vi.fn>;
  };
  let continuousServiceMock: {
    getAllContinuousPromotions: ReturnType<typeof vi.fn>;
    getContinuousPromotionsByStatus: ReturnType<typeof vi.fn>;
  };
  let promotionServiceMock: { getPromotionStatistics: ReturnType<typeof vi.fn> };
  let trainingServiceMock: { getAllActiveTrainings: ReturnType<typeof vi.fn> };
  let toastMock: { success: ReturnType<typeof vi.fn>; error: ReturnType<typeof vi.fn> };

  beforeEach(async () => {
    acceleratedServiceMock = {
      getAllAcceleratedPromotions: vi.fn().mockReturnValue(
        of({
          success: true,
          data: { content: [], totalElements: 0, totalPages: 0 }
        })
      ),
      getAcceleratedPromotionsByStatus: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    continuousServiceMock = {
      getAllContinuousPromotions: vi.fn().mockReturnValue(of({ success: true, data: { content: [] } })),
      getContinuousPromotionsByStatus: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    promotionServiceMock = {
      getPromotionStatistics: vi.fn().mockReturnValue(
        of({
          success: true,
          data: {
            planned: 1,
            enrollment: 2,
            inProgress: 3,
            closing: 1,
            completed: 0,
            cancelled: 0,
            totalEnrollments: 19
          }
        })
      )
    };

    trainingServiceMock = {
      getAllActiveTrainings: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    toastMock = { success: vi.fn(), error: vi.fn() };

    await TestBed.configureTestingModule({
      imports: [Accelerated],
      providers: [
        { provide: AcceleratedPromotionControllerService, useValue: acceleratedServiceMock },
        { provide: ContinuousPromotionControllerService, useValue: continuousServiceMock },
        { provide: PromotionControllerService, useValue: promotionServiceMock },
        { provide: TrainingControllerService, useValue: trainingServiceMock },
        { provide: ToastService, useValue: toastMock },
        { provide: Router, useValue: { navigate: vi.fn() } }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Accelerated);
    fixture.detectChanges();
  });

  it('should create and render shared accelerated wrapper with 5 KPIs', () => {
    expect(fixture.componentInstance).toBeTruthy();
    expect(acceleratedServiceMock.getAllAcceleratedPromotions).toHaveBeenCalledWith({
      page: 0,
      size: 5
    });
    expect(acceleratedServiceMock.getAcceleratedPromotionsByStatus).toHaveBeenCalledWith(
      'IN_PROGRESS',
      4
    );
    expect(promotionServiceMock.getPromotionStatistics).toHaveBeenCalledWith('ACCELERATED');
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Sessions de Formations Accélérées');
    expect(text).toContain('19');
  });
});
