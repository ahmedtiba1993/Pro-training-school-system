import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of, throwError } from 'rxjs';
import { Holiday } from './holiday';
import {
  AcademicYearControllerService,
  HolidayControllerService,
  HolidayResponse
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

describe('Holiday Component', () => {
  let component: Holiday;
  let fixture: ComponentFixture<Holiday>;
  let mockAcademicYearService: Partial<AcademicYearControllerService>;
  let mockHolidayService: Partial<HolidayControllerService>;
  let mockToastService: Partial<ToastService>;

  const mockOpenYears = [
    { id: 1, label: '2025-2026', isDefault: true },
    { id: 2, label: '2026-2027', isDefault: false }
  ];

  const mockHolidays: HolidayResponse[] = [
    {
      id: 10,
      label: "Vacances d'hiver",
      labelAr: 'عطلة الشتاء',
      startDate: '2026-12-20',
      endDate: '2027-01-03',
      type: 'SCHOOL_BREAK',
      numberOfDays: 14,
      academicYearId: 1
    },
    {
      id: 11,
      label: 'Fête de la Révolution',
      labelAr: 'عيد الثورة',
      startDate: '2027-01-14',
      endDate: '2027-01-14',
      type: 'PUBLIC_HOLIDAY',
      numberOfDays: 1,
      academicYearId: 1
    }
  ];

  beforeEach(async () => {
    mockAcademicYearService = {
      getOpenAcademicYears: vi.fn().mockReturnValue(of({ success: true, data: mockOpenYears }))
    };

    mockHolidayService = {
      getHolidaysByAcademicYearId: vi.fn().mockReturnValue(of({ success: true, data: mockHolidays })),
      createHoliday: vi.fn().mockReturnValue(of({ success: true, data: 100 })),
      updateHoliday: vi.fn().mockReturnValue(of({ success: true, data: mockHolidays[0] }))
    };

    mockToastService = {
      success: vi.fn(),
      error: vi.fn(),
      info: vi.fn(),
      warning: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [Holiday],
      providers: [
        { provide: AcademicYearControllerService, useValue: mockAcademicYearService },
        { provide: HolidayControllerService, useValue: mockHolidayService },
        { provide: ToastService, useValue: mockToastService }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Holiday);
    component = fixture.componentInstance;
  });

  it('devrait initialiser le composant et charger les années et les vacances', () => {
    fixture.detectChanges();

    expect(component.academicYears().length).toBe(2);
    expect(component.selectedYearId()).toBe(1);
    expect(component.holidays().length).toBe(2);
    expect(component.isLoading()).toBe(false);
    expect(component.totalHolidayDays()).toBe(15);
  });

  it('devrait réinitialiser le formulaire incluant labelAr lors de openModal', () => {
    component.openModal();

    expect(component.showHolidayModal()).toBe(true);
    expect(component.editingHolidayId()).toBeNull();
    expect(component.holidayForm.get('labelAr')?.value).toBe('');
    expect(component.holidayForm.get('type')?.value).toBe('SCHOOL_BREAK');
  });

  it('devrait pré-remplir le champ labelAr lors de editHoliday', () => {
    const holidayToEdit: HolidayResponse = {
      id: 10,
      label: "Vacances d'hiver",
      labelAr: 'عطلة الشتاء',
      startDate: '2026-12-20',
      endDate: '2027-01-03',
      type: 'SCHOOL_BREAK',
      academicYearId: 1
    };

    component.editHoliday(holidayToEdit);

    expect(component.showHolidayModal()).toBe(true);
    expect(component.editingHolidayId()).toBe(10);
    expect(component.holidayForm.get('label')?.value).toBe("Vacances d'hiver");
    expect(component.holidayForm.get('labelAr')?.value).toBe('عطلة الشتاء');
  });

  it('devrait envoyer le payload contenant labelAr lors de la création d une vacance', () => {
    fixture.detectChanges();
    component.openModal();

    component.holidayForm.setValue({
      label: "Vacances de Printemps",
      labelAr: "عطلة الربيع",
      type: "SCHOOL_BREAK",
      startDate: "2027-03-15",
      endDate: "2027-03-28"
    });

    component.submitHoliday();

    expect(mockHolidayService.createHoliday).toHaveBeenCalledWith(
      expect.objectContaining({
        label: "Vacances de Printemps",
        labelAr: "عطلة الربيع",
        type: "SCHOOL_BREAK",
        startDate: "2027-03-15",
        endDate: "2027-03-28",
        academicYearId: 1
      })
    );
    expect(mockToastService.success).toHaveBeenCalledWith('Vacances ajoutées avec succès');
    expect(component.showHolidayModal()).toBe(false);
  });

  it('devrait envoyer labelAr undefined si le champ arabe est laissé vide', () => {
    fixture.detectChanges();
    component.openModal();

    component.holidayForm.setValue({
      label: "Congé exceptionnel",
      labelAr: "   ",
      type: "EXCEPTIONAL",
      startDate: "2027-04-10",
      endDate: ""
    });

    component.submitHoliday();

    expect(mockHolidayService.createHoliday).toHaveBeenCalledWith(
      expect.objectContaining({
        label: "Congé exceptionnel",
        labelAr: undefined,
        type: "EXCEPTIONAL",
        startDate: "2027-04-10",
        endDate: undefined,
        academicYearId: 1
      })
    );
  });

  it('devrait envoyer le payload avec labelAr lors de la mise à jour d une vacance', () => {
    fixture.detectChanges();
    component.editHoliday(mockHolidays[0]);

    component.holidayForm.patchValue({
      labelAr: "عطلة الشتاء المحدثة"
    });

    component.submitHoliday();

    expect(mockHolidayService.updateHoliday).toHaveBeenCalledWith(
      10,
      expect.objectContaining({
        label: "Vacances d'hiver",
        labelAr: "عطلة الشتاء المحدثة",
        academicYearId: 1
      })
    );
    expect(mockToastService.success).toHaveBeenCalledWith('Vacances modifiées avec succès');
  });

  it('devrait calculer isYearLocked correctement selon l année sélectionnée', () => {
    fixture.detectChanges();
    expect(component.isYearLocked()).toBe(false);

    component.academicYears.set([
      { id: 1, label: '2025-2026', isDefault: true, isLocked: true }
    ]);
    expect(component.isYearLocked()).toBe(true);
  });

  it('devrait bloquer la suppression d un congé si l année est verrouillée', () => {
    component.academicYears.set([
      { id: 1, label: '2025-2026', status: 'PLANNED', isLocked: true }
    ]);
    component.selectedYearId.set(1);
    component.selectedHolidayForDelete.set(mockHolidays[0]);

    component.confirmDelete();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer ce congé : l'année de formation est verrouillée."
    );
  });

  it('devrait afficher une notification d erreur si le backend renvoie ACADEMIC_YEAR_IS_LOCKED', () => {
    component.academicYears.set([
      { id: 1, label: '2025-2026', status: 'PLANNED', isLocked: false }
    ]);
    component.selectedYearId.set(1);
    component.selectedHolidayForDelete.set(mockHolidays[0]);

    mockHolidayService.deleteHoliday = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'ACADEMIC_YEAR_IS_LOCKED' } }))
    );

    component.confirmDelete();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer ce congé : l'année de formation est verrouillée."
    );
  });

  it('devrait afficher une notification explicite si les dates du congé dépassent celles de l année de formation', () => {
    fixture.detectChanges();
    component.openModal();

    component.holidayForm.setValue({
      label: "Congé Hors Limites",
      labelAr: "",
      type: "SCHOOL_BREAK",
      startDate: "2024-05-01",
      endDate: "2024-05-10"
    });

    mockHolidayService.createHoliday = vi.fn().mockReturnValue(
      throwError(() => ({
        error: {
          errorCode: 'ERR_VALIDATION',
          message: 'HOLIDAY_DATES_MUST_BE_WITHIN_ACADEMIC_YEAR_DATES',
          success: false
        }
      }))
    );

    component.submitHoliday();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Les dates du congé doivent être comprises dans celles de l'année de formation."
    );
    expect(component.isSaving()).toBe(false);
  });

  it('devrait afficher une notification explicite si l année est en clôture ou terminée', () => {
    fixture.detectChanges();
    component.openModal();

    component.holidayForm.setValue({
      label: "Congé Année Clôturée",
      labelAr: "",
      type: "SCHOOL_BREAK",
      startDate: "2026-06-01",
      endDate: "2026-06-05"
    });

    mockHolidayService.createHoliday = vi.fn().mockReturnValue(
      throwError(() => ({
        error: {
          errorCode: 'ERR_VALIDATION',
          message: 'CREATION_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED',
          success: false
        }
      }))
    );

    component.submitHoliday();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible d'enregistrer des congés pour une année en cours de clôture ou terminée."
    );
    expect(component.isSaving()).toBe(false);
  });

  it('devrait afficher une notification explicite si les dates chevauchent un autre congé existant', () => {
    fixture.detectChanges();
    component.openModal();

    component.holidayForm.setValue({
      label: "Congé Chevauchant",
      labelAr: "",
      type: "SCHOOL_BREAK",
      startDate: "2026-12-25",
      endDate: "2026-12-28"
    });

    mockHolidayService.createHoliday = vi.fn().mockReturnValue(
      throwError(() => ({
        error: {
          errorCode: 'ENTITY_ALREADY_EXISTS',
          message: 'HOLIDAY_DATES_OVERLAP_EXISTING_HOLIDAY',
          success: false
        }
      }))
    );

    component.submitHoliday();

    expect(mockToastService.error).toHaveBeenCalledWith(
      'Ces dates chevauchent une autre période de vacances ou un jour férié.'
    );
    expect(component.isSaving()).toBe(false);
  });

  it('devrait afficher une notification si la validation Bean signale une date de fin antérieure', () => {
    fixture.detectChanges();
    component.openModal();

    component.holidayForm.setValue({
      label: "Congé Invalide",
      labelAr: "",
      type: "SCHOOL_BREAK",
      startDate: "2027-02-10",
      endDate: "2027-02-05"
    });

    mockHolidayService.createHoliday = vi.fn().mockReturnValue(
      throwError(() => ({
        error: {
          errorCode: 'VALIDATION_ERROR',
          message: 'Validation failed',
          errors: [{ field: 'endDate', message: 'ACADEMIC_HOLIDAY_END_DATE_BEFORE_START_DATE' }],
          success: false
        }
      }))
    );

    component.submitHoliday();

    expect(mockToastService.error).toHaveBeenCalledWith(
      'La date de fin ne peut pas être antérieure à la date de début.'
    );
    expect(component.isSaving()).toBe(false);
  });
  it('devrait calculer nextHoliday et daysUntilNextHoliday = 0 pour un congé commençant aujourd hui', () => {
    const todayStr = component.getTodayString();
    component.holidays.set([
      {
        id: 1,
        label: "Congé d'aujourd'hui",
        startDate: todayStr,
        endDate: todayStr,
        type: 'PUBLIC_HOLIDAY'
      }
    ]);

    expect(component.nextHoliday()?.id).toBe(1);
    expect(component.daysUntilNextHoliday()).toBe(0);
  });

  it('devrait calculer nextHoliday et daysUntilNextHoliday = 0 pour un congé multi-jours en cours', () => {
    const now = new Date();
    const pastDate = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 3);
    const futureDate = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 4);
    const pastStr = component.formatDateForInput(pastDate);
    const futureStr = component.formatDateForInput(futureDate);

    component.holidays.set([
      {
        id: 2,
        label: "Vacances en cours",
        startDate: pastStr,
        endDate: futureStr,
        type: 'SCHOOL_BREAK'
      }
    ]);

    expect(component.nextHoliday()?.id).toBe(2);
    expect(component.daysUntilNextHoliday()).toBe(0);
  });

  it('devrait calculer le nombre exact de jours pour un congé futur', () => {
    const now = new Date();
    const futureDate = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 5);
    const futureStr = component.formatDateForInput(futureDate);

    component.holidays.set([
      {
        id: 3,
        label: 'Futur congé',
        startDate: futureStr,
        endDate: futureStr,
        type: 'PUBLIC_HOLIDAY'
      }
    ]);

    expect(component.nextHoliday()?.id).toBe(3);
    expect(component.daysUntilNextHoliday()).toBe(5);
  });

  it('devrait retourner null pour nextHoliday et daysUntilNextHoliday si tous les congés sont passés', () => {
    const now = new Date();
    const pastDate = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 10);
    const pastStr = component.formatDateForInput(pastDate);

    component.holidays.set([
      {
        id: 4,
        label: 'Congé passé',
        startDate: pastStr,
        endDate: pastStr,
        type: 'PUBLIC_HOLIDAY'
      }
    ]);

    expect(component.nextHoliday()).toBeNull();
    expect(component.daysUntilNextHoliday()).toBeNull();
  });

  it('formatDateForInput ne devrait pas décaler les dates locales d un jour', () => {
    const date = new Date(2026, 11, 25); // Dec 25, 2026 local
    expect(component.formatDateForInput(date)).toBe('2026-12-25');
    expect(component.formatDateForInput('2026-12-25')).toBe('2026-12-25');
    expect(component.formatDateForInput('2026-12-25T14:30:00+01:00')).toBe('2026-12-25');
  });
});