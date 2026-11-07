import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of, throwError } from 'rxjs';
import { Training } from './training';
import {
  TrainingControllerService,
  LevelControllerService,
  SpecialtyControllerService,
  SpecialtyResponse,
  LevelResponse,
  TrainingResponse
} from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

describe('Training Component', () => {
  let component: Training;
  let fixture: ComponentFixture<Training>;
  let mockTrainingService: Partial<TrainingControllerService>;
  let mockLevelService: Partial<LevelControllerService>;
  let mockSpecialtyService: Partial<SpecialtyControllerService>;
  let mockToastService: Partial<ToastService>;

  const mockActiveSpecialties: SpecialtyResponse[] = [
    { id: 1, label: 'Développement Web', code: 'DEV', isActive: true },
    { id: 2, label: 'Réseaux & Sécurité', code: 'RES', isActive: true }
  ];

  const mockActiveLevels: LevelResponse[] = [
    { id: 10, code: 'BTS', label: 'Brevet de Technicien Supérieur', isActive: true },
    { id: 20, code: 'BTP', label: 'Brevet de Technicien Professionnel', isActive: true }
  ];

  beforeEach(async () => {
    mockTrainingService = {
      getAllPaged: vi.fn().mockReturnValue(
        of({
          success: true,
          data: { content: [], totalElements: 0, totalPages: 0 }
        })
      ),
      getActiveTrainingStats: vi.fn().mockReturnValue(
        of({
          success: true,
          data: []
        })
      ),
      activateTraining: vi.fn().mockReturnValue(of({ success: true, data: 1 })),
      suspendTraining: vi.fn().mockReturnValue(of({ success: true, data: 1 })),
      archiveTraining: vi.fn().mockReturnValue(of({ success: true, data: 1 }))
    };

    mockLevelService = {
      getActiveLevels: vi.fn().mockReturnValue(
        of({
          success: true,
          data: mockActiveLevels
        })
      )
    };

    mockSpecialtyService = {
      getActiveSpecialties: vi.fn().mockReturnValue(
        of({
          success: true,
          message: 'SPECIALTY_ACTIVE_LIST_RETRIEVED',
          data: mockActiveSpecialties
        })
      )
    };

    mockToastService = {
      success: vi.fn(),
      error: vi.fn(),
      info: vi.fn(),
      warning: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [Training],
      providers: [
        { provide: TrainingControllerService, useValue: mockTrainingService },
        { provide: LevelControllerService, useValue: mockLevelService },
        { provide: SpecialtyControllerService, useValue: mockSpecialtyService },
        { provide: ToastService, useValue: mockToastService }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Training);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create and load only active specialties on init', () => {
    expect(component).toBeTruthy();
    expect(mockSpecialtyService.getActiveSpecialties).toHaveBeenCalled();
    expect(component.specialties()).toEqual(mockActiveSpecialties);
    expect(component.specialties().every(s => s.isActive)).toBe(true);
  });

  it('should create and load only active levels on init', () => {
    expect(component).toBeTruthy();
    expect(mockLevelService.getActiveLevels).toHaveBeenCalled();
    expect(component.levels()).toEqual(mockActiveLevels);
    expect(component.levels().every(l => l.isActive)).toBe(true);
  });

  describe('Status Management', () => {
    it('should not open modal for ARCHIVED training and display warning', () => {
      component.openStatusModal({ id: 1, status: 'ARCHIVED' as TrainingResponse.StatusEnum });

      expect(component.isStatusModalOpen()).toBe(false);
      expect(mockToastService.warning).toHaveBeenCalled();
    });

    it('should configure allowed targets for DRAFT training (ACTIVE, ARCHIVED)', () => {
      component.openStatusModal({ id: 1, status: 'DRAFT' as TrainingResponse.StatusEnum });

      expect(component.isStatusModalOpen()).toBe(true);
      expect(component.availableStatuses()).toEqual([
        { value: 'ACTIVE', label: 'Actif' },
        { value: 'ARCHIVED', label: 'Archivé' }
      ]);
    });

    it('should configure allowed targets for ACTIVE training (SUSPENDED, ARCHIVED)', () => {
      component.openStatusModal({ id: 1, status: 'ACTIVE' as TrainingResponse.StatusEnum });

      expect(component.isStatusModalOpen()).toBe(true);
      expect(component.availableStatuses()).toEqual([
        { value: 'SUSPENDED', label: 'Suspendu' },
        { value: 'ARCHIVED', label: 'Archivé' }
      ]);
    });

    it('should configure allowed targets for SUSPENDED training (ACTIVE, ARCHIVED)', () => {
      component.openStatusModal({ id: 1, status: 'SUSPENDED' as TrainingResponse.StatusEnum });

      expect(component.isStatusModalOpen()).toBe(true);
      expect(component.availableStatuses()).toEqual([
        { value: 'ACTIVE', label: 'Actif' },
        { value: 'ARCHIVED', label: 'Archivé' }
      ]);
    });

    it('should call activateTraining when changing status to ACTIVE', () => {
      component.openStatusModal({ id: 10, status: 'DRAFT' as TrainingResponse.StatusEnum });
      component.statusControl.setValue('ACTIVE' as TrainingResponse.StatusEnum);

      component.submitStatusChange();

      expect(mockTrainingService.activateTraining).toHaveBeenCalledWith(10);
      expect(mockToastService.success).toHaveBeenCalledWith('Formation activée avec succès.');
      expect(component.isStatusModalOpen()).toBe(false);
    });

    it('should call suspendTraining when changing status to SUSPENDED', () => {
      component.openStatusModal({ id: 10, status: 'ACTIVE' as TrainingResponse.StatusEnum });
      component.statusControl.setValue('SUSPENDED' as TrainingResponse.StatusEnum);

      component.submitStatusChange();

      expect(mockTrainingService.suspendTraining).toHaveBeenCalledWith(10);
      expect(mockToastService.success).toHaveBeenCalledWith('Formation suspendue avec succès.');
      expect(component.isStatusModalOpen()).toBe(false);
    });

    it('should call archiveTraining when changing status to ARCHIVED', () => {
      component.openStatusModal({ id: 10, status: 'ACTIVE' as TrainingResponse.StatusEnum });
      component.statusControl.setValue('ARCHIVED' as TrainingResponse.StatusEnum);

      component.submitStatusChange();

      expect(mockTrainingService.archiveTraining).toHaveBeenCalledWith(10);
      expect(mockToastService.success).toHaveBeenCalledWith('Formation archivée avec succès.');
      expect(component.isStatusModalOpen()).toBe(false);
    });

    it('should handle backend error when activating with inactive level', () => {
      mockTrainingService.activateTraining = vi.fn().mockReturnValue(
        throwError(() => ({ error: { message: 'SPECIALTY_LEVEL_NOT_ACTIVE' } }))
      );

      component.openStatusModal({ id: 10, status: 'DRAFT' as TrainingResponse.StatusEnum });
      component.statusControl.setValue('ACTIVE' as TrainingResponse.StatusEnum);

      component.submitStatusChange();

      expect(mockToastService.error).toHaveBeenCalledWith(
        "Impossible d'activer la formation : le niveau associé est inactif."
      );
    });
  });

  describe('Form Error Handling (onSubmit)', () => {
    beforeEach(() => {
      component.trainingForm.patchValue({
        description: 'Test',
        levelId: 10,
        specialtyId: 1,
        trainingType: 'ACCREDITED',
        durationValue: 2,
        durationUnit: 'YEARS'
      });
    });

    it('should display specific error when combination already exists', () => {
      mockTrainingService.createTraining = vi.fn().mockReturnValue(
        throwError(() => ({ error: { message: 'SPECIALTY_TRAINING_COMBINATION_ALREADY_EXISTS' } }))
      );

      component.onSubmit();

      expect(mockToastService.error).toHaveBeenCalledWith(
        'Cette combinaison (Spécialité + Niveau + Type) existe déjà.'
      );
    });

    it('should display specific error when type is locked due to existing promotions', () => {
      component.openEditModal({
        id: 5,
        description: 'Test',
        levelId: 10,
        specialtyId: 1,
        trainingType: 'ACCREDITED' as TrainingResponse.TrainingTypeEnum,
        durationValue: 2,
        durationUnit: 'YEARS' as TrainingResponse.DurationUnitEnum,
        status: 'DRAFT' as TrainingResponse.StatusEnum
      });

      mockTrainingService.updateTraining = vi.fn().mockReturnValue(
        throwError(() => ({ error: { message: 'SPECIALTY_TRAINING_PROMOTIONS_EXIST_TYPE_LOCKED' } }))
      );

      component.onSubmit();

      expect(mockToastService.error).toHaveBeenCalledWith(
        'Impossible de modifier le type : des promotions sont déjà rattachées à cette formation.'
      );
    });

    it('should validate max length 1000 on description', () => {
      component.trainingForm.patchValue({
        description: 'A'.repeat(1001)
      });
      expect(component.trainingForm.controls['description'].hasError('maxlength')).toBe(true);

      component.trainingForm.patchValue({
        description: 'A'.repeat(1000)
      });
      expect(component.trainingForm.controls['description'].hasError('maxlength')).toBe(false);
    });

    it('should display specific error when description is too long from backend', () => {
      mockTrainingService.createTraining = vi.fn().mockReturnValue(
        throwError(() => ({ error: { message: 'SPECIALTY_TRAINING_DESCRIPTION_TOO_LONG' } }))
      );

      component.onSubmit();

      expect(mockToastService.error).toHaveBeenCalledWith(
        'La description ne doit pas dépasser 1000 caractères.'
      );
    });

    it('should display specific error when level is inactive', () => {
      mockTrainingService.createTraining = vi.fn().mockReturnValue(
        throwError(() => ({ error: { message: 'SPECIALTY_LEVEL_NOT_ACTIVE' } }))
      );

      component.onSubmit();

      expect(mockToastService.error).toHaveBeenCalledWith('Le niveau sélectionné est inactif.');
    });
  });
});
