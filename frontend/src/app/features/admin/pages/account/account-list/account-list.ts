import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe, NgClass } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators
} from '@angular/forms';

import { UserControllerService } from '../../../../../core/api/api/user-controller.service';
import { UserResponse } from '../../../../../core/api/model/user-response';
import { AdminChangePasswordRequest } from '../../../../../core/api/model/admin-change-password-request';
import { PaginationComponent } from '../../../../../shared/components/pagination/pagination';

type ActionType = 'SUSPEND' | 'REACTIVATE' | 'ARCHIVE' | 'VALIDATE';

@Component({
  selector: 'app-account-list',
  standalone: true,
  imports: [NgClass, DatePipe, PaginationComponent, ReactiveFormsModule],
  templateUrl: './account-list.html'
})
export class AccountList implements OnInit {
  private readonly userApiService = inject(UserControllerService);

  // --- STATE (Signals) ---
  users = signal<UserResponse[]>([]);
  isLoading = signal<boolean>(false);
  error = signal<string | null>(null);
  processingUserId = signal<number | null>(null);

  // --- FILTERS (Signals) ---
  searchKeyword = signal<string>('');
  searchRole = signal<string>('');
  searchStatus = signal<string>('');

  // --- PAGINATION (Signals) ---
  currentPage = signal<number>(0);
  pageSize = signal<number>(10);
  totalElements = signal<number>(0);

  // --- MODALS (Signals) ---
  isPasswordModalOpen = signal<boolean>(false);
  isChangingPassword = signal<boolean>(false);
  selectedUserIdForPassword = signal<number | null>(null);
  passwordError = signal<string | null>(null);

  isDetailModalOpen = signal<boolean>(false);
  selectedUserForDetail = signal<UserResponse | null>(null);
  isLoadingDetail = signal<boolean>(false);

  confirmModal = signal<{ isOpen: boolean; type: ActionType | null; userId: number | null }>({
    isOpen: false,
    type: null,
    userId: null
  });

  // --- CONTEXT MENU (Signals) ---
  activeMenuUserId = signal<number | null>(null);
  menuPosition = signal<{ top: number; right: number } | null>(null);
  readonly activeUser = computed(() => {
    const id = this.activeMenuUserId();
    return id ? this.users().find(u => u.id === id) ?? null : null;
  });

  // --- FORM ---
  passwordForm = new FormGroup(
    {
      newPassword: new FormControl('', [Validators.required, Validators.minLength(6)]),
      confirmNewPasswd: new FormControl('', [Validators.required])
    },
    { validators: this.passwordMatchValidator }
  );

  ngOnInit(): void {
    this.loadUsers();
  }

  // --- FILTER METHODS ---
  updateKeyword(event: Event): void {
    this.searchKeyword.set((event.target as HTMLInputElement).value);
  }

  updateRole(event: Event): void {
    this.searchRole.set((event.target as HTMLSelectElement).value);
  }

  updateStatus(event: Event): void {
    this.searchStatus.set((event.target as HTMLSelectElement).value);
  }

  onSearch(): void {
    this.currentPage.set(0);
    this.loadUsers();
  }

  loadUsers(): void {
    this.isLoading.set(true);
    this.error.set(null);

    const kw = this.searchKeyword().trim() || undefined;
    const role = (this.searchRole() || undefined) as
      | 'ROLE_ADMIN'
      | 'ROLE_TEACHER'
      | 'ROLE_STUDENT'
      | 'ROLE_PARENT'
      | undefined;
    const status = (this.searchStatus() || undefined) as
      | 'PENDING'
      | 'ACTIVE'
      | 'SUSPENDED'
      | 'ARCHIVED'
      | undefined;

    this.userApiService
      .getAllUsersPaged(kw, role, status, this.currentPage(), this.pageSize())
      .subscribe({
        next: response => {
          this.users.set(response.data?.content ?? []);
          this.totalElements.set(response.data?.totalElements ?? 0);
          this.isLoading.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.error.set(err.error?.message || 'Erreur lors du chargement des utilisateurs');
          this.isLoading.set(false);
        }
      });
  }

