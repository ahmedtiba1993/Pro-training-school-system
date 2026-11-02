import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { of } from 'rxjs';
import { Login } from './login';
import { AuthService } from '../../../core/auth/auth.service';

describe('Login', () => {
  let component: Login;
  let fixture: ComponentFixture<Login>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Login],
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
            isAuthenticated: () => false,
            hasValidToken: () => false,
            getUserRole: () => null,
            isForcePasswordChange: () => false,
            clearAuthData: vi.fn(),
            login: vi.fn().mockReturnValue(of({ success: true }))
          }
        }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(Login);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
