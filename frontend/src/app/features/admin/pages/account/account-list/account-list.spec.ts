import { describe, it, expect, beforeEach, vi } from 'vitest';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { AccountList } from './account-list';
import { UserControllerService } from '../../../../../core/api/api/user-controller.service';
import { UserResponse } from '../../../../../core/api/model/user-response';

describe('AccountList', () => {
  let component: AccountList;
  let fixture: ComponentFixture<AccountList>;

  const mockUserApiService = {
    getAllUsersPaged: () =>
      of({
        data: {
          content: [],
          totalElements: 0,
          pageNumber: 0,
          pageSize: 10,
          totalPages: 0,
          isLast: true
        }
      }),
    suspendUser: () => of({}),
    activateUser: () => of({}),
    archiveUser: () => of({}),
    resetPassword: () => of({}),
    getUserById: (id: number) =>
      of({
        data: {
          id,
          username: 'johndoe',
          role: UserResponse.RoleEnum.RoleTeacher,
          status: UserResponse.StatusEnum.Active,
          forcePasswordChange: false,
          personId: 99,
          firstName: 'John',
          lastName: 'Doe',
          email: 'john.doe@example.com',
          phone: '+123456789',
          lastLoginAt: '2026-05-12T14:30:00Z',
          passwordChangedAt: '2026-05-10T11:00:00Z'
        }
      })
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AccountList],
      providers: [{ provide: UserControllerService, useValue: mockUserApiService }]
    }).compileComponents();

    fixture = TestBed.createComponent(AccountList);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should open and close confirm modal with correct parameters', () => {
    component.openConfirmModal('VALIDATE', 123);
    expect(component.confirmModal()).toEqual({ isOpen: true, type: 'VALIDATE', userId: 123 });

    component.closeConfirmModal();
    expect(component.confirmModal()).toEqual({ isOpen: false, type: null, userId: null });
  });

  it('should call activateUser when confirming VALIDATE action', () => {
    const activateSpy = vi.spyOn(mockUserApiService, 'activateUser');
    component.openConfirmModal('VALIDATE', 42);
    component.executeConfirmAction();

    expect(activateSpy).toHaveBeenCalledWith(42);
  });

  it('should call activateUser when confirming REACTIVATE action', () => {
    const activateSpy = vi.spyOn(mockUserApiService, 'activateUser');
    component.openConfirmModal('REACTIVATE', 43);
    component.executeConfirmAction();

    expect(activateSpy).toHaveBeenCalledWith(43);
  });

  it('should call suspendUser when confirming SUSPEND action', () => {
    const suspendSpy = vi.spyOn(mockUserApiService, 'suspendUser');
    component.openConfirmModal('SUSPEND', 44);
    component.executeConfirmAction();

    expect(suspendSpy).toHaveBeenCalledWith(44);
  });

  it('should call archiveUser when confirming ARCHIVE action', () => {
    const archiveSpy = vi.spyOn(mockUserApiService, 'archiveUser');
    component.openConfirmModal('ARCHIVE', 45);
    component.executeConfirmAction();

    expect(archiveSpy).toHaveBeenCalledWith(45);
  });

  it('should toggle and close context menu', () => {
    component.toggleMenu(10);
    expect(component.activeMenuUserId()).toBe(10);

    component.toggleMenu(10);
    expect(component.activeMenuUserId()).toBeNull();
    expect(component.menuPosition()).toBeNull();

    component.toggleMenu(20);
    expect(component.activeMenuUserId()).toBe(20);

    component.closeMenu();
    expect(component.activeMenuUserId()).toBeNull();
    expect(component.menuPosition()).toBeNull();
  });

  describe('User Details Modal', () => {
    it('should open detail modal with user and fetch fresh details via getUserById', () => {
      const getUserByIdSpy = vi.spyOn(mockUserApiService, 'getUserById');
      const initialUser: UserResponse = {
        id: 77,
        username: 'johndoe',
        role: UserResponse.RoleEnum.RoleTeacher,
        status: UserResponse.StatusEnum.Active
      };

      component.openDetailModal(initialUser);

      expect(component.isDetailModalOpen()).toBe(true);
      expect(getUserByIdSpy).toHaveBeenCalledWith(77);
      expect(component.selectedUserForDetail()).toEqual(
        expect.objectContaining({
          id: 77,
          username: 'johndoe',
          firstName: 'John',
          lastName: 'Doe',
          email: 'john.doe@example.com'
        })
      );
      expect(component.isLoadingDetail()).toBe(false);
    });

    it('should close detail modal and reset selected user', () => {
      const user: UserResponse = {
        id: 88,
        username: 'test',
        role: UserResponse.RoleEnum.RoleAdmin,
        status: UserResponse.StatusEnum.Active
      };
      component.openDetailModal(user);
      expect(component.isDetailModalOpen()).toBe(true);
      expect(component.selectedUserForDetail()).not.toBeNull();

      component.closeDetailModal();

      expect(component.isDetailModalOpen()).toBe(false);
      expect(component.selectedUserForDetail()).toBeNull();
      expect(component.isLoadingDetail()).toBe(false);
    });
  });

  describe('passwordForm and validation', () => {
    it('should be invalid when fields are empty', () => {
      expect(component.passwordForm.valid).toBe(false);
      expect(component.passwordForm.get('newPassword')?.hasError('required')).toBe(true);
      expect(component.passwordForm.get('confirmNewPasswd')?.hasError('required')).toBe(true);
    });

    it('should set passwordMismatch error on passwordForm when passwords do not match', () => {
      component.passwordForm.patchValue({
        newPassword: 'Password123',
        confirmNewPasswd: 'DifferentPassword'
      });

      expect(component.passwordForm.hasError('passwordMismatch')).toBe(true);
      expect(component.passwordForm.get('confirmNewPasswd')?.hasError('passwordMismatch')).toBeFalsy();
      expect(component.passwordForm.valid).toBe(false);
    });

    it('should be valid when passwords match and meet minLength requirements', () => {
      component.passwordForm.patchValue({
        newPassword: 'Password123',
        confirmNewPasswd: 'Password123'
      });

      expect(component.passwordForm.hasError('passwordMismatch')).toBe(false);
      expect(component.passwordForm.valid).toBe(true);
    });

    it('should preserve required error on confirmNewPasswd when cleared after mismatch', () => {
      component.passwordForm.patchValue({
        newPassword: 'Password123',
        confirmNewPasswd: 'Mismatch'
      });
      expect(component.passwordForm.hasError('passwordMismatch')).toBe(true);

      // User clears the confirmNewPasswd field
      component.passwordForm.patchValue({
        confirmNewPasswd: ''
      });

      expect(component.passwordForm.get('confirmNewPasswd')?.hasError('required')).toBe(true);
      expect(component.passwordForm.get('confirmNewPasswd')?.valid).toBe(false);
      expect(component.passwordForm.valid).toBe(false);
    });
  });
});
