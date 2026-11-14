import {Component, inject, signal} from '@angular/core';
import {takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {NavigationEnd, Router, RouterLink, RouterLinkActive} from '@angular/router';
import {filter} from 'rxjs/operators';
import {AuthService} from '../../../core/auth/auth.service';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './sidebar.html'
})
export class Sidebar {
  private router = inject(Router);
  public authService = inject(AuthService);

  // Mobile sidebar state
  isOpen = signal<boolean>(false);

  // Menu states
  isAnneeScolaireOpen = signal<boolean>(false);
  isPromotionsMenuOpen = signal<boolean>(false);
  isSpecialtiesMenuOpen = signal<boolean>(false);

  // Professors menu state
  isProfessorsMenuOpen = signal<boolean>(false);

  constructor() {
    this.router.events
      .pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
        takeUntilDestroyed()
      )
      .subscribe(() => {
        this.isOpen.set(false);
      });
  }

  toggleSidebar(): void {
    this.isOpen.update(open => !open);
  }

  togglePromotions(): void {
    this.isPromotionsMenuOpen.update(state => !state);
  }

  toggleSpecialties(): void {
    this.isSpecialtiesMenuOpen.update(state => !state);
  }

  toggleAnneeScolaire(): void {
    this.isAnneeScolaireOpen.update(state => !state);
  }

  // Toggle professors menu
  toggleProfessors(): void {
    this.isProfessorsMenuOpen.update(state => !state);
  }
}
