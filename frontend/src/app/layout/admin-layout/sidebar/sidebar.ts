import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { filter } from 'rxjs/operators';
import { AuthService } from '../../../core/auth/auth.service';

export type NavIconId =
  | 'dashboard'
  | 'user-add'
  | 'folder'
  | 'students'
  | 'doc-rules'
  | 'catalog'
  | 'levels'
  | 'specialties'
  | 'training'
  | 'modules'
  | 'promotions'
  | 'classes'
  | 'calendar'
  | 'schedules'
  | 'rooms'
  | 'sessions'
  | 'exam-calendar'
  | 'exam-slots'
  | 'grading-config'
  | 'grades'
  | 'teachers'
  | 'billing'
  | 'iam';

export interface NavChildItem {
  label: string;
  route: string;
  exact?: boolean;
}

export interface NavItem {
  id: string;
  label: string;
  icon: NavIconId;
  route?: string;
  exact?: boolean;
  badge?: string;
  children?: NavChildItem[];
}

export interface NavCategory {
  id: string;
  title: string;
  items: NavItem[];
}

const ADMIN_NAV_CATEGORIES: NavCategory[] = [
  {
    id: 'scolarite',
    title: 'Scolarité & Admissions',
    items: [
      {
        id: 'enrollments',
        label: "Dossiers d'inscription",
        icon: 'folder',
        route: '/admin/enrollments',
        exact: true,
      },
      {
        id: 'students',
        label: 'Apprentis & Étudiants',
        icon: 'students',
        route: '/admin/students',
      },
      {
        id: 'enrollment-documents',
        label: 'Pièces à fournir (Règles)',
        icon: 'doc-rules',
        route: '/admin/enrollment-documents',
      },
    ],
  },
  {
    id: 'pedagogie',
    title: 'Catalogue & Ingénierie',
    items: [
      {
        id: 'referentiel',
        label: 'Référentiel Pédagogique',
        icon: 'catalog',
        children: [
          { label: "Niveaux d'études", route: '/admin/levels' },
          { label: 'Spécialités', route: '/admin/specialties' },
          { label: 'Formations (Catalogue)', route: '/admin/training' },
          { label: 'Matières & Modules', route: '/admin/modules' },
        ],
      },
      {
        id: 'promotions',
        label: 'Promotions (Sessions)',
        icon: 'promotions',
        children: [
          { label: 'Homologuées', route: '/admin/promotions/accredited' },
          { label: 'Continues', route: '/admin/promotions/continuous' },
          { label: 'Accélérées', route: '/admin/promotions/accelerated' },
        ],
      },
      {
        id: 'class-management',
        label: 'Groupes & Classes',
        icon: 'classes',
        route: '/admin/class-management',
      },
    ],
  },
  {
    id: 'planification',
    title: 'Planification & Cours',
    items: [
      {
        id: 'calendrier-academique',
        label: 'Calendrier Académique',
        icon: 'calendar',
        children: [
          { label: 'Années Scolaires', route: '/admin/academic-years' },
          { label: 'Vacances & Jours Fériés', route: '/admin/holidays' },
        ],
      },
      {
        id: 'emplois-du-temps',
        label: 'Emplois du Temps & Salles',
        icon: 'schedules',
        children: [
          { label: 'Planning des Classes', route: '/admin/schedules', exact: true },
          { label: 'Planning Enseignants', route: '/admin/schedules/teachers' },
          { label: 'Créneaux Horaires', route: '/admin/time-slots' },
          { label: 'Espaces & Salles', route: '/admin/rooms' },
        ],
      },
      {
        id: 'course-sessions',
        label: 'Séances & Absences',
        icon: 'sessions',
        route: '/admin/execution/course-sessions',
      },
    ],
  },
  {
    id: 'examens-evaluations',
    title: 'Examens & Évaluations',
    items: [
      {
        id: 'exam-timetables',
        label: "Calendriers d'Examens",
        icon: 'exam-calendar',
        route: '/admin/exam-timetables',
      },
      {
        id: 'exam-time-slots',
        label: "Créneaux d'Examens",
        icon: 'exam-slots',
        route: '/admin/exam-time-slots',
      },
      {
        id: 'grading',
        label: 'Configuration des Épreuves',
        icon: 'grading-config',
        route: '/admin/grading',
      },
      {
        id: 'grades',
        label: 'Saisie & Consultation Notes',
        icon: 'grades',
        route: '/admin/grades',
      },
    ],
  },
  {
    id: 'rh-finances',
    title: 'Enseignants & Finances',
    items: [
      {
        id: 'corps-enseignant',
        label: 'Corps Enseignant',
        icon: 'teachers',
        children: [
          { label: 'Liste des Enseignants', route: '/admin/teachers' },
          { label: 'Spécialités Enseignants', route: '/admin/teacher-specialties' },
        ],
      },
      {
        id: 'facturation',
        label: 'Facturation & Règlements',
        icon: 'billing',
        children: [
          { label: 'Contrats Financiers', route: '/admin/billing', exact: true },
          { label: 'Transactions & Paiements', route: '/admin/billing/transactions' },
        ],
      },
    ],
  },
  {
    id: 'administration',
    title: 'Administration Système',
    items: [
      {
        id: 'account',
        label: 'Comptes & Accès (IAM)',
        icon: 'iam',
        route: '/admin/account',
      },
    ],
  },
];

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './sidebar.html',
})
export class Sidebar {
  private readonly router = inject(Router);
  public readonly authService = inject(AuthService);

