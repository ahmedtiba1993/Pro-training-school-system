import { Routes } from '@angular/router';

export const STUDENT_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('../../layout/student-layout/student-layout').then((m) => m.StudentLayout),
    children: [
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./pages/dashboard/dashboard').then((m) => m.StudentDashboard),
      },
      {
        path: 'profile',
        loadComponent: () =>
          import('./pages/profile/profile').then((m) => m.StudentProfileComponent),
      },
      {
        path: 'calendar',
        loadComponent: () =>
          import('./pages/calendar/calendar').then((m) => m.StudentCalendar),
      },
      {
        path: 'security',
        loadComponent: () =>
          import('./pages/security/security').then((m) => m.StudentSecurity),
      },
      {
        path: 'enrollments',
        loadComponent: () =>
          import('./pages/enrollments/enrollments').then((m) => m.StudentEnrollments),
      },
      {
        path: 'enrollments/:id',
        loadComponent: () =>
          import('./pages/enrollments/detail/detail').then(
            (m) => m.StudentEnrollmentDetail
          ),
      },
      {
        path: 'schedules',
        loadComponent: () =>
          import('./pages/schedules/schedules').then((m) => m.StudentSchedules),
      },
      {
        path: 'schedules/:id',
        loadComponent: () =>
          import('./pages/schedules/detail/detail').then((m) => m.StudentScheduleDetail),
      },
      {
        path: 'attendance',
        loadComponent: () =>
          import('./pages/attendance/attendance').then(
            (m) => m.StudentAttendanceComponent
          ),
      },
      {
        path: 'contracts',
        loadComponent: () =>
          import('./pages/contracts/contracts').then((m) => m.StudentContractsComponent),
      },
      {
        path: 'contracts/:id/transactions',
        loadComponent: () =>
          import('./pages/contracts/transactions/transactions').then(
            (m) => m.StudentContractTransactionsComponent
          ),
      },
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
    ],
  },
];
