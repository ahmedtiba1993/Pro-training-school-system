import { Component, inject, OnInit, signal, computed } from '@angular/core';
import { DatePipe, NgClass } from '@angular/common';
import {
  AcademicYearControllerService,
  AcademicCalendarResponse,
  ActiveAcademicYearResponse,
  CalendarPeriodResponse,
  CalendarHolidayResponse,
  CalendarSessionResponse,
} from '../../../core/api';

export interface UpcomingHolidayHighlight {
  holiday: CalendarHolidayResponse;
  isOngoing: boolean;
  daysUntilStart: number;
}

export interface UpcomingSessionHighlight {
  session: CalendarSessionResponse;
  periodLabel: string;
  isOngoing: boolean;
  daysUntilStart: number;
}

export type HolidayFilterType = 'ALL' | 'PUBLIC_HOLIDAY' | 'SCHOOL_BREAK' | 'EXCEPTIONAL';
export type TemporalStatus = 'ONGOING' | 'UPCOMING' | 'PAST';

@Component({
  selector: 'app-academic-calendar',
  standalone: true,
  imports: [DatePipe, NgClass],
  templateUrl: './academic-calendar.html',
  host: {
    class: 'flex-1 flex flex-col min-h-0 overflow-hidden',
  },
})
export class AcademicCalendarComponent implements OnInit {
  private readonly academicYearService = inject(AcademicYearControllerService);

  readonly calendar = signal<AcademicCalendarResponse | null>(null);
  readonly activeYearStats = signal<ActiveAcademicYearResponse | null>(null);
  readonly isLoading = signal<boolean>(true);
  readonly error = signal<string | null>(null);
  readonly activeTab = signal<'ALL' | 'PERIODS' | 'HOLIDAYS'>('ALL');
  readonly selectedHolidayType = signal<HolidayFilterType>('ALL');

  readonly periodsCount = computed(() => this.calendar()?.periods?.length ?? 0);
  readonly holidaysCount = computed(() => this.calendar()?.holidays?.length ?? 0);
  readonly sessionsCount = computed(() => {
    const periods = this.calendar()?.periods ?? [];
    return periods.reduce((sum, p) => sum + (p.sessions?.length ?? 0), 0);
  });

  readonly sortedPeriods = computed(() => {
    const periods = this.calendar()?.periods ?? [];
    return [...periods].sort((a, b) => (a.orderIndex ?? 0) - (b.orderIndex ?? 0));
  });

  readonly sortedHolidays = computed(() => {
    const holidays = this.calendar()?.holidays ?? [];
    return [...holidays].sort((a, b) => {
      const dateA = this.parseLocalDate(a.startDate)?.getTime() ?? 0;
      const dateB = this.parseLocalDate(b.startDate)?.getTime() ?? 0;
      return dateA - dateB;
    });
  });

  readonly filteredHolidays = computed(() => {
    const type = this.selectedHolidayType();
    const holidays = this.sortedHolidays();
    if (type === 'ALL') {
      return holidays;
    }
    return holidays.filter((h) => h.type === type);
  });

  readonly totalHolidayDays = computed(() =>
    this.sortedHolidays().reduce((sum, h) => sum + (h.numberOfDays ?? 0), 0)
  );

  readonly filteredHolidayDays = computed(() =>
    this.filteredHolidays().reduce((sum, h) => sum + (h.numberOfDays ?? 0), 0)
  );

  readonly nextUpcomingHoliday = computed<UpcomingHolidayHighlight | null>(() => {
    const holidays = this.sortedHolidays();
    const ongoing = holidays.find(
      (h) => this.getTemporalStatus(h.startDate, h.endDate) === 'ONGOING'
    );
    if (ongoing) {
      return { holiday: ongoing, isOngoing: true, daysUntilStart: 0 };
    }
    const upcoming = holidays.find(
      (h) => this.getTemporalStatus(h.startDate, h.endDate) === 'UPCOMING'
    );
    if (upcoming) {
      return {
        holiday: upcoming,
        isOngoing: false,
        daysUntilStart: this.getDaysUntil(upcoming.startDate),
      };
    }
    return null;
  });

