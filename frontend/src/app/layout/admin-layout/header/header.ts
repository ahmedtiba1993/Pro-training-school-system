import { Component, computed, inject } from '@angular/core';
import { AuthService } from '../../../core/auth/auth.service';

@Component({
  selector: 'app-header',
  standalone: true,
  templateUrl: './header.html',
})
export class Header {
  public readonly authService = inject(AuthService);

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
}
