import { Routes } from '@angular/router';

export const PARENT_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('../../layout/parent-layout/parent-layout').then((m) => m.ParentLayout),
    children: [
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./pages/dashboard/dashboard').then((m) => m.ParentDashboard),
      },
      {
        path: 'calendar',
        loadComponent: () =>
          import('./pages/calendar/calendar').then((m) => m.ParentCalendar),
      },
      {
        path: 'security',
        loadComponent: () =>
          import('./pages/security/security').then((m) => m.ParentSecurity),
      },
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
    ],
  },
];