  readonly nextUpcomingSession = computed<UpcomingSessionHighlight | null>(() => {
    const allSessions: Array<{ session: CalendarSessionResponse; periodLabel: string }> = [];
    for (const period of this.sortedPeriods()) {
      const periodLabel = period.label || 'Période académique';
      for (const session of period.sessions ?? []) {
        allSessions.push({ session, periodLabel });
      }
    }
    allSessions.sort((a, b) => {
      const dateA = this.parseLocalDate(a.session.startDate)?.getTime() ?? 0;
      const dateB = this.parseLocalDate(b.session.startDate)?.getTime() ?? 0;
      return dateA - dateB;
    });

    const ongoing = allSessions.find(
      (item) => this.getTemporalStatus(item.session.startDate, item.session.endDate) === 'ONGOING'
    );
    if (ongoing) {
      return {
        session: ongoing.session,
        periodLabel: ongoing.periodLabel,
        isOngoing: true,
        daysUntilStart: 0,
      };
    }

    const upcoming = allSessions.find(
      (item) => this.getTemporalStatus(item.session.startDate, item.session.endDate) === 'UPCOMING'
    );
    if (upcoming) {
      return {
        session: upcoming.session,
        periodLabel: upcoming.periodLabel,
        isOngoing: false,
        daysUntilStart: this.getDaysUntil(upcoming.session.startDate),
      };
    }

    return null;
  });

  ngOnInit(): void {
    this.loadCalendar();
  }

  loadCalendar(): void {
    this.isLoading.set(true);
    this.error.set(null);
    this.activeYearStats.set(null);

    this.academicYearService.getDefaultAcademicCalendar().subscribe({
      next: (response) => {
        if (response && response.success && response.data) {
          this.calendar.set(response.data);
          this.loadActiveYearStats();
        } else if (response && response.data) {
          this.calendar.set(response.data);
          this.loadActiveYearStats();
        } else {
          this.calendar.set(null);
        }
        this.isLoading.set(false);
      },
      error: (err) => {
        console.error('Erreur lors du chargement du calendrier scolaire:', err);
        this.calendar.set(null);
        this.activeYearStats.set(null);
        this.error.set('Impossible de charger le calendrier de l\'année scolaire.');
        this.isLoading.set(false);
      },
    });
  }

  private loadActiveYearStats(): void {
    if (!this.academicYearService.getCurrentAcademicYear) {
      return;
    }
    this.academicYearService.getCurrentAcademicYear().subscribe({
      next: (res) => {
        this.activeYearStats.set(res?.data ?? null);
      },
      error: () => {
        this.activeYearStats.set(null);
      },
    });
  }

  setTab(tab: 'ALL' | 'PERIODS' | 'HOLIDAYS'): void {
    this.activeTab.set(tab);
  }

  setHolidayTypeFilter(type: HolidayFilterType): void {
    this.selectedHolidayType.set(type);
  }

  getTemporalStatus(startDate?: string, endDate?: string): TemporalStatus {
    const start = this.parseLocalDate(startDate);
    const end = this.parseLocalDate(endDate) ?? start;
    if (!start || !end) {
      return 'UPCOMING';
    }
    const today = this.getTodayMidnight();
    if (today.getTime() < start.getTime()) {
      return 'UPCOMING';
    }
    if (today.getTime() > end.getTime()) {
      return 'PAST';
    }
    return 'ONGOING';
  }

  getDaysUntil(startDate?: string): number {
    const start = this.parseLocalDate(startDate);
    if (!start) {
      return 0;
    }
    const diffMs = start.getTime() - this.getTodayMidnight().getTime();
    return Math.max(0, Math.round(diffMs / (1000 * 60 * 60 * 24)));
  }

  getPeriodProgress(period: CalendarPeriodResponse): number {
    const start = this.parseLocalDate(period.startDate);
    const end = this.parseLocalDate(period.endDate);
    if (!start || !end) {
      return 0;
    }
    const today = this.getTodayMidnight();
    if (today.getTime() <= start.getTime()) {
      return 0;
    }
    if (today.getTime() >= end.getTime()) {
      return 100;
    }
    const total = end.getTime() - start.getTime();
    if (total <= 0) {
      return 100;
    }
    const passed = today.getTime() - start.getTime();
    return Math.min(100, Math.max(0, Math.round((passed * 100) / total)));
  }