  readonly categories: NavCategory[] = ADMIN_NAV_CATEGORIES;

  // Mobile sidebar state
  readonly isOpen = signal<boolean>(false);

  // Quick search filter
  readonly searchQuery = signal<string>('');

  // Reactive current URL & expanded dropdown groups
  readonly currentUrl = signal<string>(this.router.url);
  readonly openGroups = signal<Record<string, boolean>>({});

  readonly displayName = computed<string>(() => {
    const user = this.authService.currentUser?.() as
      | { firstName?: string; lastName?: string; username?: string }
      | null
      | undefined;

    if (user?.firstName || user?.lastName) {
      return `${user.firstName ?? ''} ${user.lastName ?? ''}`.trim();
    }
    if (user?.username) {
      return user.username;
    }
    return this.authService.getUsernameFromToken?.() || 'Admin Principal';
  });

  readonly userInitial = computed<string>(() => {
    const name = this.displayName().trim();
    return name.length > 0 ? name.charAt(0).toUpperCase() : 'A';
  });

  private readonly normalizedQuery = computed<string>(() =>
    this.normalizeText(this.searchQuery())
  );

  readonly showDashboardQuickLink = computed<boolean>(() => {
    const query = this.normalizedQuery();
    if (!query) {
      return true;
    }
    return (
      this.normalizeText('Tableau de bord').includes(query) ||
      this.normalizeText('Dashboard').includes(query)
    );
  });

  readonly showNewEnrollmentQuickLink = computed<boolean>(() => {
    const query = this.normalizedQuery();
    if (!query) {
      return true;
    }
    return this.normalizeText('Nouvelle Inscription').includes(query);
  });

  readonly filteredCategories = computed<NavCategory[]>(() => {
    const query = this.normalizedQuery();
    if (!query) {
      return this.categories;
    }

    const matchedCategories: NavCategory[] = [];

    for (const category of this.categories) {
      if (this.normalizeText(category.title).includes(query)) {
        matchedCategories.push(category);
        continue;
      }

      const matchedItems: NavItem[] = [];
      for (const item of category.items) {
        if (this.normalizeText(item.label).includes(query)) {
          matchedItems.push(item);
          continue;
        }

        if (item.children?.length) {
          const matchedChildren = item.children.filter((child) =>
            this.normalizeText(child.label).includes(query)
          );
          if (matchedChildren.length > 0) {
            matchedItems.push({ ...item, children: matchedChildren });
          }
        }
      }

      if (matchedItems.length > 0) {
        matchedCategories.push({ ...category, items: matchedItems });
      }
    }

    return matchedCategories;
  });

  constructor() {
    this.syncActiveGroupsWithUrl(this.router.url);

    this.router.events
      .pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
        takeUntilDestroyed()
      )
      .subscribe((event) => {
        const nextUrl = event.urlAfterRedirects || event.url;
        this.currentUrl.set(nextUrl);
        this.syncActiveGroupsWithUrl(nextUrl);
        this.isOpen.set(false);
      });
  }

  toggleSidebar(): void {
    this.isOpen.update((open) => !open);
  }

  updateSearch(value: string): void {
    this.searchQuery.set(value);
  }

  clearSearch(): void {
    this.searchQuery.set('');
  }

  toggleGroup(groupId: string): void {
    this.openGroups.update((groups) => ({
      ...groups,
      [groupId]: !groups[groupId],
    }));
  }

  isGroupOpen(item: NavItem): boolean {
    if (this.searchQuery().trim().length > 0) {
      return true;
    }
    return !!this.openGroups()[item.id];
  }

  isGroupActive(item: NavItem): boolean {
    return this.doesUrlMatchItem(this.currentUrl(), item);
  }

  syncActiveGroupsWithUrl(url: string): void {
    const matchingGroupIds = this.categories
      .flatMap((category) => category.items)
      .filter((item) => item.children?.length && this.doesUrlMatchItem(url, item))
      .map((item) => item.id);

    if (matchingGroupIds.length === 0) {
      return;
    }

    this.openGroups.update((current) => {
      const next = { ...current };
      for (const id of matchingGroupIds) {
        next[id] = true;
      }
      return next;
    });
  }

  private doesUrlMatchItem(url: string, item: NavItem): boolean {
    if (!item.children?.length) {
      return false;
    }
    const cleanPath = url.split('?')[0].split('#')[0];
    return item.children.some(
      (child) => cleanPath === child.route || cleanPath.startsWith(`${child.route}/`)
    );
  }

  private normalizeText(value: string): string {
    return value
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase()
      .trim();
  }
}
