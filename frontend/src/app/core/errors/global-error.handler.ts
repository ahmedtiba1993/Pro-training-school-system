import { HttpErrorResponse } from '@angular/common/http';
import { ErrorHandler, Injectable, Injector, inject } from '@angular/core';
import { ToastService } from '../services/toast.service';

const CHUNK_RELOAD_STORAGE_KEY = 'pts-chunk-reload-attempted';

@Injectable()
export class GlobalErrorHandler implements ErrorHandler {
  private readonly injector = inject(Injector);

  handleError(error: unknown): void {
    const unwrappedError = this.unwrapError(error);

    // HTTP errors are already handled by HTTP interceptors and subscribers
    if (unwrappedError instanceof HttpErrorResponse) {
      return;
    }

    const message =
      unwrappedError instanceof Error ? unwrappedError.message : String(unwrappedError ?? '');

    if (this.isChunkLoadError(message)) {
      this.handleChunkLoadError();
      return;
    }

    console.error('[PTS GlobalErrorHandler]', error);

    try {
      const toastService = this.injector.get(ToastService, null);
      toastService?.error("Une erreur inattendue s'est produite dans l'application.");
    } catch {
      // Prevent secondary errors if injector is already destroyed
    }
  }

  private unwrapError(error: unknown): unknown {
    if (error && typeof error === 'object' && 'rejection' in error) {
      return (error as { rejection: unknown }).rejection;
    }
    return error;
  }

  private isChunkLoadError(message: string): boolean {
    return /Failed to fetch dynamically imported module|Loading chunk [\w-]+ failed|Importing a module script failed/i.test(
      message
    );
  }

  private handleChunkLoadError(): void {
    if (typeof window === 'undefined' || typeof sessionStorage === 'undefined') {
      return;
    }
    try {
      const alreadyReloaded = sessionStorage.getItem(CHUNK_RELOAD_STORAGE_KEY);
      if (!alreadyReloaded) {
        sessionStorage.setItem(CHUNK_RELOAD_STORAGE_KEY, 'true');
        window.location.reload();
        return;
      }
      sessionStorage.removeItem(CHUNK_RELOAD_STORAGE_KEY);
    } catch {
      // Ignore storage errors
    }
  }
}
