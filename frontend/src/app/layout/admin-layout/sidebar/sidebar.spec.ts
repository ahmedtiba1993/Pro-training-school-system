import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';

import { AuthService } from '../../../core/auth/auth.service';
import { NavItem, Sidebar } from './sidebar';

describe('Sidebar', () => {
  let component: Sidebar;
  let fixture: ComponentFixture<Sidebar>;
  const logoutMock = vi.fn();

  beforeEach(async () => {
    logoutMock.mockClear();

    await TestBed.configureTestingModule({
      imports: [Sidebar],
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            logout: logoutMock,
            currentUser: signal({
              firstName: 'Ahmed',
              lastName: 'Benali',
              role: 'ROLE_ADMIN',
            }),
            getUsernameFromToken: () => 'admin',
          },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Sidebar);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should start closed and toggle mobile sidebar state', () => {
    expect(component.isOpen()).toBe(false);

    component.toggleSidebar();
    expect(component.isOpen()).toBe(true);

    component.toggleSidebar();
    expect(component.isOpen()).toBe(false);
  });

  it('should display connected admin name and initial and trigger logout', () => {
    expect(component.displayName()).toBe('Ahmed Benali');
    expect(component.userInitial()).toBe('A');

    const logoutButton = fixture.nativeElement.querySelector(
      'button[aria-label="Déconnexion"]'
    ) as HTMLButtonElement | null;
    expect(logoutButton).toBeTruthy();
    logoutButton?.click();
    expect(logoutMock).toHaveBeenCalledTimes(1);
  });

  it('should filter categories and sub-items on search and reset with clearSearch', () => {
    const initialCount = component.categories.length;
    expect(component.filteredCategories().length).toBe(initialCount);

    // Search matching a specific child item (accent-insensitive)
    component.updateSearch('accelerees');
    fixture.detectChanges();

    const filtered = component.filteredCategories();
    expect(filtered.length).toBe(1);
    expect(filtered[0].id).toBe('pedagogie');
    expect(filtered[0].items.length).toBe(1);
    expect(filtered[0].items[0].id).toBe('promotions');
    expect(filtered[0].items[0].children?.map((c) => c.label)).toEqual(['Accélérées']);
    expect(component.isGroupOpen(filtered[0].items[0])).toBe(true);

    // Search matching a parent group keeps all of its children
    component.updateSearch('Promotions');
    const parentMatch = component.filteredCategories();
    expect(parentMatch[0].items[0].children?.length).toBe(3);

    // Non-matching search shows empty state
    component.updateSearch('inexistant-xyz');
    fixture.detectChanges();
    expect(component.filteredCategories()).toEqual([]);
    expect(fixture.nativeElement.textContent).toContain('Aucun menu trouvé');

    // Clear restores all categories
    component.clearSearch();
    fixture.detectChanges();
    expect(component.searchQuery()).toBe('');
    expect(component.filteredCategories().length).toBe(initialCount);
  });

  it('should toggle dropdown group state with toggleGroup', () => {
    const promotionsItem = component.categories
      .flatMap((c) => c.items)
      .find((i) => i.id === 'promotions') as NavItem;

    expect(component.isGroupOpen(promotionsItem)).toBe(false);

    component.toggleGroup('promotions');
    expect(component.isGroupOpen(promotionsItem)).toBe(true);

    component.toggleGroup('promotions');
    expect(component.isGroupOpen(promotionsItem)).toBe(false);
  });

  it('should automatically open matching group when URL matches a child route', () => {
    const schedulesItem = component.categories
      .flatMap((c) => c.items)
      .find((i) => i.id === 'emplois-du-temps') as NavItem;

    expect(component.isGroupOpen(schedulesItem)).toBe(false);

    component.currentUrl.set('/admin/schedules/teachers');
    component.syncActiveGroupsWithUrl('/admin/schedules/teachers');
    fixture.detectChanges();

    expect(component.isGroupOpen(schedulesItem)).toBe(true);
    expect(component.isGroupActive(schedulesItem)).toBe(true);
  });
});
