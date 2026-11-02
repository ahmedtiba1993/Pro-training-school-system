import { Routes } from '@angular/router';

export const TEACHER_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('../../layout/teacher-layout/teacher-layout').then((m) => m.TeacherLayout),
    children: [
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./pages/dashboard/dashboard').then((m) => m.TeacherDashboard),
      },
      {
        path: 'profile',
        loadComponent: () =>
          import('./pages/profile/profile').then((m) => m.TeacherProfileComponent),
      },
      {
        path: 'calendar',
        loadComponent: () =>
          import('./pages/calendar/calendar').then((m) => m.TeacherCalendar),
      },
      {
        path: 'security',
        loadComponent: () =>
          import('./pages/security/security').then((m) => m.TeacherSecurity),
      },
      {
        path: 'schedules',
        loadComponent: () =>
          import('./pages/schedules/schedules').then((m) => m.TeacherSchedules),
      },
      {
        path: 'rooms',
        loadComponent: () =>
          import('./pages/rooms/rooms').then((m) => m.TeacherRooms),
      },
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
    ],
  },
];
