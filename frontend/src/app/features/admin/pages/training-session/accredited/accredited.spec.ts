import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of } from 'rxjs';
import { Accredited } from './accredited';
import {
  AccreditedPromotionControllerService,
  PromotionControllerService,
  AcademicYearControllerService,
  LevelControllerService,
  TrainingControllerService
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';
import { Router } from '@angular/router';

describe('Accredited', () => {
  let component: Accredited;
  let fixture: ComponentFixture<Accredited>;

  beforeEach(async () => {
    const mockPromotionService = {
      getAllAccreditedPromotions: vi.fn().mockReturnValue(of({ success: true, data: { content: [], totalElements: 0 } })),
      getOngoingPromotions: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    const mockPromotionControllerService = {
      getPromotionStatistics: vi.fn().mockReturnValue(of({
        success: true,
        data: {
          planned: 2,
          enrollment: 1,
          inProgress: 4,
          closing: 1,
          totalEnrollments: 185
        }
      }))
    };

    const mockAcademicYearService = {
      getOpenAcademicYears: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    const mockLevelService = {
      getActiveLevels: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    const mockTrainingService = {
      getActiveTrainingsByLevel: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    const mockToastService = {
      success: vi.fn(),
      error: vi.fn()
    };

    const mockRouter = {
      navigate: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [Accredited],
      providers: [
        { provide: AccreditedPromotionControllerService, useValue: mockPromotionService },
        { provide: PromotionControllerService, useValue: mockPromotionControllerService },
        { provide: AcademicYearControllerService, useValue: mockAcademicYearService },
        { provide: LevelControllerService, useValue: mockLevelService },
        { provide: TrainingControllerService, useValue: mockTrainingService },
        { provide: ToastService, useValue: mockToastService },
        { provide: Router, useValue: mockRouter }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Accredited);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should load statistics on init with 5 KPI values', () => {
    expect(component.plannedCount()).toBe(2);
    expect(component.enrollmentCount()).toBe(1);
    expect(component.inProgressCount()).toBe(4);
    expect(component.closingCount()).toBe(1);
    expect(component.totalEnrollmentsCount()).toBe(185);
  });
});
