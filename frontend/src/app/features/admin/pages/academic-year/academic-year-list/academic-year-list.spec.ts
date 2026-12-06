import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of, throwError } from 'rxjs';
import { provideRouter } from '@angular/router';
import { AcademicYearList } from './academic-year-list';
import { AcademicYearControllerService, AcademicYearResponse } from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

describe('AcademicYearList', () => {
  let component: AcademicYearList;
  let fixture: ComponentFixture<AcademicYearList>;
  let mockApiService: Partial<AcademicYearControllerService>;
  let mockToastService: Partial<ToastService>;

  beforeEach(async () => {
    mockApiService = {
      getCurrentAcademicYear: vi.fn().mockReturnValue(of({ success: true, data: null })),
      getAllAcademicYears: vi.fn().mockReturnValue(of({ success: true, data: { content: [], totalElements: 0 } })),
      updateAcademicYear: vi.fn(),
      deleteAcademicYear: vi.fn(),
      toggleLock: vi.fn(),
      changeAcademicYearStatus: vi.fn()
    };

    mockToastService = {
      success: vi.fn(),
      error: vi.fn(),
      info: vi.fn(),
      warning: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [AcademicYearList],
      providers: [
        provideRouter([]),
        { provide: AcademicYearControllerService, useValue: mockApiService },
        { provide: ToastService, useValue: mockToastService }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(AcademicYearList);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('devrait bloquer la suppression si l année est verrouillée', () => {
    const lockedYear: AcademicYearResponse = {
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: true,
      isDefault: false
    };

    component.selectedYearForDelete.set(lockedYear);
    component.confirmDelete();

    expect(mockToastService.error).toHaveBeenCalledWith('Impossible de supprimer une année académique verrouillée.');
    expect(mockApiService.deleteAcademicYear).not.toHaveBeenCalled();
  });

  it('devrait afficher une notification d erreur si le backend refuse la suppression d une année verrouillée', () => {
    const lockedYear: AcademicYearResponse = {
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false,
      isDefault: false
    };

    mockApiService.deleteAcademicYear = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'ACADEMIC_YEAR_CANNOT_BE_DELETED_LOCKED' } }))
    );

    component.selectedYearForDelete.set(lockedYear);
    component.confirmDelete();

    expect(mockToastService.error).toHaveBeenCalledWith('Impossible de supprimer une année académique verrouillée.');
  });

  it('devrait afficher une notification d erreur si le backend refuse la modification d une année verrouillée', () => {
    component.editingYearId.set(1);
    component.addForm.setValue({
      label: '2025-2026',
      startDate: '2025-09-01',
      endDate: '2026-06-30'
    });

    mockApiService.updateAcademicYear = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'ACADEMIC_YEAR_CANNOT_BE_UPDATED_LOCKED' } }))
    );

    component.submitAddForm();

    expect(mockToastService.error).toHaveBeenCalledWith('Impossible de modifier une année académique verrouillée.');
  });

  it('devrait notifier l impossibilité de modifier le verrouillage sur une année en clôture ou terminée', () => {
    const year: AcademicYearResponse = {
      id: 1,
      label: '2025-2026',
      status: 'CLOSING',
      isLocked: true
    };

    component.selectedYearForToggleLock.set(year);

    mockApiService.toggleLock = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'ACADEMIC_YEAR_CANNOT_MODIFY_LOCK_WHEN_CLOSING_OR_COMPLETED' } }))
    );

    component.confirmToggleLock();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de modifier le verrouillage d'une année en cours de clôture ou terminée."
    );
  });

  it('devrait notifier l impossibilité de modifier le verrouillage sur une année en planification (brouillon)', () => {
    const year: AcademicYearResponse = {
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    };

    component.selectedYearForToggleLock.set(year);

    mockApiService.toggleLock = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'ACADEMIC_YEAR_CANNOT_MODIFY_LOCK_IN_DRAFT' } }))
    );

    component.confirmToggleLock();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de verrouiller ou déverrouiller une année en cours de planification (brouillon)."
    );
  });

  it('devrait notifier l impossibilité de passer en ENROLLMENT sans période', () => {
    const year: AcademicYearResponse = {
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    };

    component.selectedYearDetails.set(year);
    component.pendingNextStatus.set('ENROLLMENT');

    mockApiService.changeAcademicYearStatus = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'ACADEMIC_YEAR_MUST_HAVE_PERIODS_FOR_ENROLLMENT' } }))
    );

    component.confirmChangeStatus();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Pour ouvrir les inscriptions, l'année de formation doit comporter au moins une période."
    );
  });

  it('devrait notifier l impossibilité de passer en ENROLLMENT si une période manque de session MAIN', () => {
    const year: AcademicYearResponse = {
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    };

    component.selectedYearDetails.set(year);
    component.pendingNextStatus.set('ENROLLMENT');

    mockApiService.changeAcademicYearStatus = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'EVERY_PERIOD_MUST_HAVE_MAIN_SESSION_FOR_ENROLLMENT' } }))
    );

    component.confirmChangeStatus();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Chaque période scolaire doit comporter une session d'examen principale (MAIN)."
    );
  });

  it('devrait notifier si une promotion homologuée active n a aucune matière lors du passage en IN_PROGRESS', () => {
    const year: AcademicYearResponse = {
      id: 1,
      label: '2025-2026',
      status: 'ENROLLMENT',
      isLocked: false
    };

    component.selectedYearDetails.set(year);
    component.pendingNextStatus.set('IN_PROGRESS');

    mockApiService.changeAcademicYearStatus = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'SESSION_PROMOTION_REQUIRES_SUBJECTS_BEFORE_START' } }))
    );

    component.confirmChangeStatus();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de démarrer l'année : au moins une promotion homologuée active n'a aucune matière affectée."
    );
  });

  it('devrait afficher une erreur quand le backend renvoie LABEL_YEARS_MUST_MATCH_START_AND_END_DATES', () => {
    component.openAddModal();
    component.addForm.setValue({
      label: '2025-2026',
      startDate: '2028-09-01',
      endDate: '2029-06-30'
    });

    mockApiService.createAcademicYear = vi.fn().mockReturnValue(
      throwError(() => ({
        error: {
          errors: [{ message: 'LABEL_YEARS_MUST_MATCH_START_AND_END_DATES' }]
        }
      }))
    );

    component.submitAddForm();

    expect(mockToastService.error).toHaveBeenCalledWith(
      'Les années du libellé doivent correspondre aux dates de début et de fin.'
    );
  });

  it('devrait notifier l impossibilité de modifier une année en clôture ou terminée', () => {
    component.editAcademicYear({
      id: 1,
      label: '2025-2026',
      startDate: '2025-09-01',
      endDate: '2026-06-30',
      status: 'CLOSING'
    });

    mockApiService.updateAcademicYear = vi.fn().mockReturnValue(
      throwError(() => ({
        error: { message: 'UPDATE_FORBIDDEN_FOR_CURRENT_STATUS' }
      }))
    );

    component.submitAddForm();

    expect(mockToastService.error).toHaveBeenCalledWith(
      'Impossible de modifier une année de formation en cours de clôture ou terminée.'
    );
  });

  it('devrait notifier que le libellé ne peut pas être modifié quand l année est en cours', () => {
    component.editAcademicYear({
      id: 1,
      label: '2025-2026',
      startDate: '2025-09-01',
      endDate: '2026-06-30',
      status: 'IN_PROGRESS'
    });

    component.addForm.patchValue({ label: '2025-2027' });

    mockApiService.updateAcademicYear = vi.fn().mockReturnValue(
      throwError(() => ({
        error: { message: 'LABEL_NOT_MODIFIABLE_WHEN_IN_PROGRESS' }
      }))
    );

    component.submitAddForm();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Le libellé ne peut pas être modifié lorsque l'année est en cours."
    );
  });

  it('devrait notifier que le libellé ne peut pas être modifié en ENROLLMENT (LABEL_NOT_MODIFIABLE_WHEN_ENROLLMENT)', () => {
    component.editAcademicYear({
      id: 1,
      label: '2025-2026',
      startDate: '2025-09-01',
      endDate: '2026-06-30',
      status: 'ENROLLMENT'
    });
    component.addForm.patchValue({ label: '2026-2027' });

    mockApiService.updateAcademicYear = vi.fn().mockReturnValue(
      throwError(() => ({
        error: { message: 'LABEL_NOT_MODIFIABLE_WHEN_ENROLLMENT' }
      }))
    );

    component.submitAddForm();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Le libellé ne peut pas être modifié pendant la période d'inscription."
    );
  });

  it('devrait autoriser la modification lorsque la date de fin est dans le passé', () => {
    component.editAcademicYear({
      id: 1,
      label: '2025-2026',
      startDate: '2025-09-01',
      endDate: '2026-06-30',
      status: 'IN_PROGRESS'
    });
    component.addForm.patchValue({ endDate: '2025-05-10' });

    mockApiService.updateAcademicYear = vi.fn().mockReturnValue(of({ success: true, data: 1 }));

    component.submitAddForm();

    expect(mockApiService.updateAcademicYear).toHaveBeenCalledWith(1, {
      label: '2025-2026',
      startDate: '2025-09-01',
      endDate: '2025-05-10'
    });
    expect(mockToastService.success).toHaveBeenCalledWith('Année modifiée avec succès');
  });

  it('devrait notifier le refus de suppression si l année contient encore des périodes ou jours fériés', () => {
    const year: AcademicYearResponse = {
      id: 1,
      label: '2025-2026',
      status: 'PLANNED',
      isLocked: false
    };

    component.selectedYearForDelete.set(year);

    // Test with ACADEMIC_YEAR_CANNOT_DELETE_HAS_PERIODS
    mockApiService.deleteAcademicYear = vi.fn().mockReturnValue(
      throwError(() => ({
        error: { message: 'ACADEMIC_YEAR_CANNOT_DELETE_HAS_PERIODS' }
      }))
    );

    component.confirmDelete();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer l'année : elle contient encore des périodes scolaires."
    );

    // Test with ACADEMIC_YEAR_CANNOT_DELETE_HAS_HOLIDAYS
    mockApiService.deleteAcademicYear = vi.fn().mockReturnValue(
      throwError(() => ({
        error: { message: 'ACADEMIC_YEAR_CANNOT_DELETE_HAS_HOLIDAYS' }
      }))
    );

    component.confirmDelete();

    expect(mockToastService.error).toHaveBeenCalledWith(
      "Impossible de supprimer l'année : elle contient encore des jours fériés."
    );
  });
  it('devrait recharger loadCurrentActiveYear lors du succès d ajout ou modification (handleSuccess)', () => {
    mockApiService.createAcademicYear = vi.fn().mockReturnValue(of({ success: true, data: 10 }));
    mockApiService.getCurrentAcademicYear = vi.fn().mockReturnValue(of({ success: true, data: null }));

    component.openAddModal();
    component.addForm.setValue({
      label: '2026-2027',
      startDate: '2026-09-01',
      endDate: '2027-06-30'
    });

    component.submitAddForm();

    expect(mockToastService.success).toHaveBeenCalledWith('Année ajoutée avec succès');
    expect(mockApiService.getCurrentAcademicYear).toHaveBeenCalled();
  });

  it('devrait afficher "Inter-période" sans décompte de jours quand aucune période n est active', () => {
    component.currentActiveYear.set({
      id: 1,
      label: '2026-2027',
      startDate: '2026-09-01',
      endDate: '2027-06-30',
      status: 'IN_PROGRESS',
      remainingDaysInYear: 180,
      yearProgress: 50,
      currentPeriodLabel: undefined,
      periodProgress: 0,
      remainingDaysInCurrentPeriod: undefined
    });

    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.textContent).toContain('Inter-période');
    expect(compiled.textContent).not.toContain('Fin dans');
  });

  it('devrait utiliser yearProgress pour le pourcentage et la jauge de fin d année', () => {
    component.currentActiveYear.set({
      id: 1,
      label: '2026-2027',
      startDate: '2026-09-01',
      endDate: '2027-06-30',
      status: 'IN_PROGRESS',
      remainingDaysInYear: 90,
      yearProgress: 75,
      currentPeriodLabel: 'Semestre 2',
      periodProgress: 30,
      remainingDaysInCurrentPeriod: 45
    });

    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;

    // Should display 75% for yearProgress, not 30% from periodProgress
    expect(compiled.textContent).toContain('75%');
  });
});