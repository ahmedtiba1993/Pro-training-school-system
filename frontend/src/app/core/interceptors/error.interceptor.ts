import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { from, throwError } from 'rxjs';
import { catchError, switchMap } from 'rxjs/operators';

/**
 * Normalizes HTTP errors across the application.
 * In particular, when a Blob endpoint (e.g. PDF export) fails with a JSON ApiResponse payload,
 * it decodes the Blob into a parsed JSON object so subscribers can inspect `err.error.message` and `err.error.errorCode`.
 */
export const httpErrorInterceptor: HttpInterceptorFn = (req, next) => {
  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      if (
        error instanceof HttpErrorResponse &&
        typeof Blob !== 'undefined' &&
        error.error instanceof Blob &&
        error.error.type.toLowerCase().includes('json')
      ) {
        return from(error.error.text()).pipe(
          switchMap((text) => {
            try {
              const parsed = JSON.parse(text);
              return throwError(
                () =>
                  new HttpErrorResponse({
                    error: parsed,
                    headers: error.headers,
                    status: error.status,
                    statusText: error.statusText,
                    url: error.url ?? undefined
                  })
              );
            } catch {
              return throwError(() => error);
            }
          }),
          catchError((normalizedErr) => throwError(() => normalizedErr))
        );
      }

      return throwError(() => error);
    })
  );
};
