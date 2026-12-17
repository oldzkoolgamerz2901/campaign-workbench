import { HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom, Observable } from 'rxjs';

// Retry the exact reviewed command once. A second conflict requires a new decision.
export async function confirmCardChange<T>(
  send: (confirmation?: string) => Observable<T>,
  current: () => boolean,
): Promise<{ value: T } | null> {
  try {
    return { value: await firstValueFrom(send()) };
  } catch (error) {
    if (
      !(error instanceof HttpErrorResponse) ||
      error.status !== 409 ||
      error.error?.code !== 'preparation.confirm-change' ||
      !error.error.confirmation
    )
      throw error;
    if (!current() || !window.confirm(error.error.detail) || !current()) return null;
    return { value: await firstValueFrom(send(error.error.confirmation)) };
  }
}
