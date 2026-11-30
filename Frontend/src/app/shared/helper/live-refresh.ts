import { EMPTY, fromEvent, merge, of, switchMap, timer } from 'rxjs';

/** Poll only visible pages and refresh immediately when the user returns. */
export function liveRefresh(intervalMs = 10_000) {
  return merge(of(null), fromEvent(document, 'visibilitychange')).pipe(
    switchMap(() =>
      document.hidden ? EMPTY : merge(timer(0, intervalMs), fromEvent(window, 'focus')),
    ),
  );
}
