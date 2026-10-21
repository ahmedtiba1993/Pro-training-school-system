import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of } from 'rxjs';
import { Continuous } from './continuous';
import {
  ContinuousPromotionControllerService,
  PromotionControllerService,
  TrainingControllerService
} from '../../../../../core/api';
import { Router } from '@angular/router';

describe('Continuous', () => {
  let component: Continuous;
  let fixture: ComponentFixture<Continuous>;

  beforeEach(async () => {
    const mockContinuousService = {
      getAllContinuousPromotions: vi.fn().mockReturnValue(of({ success: true, data: { content: [], totalElements: 0 } })),
      getContinuousPromotionByStatus: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    const mockPromotionControllerService = {
      getPromotionStatistics: vi.fn().mockReturnValue(of({
        success: true,
        data: {
          planned: 1,
          enrollment: 3,
          inProgress: 2,
          closing: 1,
          totalEnrollments: 95
        }
      }))
    };

    const mockTrainingService = {
      getAllActiveTrainings: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    const mockRouter = {
      navigate: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [Continuous],
      providers: [
        { provide: ContinuousPromotionControllerService, useValue: mockContinuousService },
        { provide: PromotionControllerService, useValue: mockPromotionControllerService },
        { provide: TrainingControllerService, useValue: mockTrainingService },
        { provide: Router, useValue: mockRouter }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Continuous);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should load statistics on init with 5 KPI values', () => {
    expect(component.plannedCount()).toBe(1);
    expect(component.enrollmentCount()).toBe(3);
    expect(component.inProgressCount()).toBe(2);
    expect(component.closingCount()).toBe(1);
    expect(component.totalEnrollmentsCount()).toBe(95);
  });
});
