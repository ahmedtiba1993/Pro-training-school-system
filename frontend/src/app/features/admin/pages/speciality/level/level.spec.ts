import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of, throwError } from 'rxjs';
import { Level } from './level';
import { LevelControllerService, LevelResponse } from '../../../../../core/api';
import { ToastService } from '../../../../../shared/services/toast.service';

describe('Level Component', () => {
  let component: Level;
  let fixture: ComponentFixture<Level>;
  let mockLevelService: Partial<LevelControllerService>;
  let mockToastService: Partial<ToastService>;

  const mockLevels: LevelResponse[] = [
    {
      id: 1,
      label: 'Brevet Technicien Superieur',
      code: 'BTS',
      accessLevel: 'BACCALAUREATE' as LevelResponse.AccessLevelEnum,
      isActive: true
    },
    {
      id: 2,
      label: 'Brevet Technicien Professionnel',
      code: 'BTP',
      accessLevel: 'GRADE_9' as LevelResponse.AccessLevelEnum,
      isActive: false
    }
  ];

  beforeEach(async () => {
    mockLevelService = {
      getAllLevels: vi.fn().mockReturnValue(of({ success: true, data: mockLevels })),
      updateLevelStatus: vi
        .fn()
        .mockReturnValue(of({ success: true, message: 'SPECIALTY_LEVEL_STATUS_UPDATED', data: 1 })),
      createLevel: vi
        .fn()
        .mockReturnValue(of({ success: true, message: 'SPECIALTY_LEVEL_CREATED', data: 3 })),
      updateLevel: vi
        .fn()
        .mockReturnValue(of({ success: true, message: 'SPECIALTY_LEVEL_UPDATED', data: 1 }))
    };

    mockToastService = {
      success: vi.fn(),
      error: vi.fn(),
      info: vi.fn(),
      warning: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [Level],
      providers: [
        { provide: LevelControllerService, useValue: mockLevelService },
        { provide: ToastService, useValue: mockToastService }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Level);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create and load levels on init', () => {
    expect(component).toBeTruthy();
    expect(mockLevelService.getAllLevels).toHaveBeenCalled();
    expect(component.levels()).toEqual(mockLevels);
    expect(component.isLoading()).toBe(false);
  });

  it('should open and close the status toggle confirmation modal', () => {
    const level = mockLevels[0];
    component.openToggleConfirmModal(level);

    expect(component.isConfirmModalOpen()).toBe(true);
    expect(component.levelToToggle()).toEqual(level);

    component.closeConfirmModal();

    expect(component.isConfirmModalOpen()).toBe(false);
    expect(component.levelToToggle()).toBeNull();
  });

  it('should toggle level status to inactive and display success toast', () => {
    const level = mockLevels[0]; // isActive: true
    component.openToggleConfirmModal(level);

    component.confirmToggleLevelStatus();

    expect(mockLevelService.updateLevelStatus).toHaveBeenCalledWith(1, false);
    expect(mockToastService.success).toHaveBeenCalledWith('Niveau désactivé avec succès');
    expect(component.isConfirmModalOpen()).toBe(false);

    const updated = component.levels().find(l => l.id === 1);
    expect(updated?.isActive).toBe(false);
    expect(component.isToggling()).toBe(false);
  });

  it('should toggle level status to active and display success toast', () => {
    const level = mockLevels[1]; // isActive: false
    component.openToggleConfirmModal(level);

    component.confirmToggleLevelStatus();

    expect(mockLevelService.updateLevelStatus).toHaveBeenCalledWith(2, true);
    expect(mockToastService.success).toHaveBeenCalledWith('Niveau activé avec succès');
    expect(component.isConfirmModalOpen()).toBe(false);

    const updated = component.levels().find(l => l.id === 2);
    expect(updated?.isActive).toBe(true);
  });

  it('should handle error when toggle status fails', () => {
    mockLevelService.updateLevelStatus = vi.fn().mockReturnValue(
      throwError(() => ({ error: { message: 'SPECIALTY_LEVEL_NOT_FOUND' } }))
    );

    const level = mockLevels[0];
    component.openToggleConfirmModal(level);

    component.confirmToggleLevelStatus();

    expect(mockToastService.error).toHaveBeenCalledWith('Erreur de connexion au serveur');
    expect(component.isToggling()).toBe(false);
  });

  it('should validate max length constraints on code and label', () => {
    component.levelForm.patchValue({
      code: '12345678901', // 11 chars > 10
      label: 'A'.repeat(101), // 101 chars > 100
      accessLevel: 'BACCALAUREATE'
    });

    expect(component.levelForm.controls['code'].hasError('maxlength')).toBe(true);
    expect(component.levelForm.controls['label'].hasError('maxlength')).toBe(true);
    expect(component.levelForm.invalid).toBe(true);

    component.levelForm.patchValue({
      code: '1234567890', // 10 chars
      label: 'A'.repeat(100) // 100 chars
    });

    expect(component.levelForm.controls['code'].hasError('maxlength')).toBe(false);
    expect(component.levelForm.controls['label'].hasError('maxlength')).toBe(false);
  });

  it('should handle SPECIALTY_LEVEL_CODE_LOCKED_TRAININGS_EXIST error on update', () => {
    mockLevelService.updateLevel = vi.fn().mockReturnValue(
      throwError(() => ({
        error: { message: 'SPECIALTY_LEVEL_CODE_LOCKED_TRAININGS_EXIST' }
      }))
    );

    component.openEditModal(mockLevels[0]);
    component.levelForm.patchValue({ code: 'BTS_MOD' });

    component.onSubmit();

    expect(mockToastService.error).toHaveBeenCalledWith(
      'Impossible de modifier le code car des formations y sont déjà rattachées.'
    );
    expect(component.isSubmitting()).toBe(false);
  });

  it('should handle SPECIALTY_LEVEL_CODE_TOO_LONG backend error', () => {
    mockLevelService.createLevel = vi.fn().mockReturnValue(
      throwError(() => ({
        error: { message: 'SPECIALTY_LEVEL_CODE_TOO_LONG' }
      }))
    );

    component.levelForm.patchValue({
      code: 'BTS_LONG',
      label: 'Valid label',
      accessLevel: 'BACCALAUREATE'
    });

    component.onSubmit();

    expect(mockToastService.error).toHaveBeenCalledWith('Le code ne doit pas dépasser 10 caractères.');
  });
});