  onPageChange(newPage: number): void {
    this.currentPage.set(newPage);
    this.loadUsers();
  }

  // --- MENU ACTIONS ---
  toggleMenu(userId: number, event?: Event): void {
    if (event) {
      event.stopPropagation();
    }
    if (this.activeMenuUserId() === userId) {
      this.closeMenu();
      return;
    }
    if (event) {
      const button = (event.currentTarget || event.target) as HTMLElement;
      const rect = button.getBoundingClientRect();
      const menuHeight = 110;
      const spaceBelow = window.innerHeight - rect.bottom;

      const top = spaceBelow < menuHeight
        ? Math.max(10, rect.top - menuHeight - 4)
        : rect.bottom + 4;
      const right = Math.max(10, window.innerWidth - rect.right);

      this.menuPosition.set({ top, right });
    }
    this.activeMenuUserId.set(userId);
  }

  closeMenu(): void {
    this.activeMenuUserId.set(null);
    this.menuPosition.set(null);
  }

  // --- STATUS ACTIONS ---
  openConfirmModal(type: ActionType, userId: number): void {
    this.closeMenu();
    this.confirmModal.set({ isOpen: true, type, userId });
  }

  closeConfirmModal(): void {
    this.confirmModal.set({ isOpen: false, type: null, userId: null });
  }

  executeConfirmAction(): void {
    const { type, userId } = this.confirmModal();
    if (!userId || !type) return;
    this.closeConfirmModal();
    if (type === 'SUSPEND') this.suspendAccount(userId);
    if (type === 'REACTIVATE' || type === 'VALIDATE') this.reactivateAccount(userId);
    if (type === 'ARCHIVE') this.archiveAccount(userId);
  }

  private suspendAccount(id: number): void {
    this.processingUserId.set(id);
    this.error.set(null);

    this.userApiService.suspendUser(id).subscribe({
      next: () => {
        this.processingUserId.set(null);
        this.loadUsers();
      },
      error: (err: HttpErrorResponse) => {
        this.error.set(err.error?.message || 'Erreur lors de la suspension');
        this.processingUserId.set(null);
      }
    });
  }

  private reactivateAccount(id: number): void {
    this.processingUserId.set(id);
    this.error.set(null);

    this.userApiService.activateUser(id).subscribe({
      next: () => {
        this.processingUserId.set(null);
        this.loadUsers();
      },
      error: (err: HttpErrorResponse) => {
        this.error.set(err.error?.message || "Erreur lors de l'activation");
        this.processingUserId.set(null);
      }
    });
  }

  private archiveAccount(id: number): void {
    this.processingUserId.set(id);
    this.error.set(null);

    this.userApiService.archiveUser(id).subscribe({
      next: () => {
        this.processingUserId.set(null);
        this.loadUsers();
      },
      error: (err: HttpErrorResponse) => {
        this.error.set(err.error?.message || "Erreur lors de l'archivage");
        this.processingUserId.set(null);
      }
    });
  }

  // --- USER DETAIL ACTIONS ---
  openDetailModal(user: UserResponse): void {
    this.closeMenu();
    this.selectedUserForDetail.set(user);
    this.isDetailModalOpen.set(true);

    if (user.id) {
      this.isLoadingDetail.set(true);
      this.userApiService.getUserById(user.id).subscribe({
        next: response => {
          if (response.data) {
            this.selectedUserForDetail.set(response.data);
          }
          this.isLoadingDetail.set(false);
        },
        error: () => {
          this.isLoadingDetail.set(false);
        }
      });
    }
  }

  closeDetailModal(): void {
    this.isDetailModalOpen.set(false);
    this.selectedUserForDetail.set(null);
    this.isLoadingDetail.set(false);
  }