  getTemporalLabel(startDate?: string, endDate?: string): string {
    const status = this.getTemporalStatus(startDate, endDate);
    if (status === 'ONGOING') {
      return 'En cours';
    }
    if (status === 'PAST') {
      return 'Terminée';
    }
    const days = this.getDaysUntil(startDate);
    if (days === 0) {
      return 'Aujourd\'hui';
    }
    if (days === 1) {
      return 'Demain';
    }
    return `Dans ${days} j`;
  }

  getTemporalBadgeClass(startDate?: string, endDate?: string): string {
    const status = this.getTemporalStatus(startDate, endDate);
    switch (status) {
      case 'ONGOING':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'UPCOMING':
        return 'bg-sky-50 text-sky-700 border-sky-200';
      case 'PAST':
        return 'bg-slate-100 text-slate-600 border-slate-200';
    }
  }

  getYearStatusLabel(status: AcademicCalendarResponse.StatusEnum | undefined): string {
    switch (status) {
      case 'ENROLLMENT':
        return 'Inscriptions en cours';
      case 'IN_PROGRESS':
        return 'Année en cours';
      case 'PLANNED':
        return 'Planifiée';
      case 'CLOSING':
        return 'Clôture en cours';
      case 'COMPLETED':
        return 'Année terminée';
      default:
        return 'Année Scolaire Active';
    }
  }

  getYearStatusBadgeClass(status: AcademicCalendarResponse.StatusEnum | undefined): string {
    switch (status) {
      case 'IN_PROGRESS':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'ENROLLMENT':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      case 'PLANNED':
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case 'CLOSING':
        return 'bg-orange-50 text-orange-700 border-orange-200';
      case 'COMPLETED':
        return 'bg-slate-100 text-slate-700 border-slate-200';
      default:
        return 'bg-indigo-50 text-indigo-700 border-indigo-200';
    }
  }

  getHolidayTypeLabel(type: CalendarHolidayResponse.TypeEnum | undefined): string {
    switch (type) {
      case 'PUBLIC_HOLIDAY':
        return 'Jour Férié';
      case 'SCHOOL_BREAK':
        return 'Vacances Scolaires';
      case 'EXCEPTIONAL':
        return 'Congé Exceptionnel';
      default:
        return 'Congé';
    }
  }

  getHolidayBadgeClass(type: CalendarHolidayResponse.TypeEnum | undefined): string {
    switch (type) {
      case 'PUBLIC_HOLIDAY':
        return 'bg-purple-50 text-purple-700 border-purple-200';
      case 'SCHOOL_BREAK':
        return 'bg-teal-50 text-teal-700 border-teal-200';
      case 'EXCEPTIONAL':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      default:
        return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  }

  getSessionTypeLabel(type: CalendarSessionResponse.SessionTypeEnum | undefined): string {
    switch (type) {
      case 'MAIN':
        return 'Session Principale';
      case 'RETAKE':
        return 'Rattrapage';
      default:
        return type || 'Session d\'examen';
    }
  }

  getSessionBadgeClass(type: CalendarSessionResponse.SessionTypeEnum | undefined): string {
    switch (type) {
      case 'MAIN':
        return 'bg-indigo-50 text-indigo-700 border-indigo-200';
      case 'RETAKE':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      default:
        return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  }

  private parseLocalDate(dateStr?: string): Date | null {
    if (!dateStr) {
      return null;
    }
    const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(dateStr);
    if (match) {
      const year = Number(match[1]);
      const month = Number(match[2]) - 1;
      const day = Number(match[3]);
      return new Date(year, month, day);
    }
    const parsed = new Date(dateStr);
    if (Number.isNaN(parsed.getTime())) {
      return null;
    }
    return new Date(parsed.getFullYear(), parsed.getMonth(), parsed.getDate());
  }

  private getTodayMidnight(): Date {
    const now = new Date();
    return new Date(now.getFullYear(), now.getMonth(), now.getDate());
  }
}
