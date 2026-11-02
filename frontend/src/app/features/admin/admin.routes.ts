import { Routes } from '@angular/router';

export const ADMIN_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('../../layout/admin-layout/admin-layout').then((m) => m.AdminLayout),
    children: [
      {
        path: 'academic-years',
        loadComponent: () =>
          import('./pages/academic-year/academic-year-list/academic-year-list').then(
            (m) => m.AcademicYearList
          ),
      },
      {
        path: 'academic-years/:id/periods',
        loadComponent: () =>
          import('./pages/academic-year/academic-years-period/academic-years-period').then(
            (m) => m.AcademicYearsPeriod
          ),
      },
      {
        path: 'levels',
        loadComponent: () =>
          import('./pages/speciality/level/level').then((m) => m.Level),
      },
      {
        path: 'specialties',
        loadComponent: () =>
          import('./pages/speciality/specialty/specialty').then((m) => m.Specialty),
      },
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./pages/dashboard/dashboard').then((m) => m.Dashboard),
      },
      {
        path: 'enrollment-documents',
        loadComponent: () =>
          import('./pages/enrollment-document/enrollment-document').then(
            (m) => m.EnrollmentDocumentComponent
          ),
      },
      {
        path: 'enrollments',
        loadComponent: () =>
          import('./pages/enrollment/enrollment-list/enrollment-list').then(
            (m) => m.EnrollmentList
          ),
      },
      {
        path: 'enrollments/new',
        loadComponent: () =>
          import('./pages/enrollment/enrollment-create/enrollment-create').then(
            (m) => m.EnrollmentCreate
          ),
      },
      {
        path: 'enrollments/details/:id',
        loadComponent: () =>
          import('./pages/enrollment/enrollment-detail/enrollment-detail').then(
            (m) => m.EnrollmentDetail
          ),
      },
      {
        path: 'holidays',
        loadComponent: () =>
          import('./pages/academic-year/holiday/holiday').then((m) => m.Holiday),
      },
      {
        path: 'training',
        loadComponent: () =>
          import('./pages/speciality/training/training').then((m) => m.Training),
      },
      {
        path: 'promotions/accelerated',
        loadComponent: () =>
          import('./pages/training-session/accelerated/accelerated').then(
            (m) => m.Accelerated
          ),
      },
      {
        path: 'promotions/continuous',
        loadComponent: () =>
          import('./pages/training-session/continuous/continuous').then(
            (m) => m.Continuous
          ),
      },
      {
        path: 'promotions/accredited',
        loadComponent: () =>
          import('./pages/training-session/accredited/accredited').then(
            (m) => m.Accredited
          ),
      },
      {
        path: 'students',
        loadComponent: () =>
          import('./pages/profile/students/student-list/student-list').then(
            (m) => m.StudentList
          ),
      },
      {
        path: 'students/details/:id',
        loadComponent: () =>
          import('./pages/profile/students/student-detail/student-detail').then(
            (m) => m.StudentDetail
          ),
      },
      {
        path: 'account',
        loadComponent: () =>
          import('./pages/account/account-list/account-list').then(
            (m) => m.AccountList
          ),
      },
      {
        path: 'teacher-specialties',
        loadComponent: () =>
          import('./pages/profile/teacher/teacher-specialties/teacher-specialties').then(
            (m) => m.TeacherSpecialties
          ),
      },
      {
        path: 'teachers',
        loadComponent: () =>
          import('./pages/profile/teacher/teacher-list/teacher-list').then(
            (m) => m.TeacherList
          ),
      },
      {
        path: 'modules',
        loadComponent: () =>
          import('./pages/subjects/subject-list/subject-list').then(
            (m) => m.SubjectList
          ),
      },
      {
        path: 'promotions/accredited/:id/subjects',
        loadComponent: () =>
          import('./pages/training-session/promotion-subject/promotion-subject').then(
            (m) => m.PromotionSubject
          ),
      },
      {
        path: 'promotions/continuous/:id/subjects',
        loadComponent: () =>
          import('./pages/training-session/promotion-subject/promotion-subject').then(
            (m) => m.PromotionSubject
          ),
      },
      {
        path: 'promotions/accelerated/:id/subjects',
        loadComponent: () =>
          import('./pages/training-session/promotion-subject/promotion-subject').then(
            (m) => m.PromotionSubject
          ),
      },
      {
        path: 'class-management',
        loadComponent: () =>
          import('./pages/classmanagement/classmanagement-list/classmanagement-list').then(
            (m) => m.ClassmanagementList
          ),
      },
      {
        path: 'class-management/:id/students',
        loadComponent: () =>
          import('./pages/classmanagement/class-student-list/class-student-list').then(
            (m) => m.ClassStudentList
          ),
      },
      {
        path: 'rooms',
        loadComponent: () => import('./pages/room/room').then((m) => m.Room),
      },
      {
        path: 'execution/course-sessions',
        loadComponent: () =>
          import('./pages/execution/course-session/course-session').then(
            (m) => m.CourseSession
          ),
      },
      {
        path: 'execution/course-sessions/:id/absences',
        loadComponent: () =>
          import('./pages/execution/absence-list/absence-list').then(
            (m) => m.AbsenceList
          ),
      },
      {
        path: 'billing',
        loadComponent: () =>
          import('./pages/billing/financial-contract-list/financial-contract-list').then(
            (m) => m.FinancialContractList
          ),
      },
      {
        path: 'billing/transactions',
        loadComponent: () =>
          import('./pages/billing/payment-transaction-list/payment-transaction-list').then(
            (m) => m.PaymentTransactionList
          ),
      },
      {
        path: 'billing/contracts/:id/transactions',
        loadComponent: () =>
          import('./pages/billing/payment-transaction/payment-transaction').then(
            (m) => m.PaymentTransaction
          ),
      },
      {
        path: 'schedules',
        loadComponent: () =>
          import('./pages/schedule/schedule-list/schedule-list').then(
            (m) => m.ScheduleList
          ),
      },
      {
        path: 'schedules/details/:id',
        loadComponent: () =>
          import('./pages/schedule/schedule-detail/schedule-detail').then(
            (m) => m.ScheduleDetail
          ),
      },
      {
        path: 'schedules/teachers',
        loadComponent: () =>
          import('./pages/schedule/schedule-list-teacher/schedule-list-teacher').then(
            (m) => m.ScheduleListTeacher
          ),
      },
      {
        path: 'time-slots',
        loadComponent: () =>
          import('./pages/schedule/time-slots/time-slots').then(
            (m) => m.TimeSlots
          ),
      },
      {
        path: 'exam-time-slots',
        loadComponent: () =>
          import('./pages/examscheduling/exam-time-slot/exam-time-slot').then(
            (m) => m.ExamTimeSlot
          ),
      },
      {
        path: 'exam-timetables',
        loadComponent: () =>
          import('./pages/examscheduling/exam-timetable/exam-timetable').then(
            (m) => m.ExamTimetable
          ),
      },
      {
        path: 'exam-timetables/:id',
        loadComponent: () =>
          import('./pages/examscheduling/exam-timetable-detail/exam-timetable-detail').then(
            (m) => m.ExamTimetableDetail
          ),
      },
      {
        path: 'grading',
        loadComponent: () =>
          import('./pages/grading/active-promotions/active-promotions').then(
            (m) => m.ActivePromotions
          ),
      },
      {
        path: 'grading/:id/subjects',
        loadComponent: () =>
          import('./pages/grading/promotion-subjects-view/promotion-subjects-view').then(
            (m) => m.PromotionSubjectsView
          ),
      },
      {
        path: 'grades',
        loadComponent: () =>
          import('./pages/grading/grade-entry/grade-entry').then(
            (m) => m.GradeEntry
          ),
      },
      {
        path: 'grades/:id/assessments',
        loadComponent: () =>
          import('./pages/grading/promotion-assessments/promotion-assessments').then(
            (m) => m.PromotionAssessments
          ),
      },
      {
        path: 'grades/:id/assessments/:assessmentId',
        loadComponent: () =>
          import('./pages/grading/assessment-grades/assessment-grades').then(
            (m) => m.AssessmentGrades
          ),
      },
      {
        path: 'grades/assessments/:assessmentId',
        loadComponent: () =>
          import('./pages/grading/assessment-grades/assessment-grades').then(
            (m) => m.AssessmentGrades
          ),
      },
      {
        path: 'grades/:id',
        redirectTo: '/admin/grades/:id/assessments',
        pathMatch: 'full',
      },
      {
        path: 'grading/grades',
        redirectTo: '/admin/grades',
        pathMatch: 'full',
      },
    ],
  },
];
