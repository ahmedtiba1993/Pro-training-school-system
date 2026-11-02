import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { filter } from 'rxjs/operators';
import { AuthService } from '../../../core/auth/auth.service';

@Component({
  selector: 'app-student-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.css',
})
export class StudentSidebar {
  private readonly router = inject(Router);
  public readonly authService = inject(AuthService);

  isOpen = signal(false);

  constructor() {
    // Automatically close sidebar on navigation on mobile devices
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
    this.isOpen.update((open) => !open);
  }
}
