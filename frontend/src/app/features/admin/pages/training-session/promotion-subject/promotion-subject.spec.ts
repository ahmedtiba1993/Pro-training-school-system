import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of } from 'rxjs';
import { PromotionSubject } from './promotion-subject';
import { ActivatedRoute } from '@angular/router';
import {
  PromotionSubjectControllerService,
  PeriodControllerService,
  SubjectControllerService
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

describe('PromotionSubject', () => {
  let component: PromotionSubject;
  let fixture: ComponentFixture<PromotionSubject>;

  beforeEach(async () => {
    const mockRoute = {
      paramMap: of({ get: () => '1' }),
      snapshot: { paramMap: { get: () => '1' } }
    };

    const mockPromotionSubjectService = {
      getPromotionStats: vi.fn().mockReturnValue(of({ success: true, data: {} })),
      getSubjectsByPromotion: vi.fn().mockReturnValue(of({ success: true, data: [] })),
      getSubjectsByPromotionId: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    const mockPeriodService = {
      getAcademicPeriodsByYear: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    const mockSubjectService = {
      getAllActiveSubjects: vi.fn().mockReturnValue(of({ success: true, data: [] }))
    };

    const mockToastService = {
      success: vi.fn(),
      error: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [PromotionSubject],
      providers: [
        { provide: ActivatedRoute, useValue: mockRoute },
        { provide: PromotionSubjectControllerService, useValue: mockPromotionSubjectService },
        { provide: PeriodControllerService, useValue: mockPeriodService },
        { provide: SubjectControllerService, useValue: mockSubjectService },
        { provide: ToastService, useValue: mockToastService }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(PromotionSubject);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