  // --- PASSWORD ACTIONS ---
  openPasswordModal(userId: number): void {
    this.closeMenu();
    this.selectedUserIdForPassword.set(userId);
    this.passwordForm.reset();
    this.passwordError.set(null);
    this.isPasswordModalOpen.set(true);
  }

  closePasswordModal(): void {
    this.isPasswordModalOpen.set(false);
    this.selectedUserIdForPassword.set(null);
    this.passwordForm.reset();
  }

  submitPasswordChange(): void {
    if (this.passwordForm.invalid || !this.selectedUserIdForPassword()) {
      this.passwordForm.markAllAsTouched();
      return;
    }
    this.isChangingPassword.set(true);
    this.passwordError.set(null);

    const userId = this.selectedUserIdForPassword()!;
    const request: AdminChangePasswordRequest = {
      newPassword: this.passwordForm.value.newPassword!,
      confirmNewPassword: this.passwordForm.value.confirmNewPasswd!
    };

    this.userApiService.resetPassword(userId, request).subscribe({
      next: () => {
        this.isChangingPassword.set(false);
        this.closePasswordModal();
        this.loadUsers();
      },
      error: (err: HttpErrorResponse) => {
        this.passwordError.set(err.error?.message || 'Erreur lors du changement de mot de passe');
        this.isChangingPassword.set(false);
      }
    });
  }

  private passwordMatchValidator(form: AbstractControl): ValidationErrors | null {
    const password = form.get('newPassword')?.value;
    const confirm = form.get('confirmNewPasswd')?.value;
    if (password && confirm && password !== confirm) {
      return { passwordMismatch: true };
    }
    return null;
  }

  // --- UI HELPERS ---
  getInitials(user: UserResponse): string {
    if (user.firstName && user.lastName) {
      return (user.firstName.charAt(0) + user.lastName.charAt(0)).toUpperCase();
    }
    if (user.username) {
      return user.username.substring(0, 2).toUpperCase();
    }
    return '??';
  }

  getFullName(user: UserResponse): string {
    if (user.firstName && user.lastName) {
      return `${user.firstName.charAt(0).toUpperCase() +
        user.firstName.slice(1).toLowerCase()} ${user.lastName.toUpperCase()}`;
    }
    return user.username || 'Inconnu';
  }

  getRoleFormat(role?: string): { label: string; class: string } {
    switch (role) {
      case 'ROLE_ADMIN':
      case 'ADMIN':
        return {
          label: 'Administrateur',
          class: 'bg-purple-50 text-purple-700 border-purple-200'
        };
      case 'ROLE_TEACHER':
      case 'ROLE_PROFESSOR':
      case 'PROFESSOR':
      case 'TEACHER':
        return {
          label: 'Professeur',
          class: 'bg-blue-50 text-blue-700 border-blue-200'
        };
      case 'ROLE_STUDENT':
      case 'STUDENT':
        return {
          label: 'Étudiant',
          class: 'bg-emerald-50 text-emerald-700 border-emerald-200'
        };
      case 'ROLE_PARENT':
      case 'PARENT':
        return {
          label: 'Parent',
          class: 'bg-orange-50 text-orange-700 border-orange-200'
        };
      default:
        return {
          label: role ? role.replace('ROLE_', '') : 'Inconnu',
          class: 'bg-slate-100 text-slate-700 border-slate-200'
        };
    }
  }

  getStatusFormat(status?: string): { label: string; class: string } {
    switch (status) {
      case 'ACTIVE':
        return { label: 'Actif', class: 'bg-emerald-50 text-emerald-700 border-emerald-100' };
      case 'PENDING':
        return { label: 'En attente', class: 'bg-amber-50 text-amber-700 border-amber-100' };
      case 'SUSPENDED':
        return { label: 'Suspendu', class: 'bg-red-50 text-red-700 border-red-100' };
      case 'ARCHIVED':
        return { label: 'Archivé', class: 'bg-slate-100 text-slate-600 border-slate-200' };
      default:
        return { label: status || 'Inconnu', class: 'bg-gray-100 text-gray-700 border-gray-200' };
    }
  }
}
