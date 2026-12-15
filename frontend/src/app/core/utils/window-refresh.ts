import { DestroyRef, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter, fromEvent, merge, throttleTime } from 'rxjs';
import { AuthService } from '../services/auth.service';

/**
 * Registers an automatic refresh callback when the browser tab regains focus or becomes visible,
 * keeping displayed balances synchronized across multiple open tabs/windows.
 */
export function registerWindowReturnRefresh(onReturn: () => void): void {
  const destroyRef = inject(DestroyRef);
  const auth = inject(AuthService);

  merge(
    fromEvent(window, 'focus'),
    fromEvent(document, 'visibilitychange').pipe(filter(() => document.visibilityState === 'visible'))
  )
    .pipe(throttleTime(500), takeUntilDestroyed(destroyRef))
    .subscribe(() => {
      if (auth.hasValidSession()) {
        onReturn();
      } else {
        auth.logout(true);
      }
    });
}
