import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { Continuous } from './continuous';
import {
  AcceleratedPromotionControllerService,
  ContinuousPromotionControllerService,
  PromotionControllerService,
  TrainingControllerService
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

describe('Continuous', () => {
  let fixture: ComponentFixture<Continuous>;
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
      getAllAcceleratedPromotions: vi.fn().mockReturnValue(of({ success: true, data: { content: [] } })),
      getAcceleratedPromotionsByStatus: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    continuousServiceMock = {
      getAllContinuousPromotions: vi.fn().mockReturnValue(
        of({
          success: true,
          data: { content: [], totalElements: 0, totalPages: 0 }
        })
      ),
      getContinuousPromotionsByStatus: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    promotionServiceMock = {
      getPromotionStatistics: vi.fn().mockReturnValue(
        of({
          success: true,
          data: {
            planned: 2,
            enrollment: 1,
            inProgress: 5,
            closing: 1,
            completed: 3,
            cancelled: 0,
            totalEnrollments: 27
          }
        })
      )
    };

    trainingServiceMock = {
      getAllActiveTrainings: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    toastMock = { success: vi.fn(), error: vi.fn() };

    await TestBed.configureTestingModule({
      imports: [Continuous],
      providers: [
        { provide: AcceleratedPromotionControllerService, useValue: acceleratedServiceMock },
        { provide: ContinuousPromotionControllerService, useValue: continuousServiceMock },
        { provide: PromotionControllerService, useValue: promotionServiceMock },
        { provide: TrainingControllerService, useValue: trainingServiceMock },
        { provide: ToastService, useValue: toastMock },
        { provide: Router, useValue: { navigate: vi.fn() } }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Continuous);
    fixture.detectChanges();
  });

  it('should create and render shared continuous wrapper with 5 KPIs', () => {
    expect(fixture.componentInstance).toBeTruthy();
    expect(continuousServiceMock.getAllContinuousPromotions).toHaveBeenCalledWith({
      page: 0,
      size: 10
    });
    expect(continuousServiceMock.getContinuousPromotionsByStatus).toHaveBeenCalledWith(
      'IN_PROGRESS',
      4
    );
    expect(promotionServiceMock.getPromotionStatistics).toHaveBeenCalledWith('CONTINUOUS');
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Sessions de Formations Continues');
    expect(text).toContain('27');
  });
});
