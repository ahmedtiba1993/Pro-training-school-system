import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of } from 'rxjs';
import { Accelerated } from './accelerated';
import {
  AcceleratedPromotionControllerService,
  PromotionControllerService,
  TrainingControllerService
} from '../../../../../core/api';
import { Router } from '@angular/router';

describe('Accelerated', () => {
  let component: Accelerated;
  let fixture: ComponentFixture<Accelerated>;

  beforeEach(async () => {
    const mockAcceleratedService = {
      getAllAcceleratedPromotions: vi.fn().mockReturnValue(of({ success: true, data: { content: [], totalElements: 0 } })),
      getPromotionsByStatus1: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    const mockPromotionControllerService = {
      getPromotionStatistics: vi.fn().mockReturnValue(of({
        success: true,
        data: {
          planned: 3,
          enrollment: 2,
          inProgress: 5,
          closing: 1,
          totalEnrollments: 120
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
      imports: [Accelerated],
      providers: [
        { provide: AcceleratedPromotionControllerService, useValue: mockAcceleratedService },
        { provide: PromotionControllerService, useValue: mockPromotionControllerService },
        { provide: TrainingControllerService, useValue: mockTrainingService },
        { provide: Router, useValue: mockRouter }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Accelerated);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should load statistics on init with 5 KPI values', () => {
    expect(component.plannedCount()).toBe(3);
    expect(component.enrollmentCount()).toBe(2);
    expect(component.inProgressCount()).toBe(5);
    expect(component.closingCount()).toBe(1);
    expect(component.totalEnrollmentsCount()).toBe(120);
  });
});
