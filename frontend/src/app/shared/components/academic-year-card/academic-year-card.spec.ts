import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { AcademicYearCardComponent } from './academic-year-card';
import {
  AcademicYearControllerService,
  ApiResponseActiveAcademicYearResponse,
  ApiResponsePublicAcademicYearResponse,
} from '../../../core/api';

describe('AcademicYearCardComponent', () => {
  let component: AcademicYearCardComponent;
  let fixture: ComponentFixture<AcademicYearCardComponent>;
  let mockService: {
    getDefaultAcademicYear: any;
    getCurrentAcademicYear: any;
  };

  const mockYearResponse: ApiResponsePublicAcademicYearResponse = {
    success: true,
    data: {
      id: 1,
      label: '2025-2026',
      startDate: '2025-09-01',
      endDate: '2026-06-30',
      status: 'IN_PROGRESS',
      isDefault: true,
      isLocked: false
    }
  };

  const mockActiveStatsResponse: ApiResponseActiveAcademicYearResponse = {
    success: true,
    data: {
      id: 1,
      label: '2025-2026',
      startDate: '2025-09-01',
      endDate: '2026-06-30',
      status: 'IN_PROGRESS',
      remainingDaysInYear: 120,
      yearProgress: 60,
      currentPeriodLabel: 'Semestre 2',
      periodProgress: 45,
      remainingDaysInCurrentPeriod: 42
    }
  };

  beforeEach(async () => {
    mockService = {
      getDefaultAcademicYear: () => of(mockYearResponse),
      getCurrentAcademicYear: () => of(mockActiveStatsResponse),
    };

    await TestBed.configureTestingModule({
      imports: [AcademicYearCardComponent],
      providers: [
        { provide: AcademicYearControllerService, useValue: mockService }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(AcademicYearCardComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create the component', () => {
    expect(component).toBeTruthy();
  });

  it('should display the animated loader while loading', () => {
    component.isLoading.set(true);
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Chargement de l\'année scolaire en cours...');
    expect(compiled.querySelector('.animate-spin')).toBeTruthy();
  });

  it('should load and display the default academic year and active stats', () => {
    expect(component.academicYear()).toEqual(mockYearResponse.data);
    expect(component.activeStats()).toEqual(mockActiveStatsResponse.data);
    expect(component.isLoading()).toBe(false);

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('2025-2026');
    expect(compiled.textContent).toContain('Année en cours');
    expect(compiled.textContent).toContain('60%');
    expect(compiled.textContent).toContain('120 jour(s) restant(s)');
    expect(compiled.textContent).toContain('Semestre 2');
    expect(compiled.textContent).toContain('45%');
    expect(compiled.textContent).toContain('42 jour(s) de cours restant(s)');
  });

  it('should not fail main card if getCurrentAcademicYear returns an error', () => {
    mockService.getCurrentAcademicYear = () => throwError(() => new Error('No active year'));
    component.loadDefaultAcademicYear();
    fixture.detectChanges();

    expect(component.academicYear()).toEqual(mockYearResponse.data);
    expect(component.activeStats()).toBeNull();
    expect(component.error()).toBeNull();
  });

  it('should handle ACADEMIC_YEAR_NOT_FOUND error in French', () => {
    const notFoundError = {
      status: 404,
      error: {
        errorCode: 'ERR_NOT_FOUND',
        message: 'ACADEMIC_YEAR_NOT_FOUND',
        success: false
      }
    };
    mockService.getDefaultAcademicYear = () => throwError(() => notFoundError);
    component.loadDefaultAcademicYear();
    fixture.detectChanges();

    expect(component.isLoading()).toBe(false);
    expect(component.isNotFound()).toBe(true);
    expect(component.academicYear()).toBeNull();
    expect(component.activeStats()).toBeNull();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Aucune année scolaire active n\'a été trouvée');
  });

  it('should handle generic API error', () => {
    mockService.getDefaultAcademicYear = () => throwError(() => new Error('Server error'));
    component.loadDefaultAcademicYear();
    fixture.detectChanges();

    expect(component.isLoading()).toBe(false);
    expect(component.isNotFound()).toBe(false);
    expect(component.error()).toBe('Impossible de charger les informations de l\'année scolaire en cours.');
  });

  it('should map status labels correctly', () => {
    expect(component.getStatusLabel('ENROLLMENT')).toBe('Inscriptions en cours');
    expect(component.getStatusLabel('IN_PROGRESS')).toBe('Année en cours');
    expect(component.getStatusLabel('PLANNED')).toBe('Planifiée');
    expect(component.getStatusLabel('CLOSING')).toBe('Clôture en cours');
    expect(component.getStatusLabel('COMPLETED')).toBe('Année terminée');
    expect(component.getStatusLabel('CLOSED')).toBe('Clôturée');
  });
});
