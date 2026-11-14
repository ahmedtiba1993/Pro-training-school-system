import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of, throwError } from 'rxjs';
import { AcademicCalendarComponent } from './academic-calendar';
import {
  AcademicYearControllerService,
  ApiResponseAcademicCalendarResponse,
  ApiResponseActiveAcademicYearResponse,
  AcademicCalendarResponse,
} from '../../../core/api';

describe('AcademicCalendarComponent', () => {
  let component: AcademicCalendarComponent;
  let fixture: ComponentFixture<AcademicCalendarComponent>;
  let mockAcademicYearService: Partial<AcademicYearControllerService>;

  const mockCalendarData: AcademicCalendarResponse = {
    id: 1,
    label: 'Année Universitaire 2025-2026',
    startDate: '2025-09-01',
    endDate: '2026-06-30',
    status: 'IN_PROGRESS',
    isLocked: false,
    periods: [
      {
        id: 10,
        label: 'Semestre 1',
        startDate: '2025-09-01',
        endDate: '2026-01-31',
        orderIndex: 1,
        isLocked: true,
        sessions: [
          {
            id: 101,
            label: 'Examens Fin S1',
            sessionType: 'MAIN',
            startDate: '2026-01-15',
            endDate: '2026-01-25',
            isLocked: true,
          },
        ],
      },
      {
        id: 11,
        label: 'Semestre 2',
        startDate: '2026-02-01',
        endDate: '2026-12-31',
        orderIndex: 2,
        isLocked: false,
        sessions: [
          {
            id: 102,
            label: 'Examens Fin S2',
            sessionType: 'MAIN',
            startDate: '2026-12-10',
            endDate: '2026-12-20',
            isLocked: false,
          },
        ],
      },
    ],
    holidays: [
      {
        id: 201,
        label: 'Vacances d\'hiver',
        labelAr: 'عطلة الشتاء',
        type: 'SCHOOL_BREAK',
        startDate: '2025-12-20',
        endDate: '2026-01-04',
        numberOfDays: 16,
      },
      {
        id: 202,
        label: 'Fête Nationale',
        labelAr: 'العيد الوطني',
        type: 'PUBLIC_HOLIDAY',
        startDate: '2026-12-18',
        endDate: '2026-12-18',
        numberOfDays: 1,
      },
    ],
  };

  const mockApiResponse: ApiResponseAcademicCalendarResponse = {
    success: true,
    message: 'ACADEMIC_YEAR_CALENDAR_RETRIEVED',
    data: mockCalendarData,
  };

  const mockActiveStatsResponse: ApiResponseActiveAcademicYearResponse = {
    success: true,
    message: 'CURRENT_ACADEMIC_YEAR_RETRIEVED',
    data: {
      id: 1,
      label: 'Année Universitaire 2025-2026',
      startDate: '2025-09-01',
      endDate: '2026-06-30',
      status: 'IN_PROGRESS',
      remainingDaysInYear: 45,
      yearProgress: 80,
      currentPeriodLabel: 'Semestre 2',
      periodProgress: 75,
      remainingDaysInCurrentPeriod: 30,
    },
  };

  beforeEach(async () => {
    mockAcademicYearService = {
      getDefaultAcademicCalendar: vi.fn().mockReturnValue(of(mockApiResponse)),
      getCurrentAcademicYear: vi.fn().mockReturnValue(of(mockActiveStatsResponse)),
    };

    await TestBed.configureTestingModule({
      imports: [AcademicCalendarComponent],
      providers: [
        {
          provide: AcademicYearControllerService,
          useValue: mockAcademicYearService,
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(AcademicCalendarComponent);
    component = fixture.componentInstance;
  });

  it('devrait initialiser le composant et charger le calendrier et les stats actives', () => {
    fixture.detectChanges();

    expect(component.calendar()).toEqual(mockCalendarData);
    expect(component.activeYearStats()).toEqual(mockActiveStatsResponse.data);
    expect(component.isLoading()).toBe(false);
    expect(component.error()).toBeNull();
    expect(component.periodsCount()).toBe(2);
    expect(component.holidaysCount()).toBe(2);
    expect(component.sessionsCount()).toBe(2);
    expect(component.totalHolidayDays()).toBe(17);
  });

  it('devrait afficher le libellé en arabe (labelAr) des congés et filtrer par type', () => {
    fixture.detectChanges();
    component.setTab('HOLIDAYS');
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('عطلة الشتاء');
    expect(compiled.textContent).toContain('العيد الوطني');

    component.setHolidayTypeFilter('PUBLIC_HOLIDAY');
    fixture.detectChanges();

    expect(component.filteredHolidays().length).toBe(1);
    expect(component.filteredHolidays()[0].label).toBe('Fête Nationale');
    expect(compiled.textContent).not.toContain('Vacances d\'hiver');
  });

  it('devrait afficher les badges de verrouillage des périodes et sessions', () => {
    fixture.detectChanges();
    component.setTab('PERIODS');
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Verrouillée');
    expect(compiled.textContent).toContain('Ouverte');
  });

  it('devrait calculer la prochaine session et le prochain congé à venir', () => {
    fixture.detectChanges();

    expect(component.nextUpcomingSession()?.session.label).toBe('Examens Fin S2');
    expect(component.nextUpcomingHoliday()?.holiday.label).toBe('Fête Nationale');
  });

  it('devrait mettre à jour l\'onglet actif avec setTab', () => {
    fixture.detectChanges();

    expect(component.activeTab()).toBe('ALL');
    component.setTab('PERIODS');
    expect(component.activeTab()).toBe('PERIODS');
    component.setTab('HOLIDAYS');
    expect(component.activeTab()).toBe('HOLIDAYS');
  });

  it('devrait gérer les erreurs de chargement API', () => {
    mockAcademicYearService.getDefaultAcademicCalendar = vi
      .fn()
      .mockReturnValue(throwError(() => new Error('API Error')));

    component.loadCalendar();

    expect(component.calendar()).toBeNull();
    expect(component.activeYearStats()).toBeNull();
    expect(component.isLoading()).toBe(false);
    expect(component.error()).toBe('Impossible de charger le calendrier de l\'année scolaire.');
  });
});
