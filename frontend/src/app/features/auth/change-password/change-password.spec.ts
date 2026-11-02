import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { ChangePassword } from './change-password';
import { AuthService } from '../../../core/auth/auth.service';
import { ToastService } from '../../../shared/services/toast.service';
import { of } from 'rxjs';

describe('ChangePassword', () => {
  let component: ChangePassword;
  let fixture: ComponentFixture<ChangePassword>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ChangePassword],
      providers: [
        {
          provide: Router,
          useValue: {
            navigate: vi.fn()
          }
        },
        {
          provide: AuthService,
          useValue: {
            changePasswordFirstLogin: () => of({}),
            logout: () => {},
            isAuthenticated: () => true,
            hasValidToken: () => true,
            isForcePasswordChange: () => true,
            getUserRole: () => 'ROLE_STUDENT',
            clearAuthData: () => {}
          }
        },
        {
          provide: ToastService,
          useValue: {
            success: () => {},
            error: () => {}
          }
        }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(ChangePassword);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
