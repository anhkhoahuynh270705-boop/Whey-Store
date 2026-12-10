import { DOCUMENT, DestroyRef, inject, signal } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';

/** Drawer on phones/tablets, collapsible navigation on desktop. */
export function responsiveNavigation() {
  const document = inject(DOCUMENT);
  const destroyRef = inject(DestroyRef);
  const media = document.defaultView?.matchMedia('(max-width: 1024px)');
  const compact = signal(media?.matches ?? false);
  const open = signal(!compact());
  const focus = (selector: string) => document.defaultView?.requestAnimationFrame(() =>
    document.querySelector<HTMLElement>(selector)?.focus());
  const close = () => {
    if (!compact() || !open()) return;
    open.set(false);
    focus('[data-sidebar-toggle]');
  };
  const toggle = () => {
    open.update(value => !value);
    if (compact()) focus(open() ? '#portal-navigation a' : '[data-sidebar-toggle]');
  };
  const resize = () => {
    compact.set(media?.matches ?? false);
    open.set(!compact());
  };
  const keydown = (event: KeyboardEvent) => {
    if (!compact() || !open()) return;
    if (event.key === 'Escape') { event.preventDefault(); close(); }
    if (event.key !== 'Tab') return;
    const items = Array.from(document.querySelectorAll<HTMLElement>(
      '#portal-navigation a[href], #portal-navigation button:not([disabled])',
    )).filter(item => item.getClientRects().length > 0);
    const first = items[0], last = items.at(-1);
    if (!first || !last) return;
    if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
    else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
  };
  media?.addEventListener('change', resize);
  document.addEventListener('keydown', keydown);
  inject(Router).events.pipe(filter(event => event instanceof NavigationEnd), takeUntilDestroyed(destroyRef)).subscribe(close);
  destroyRef.onDestroy(() => {
    media?.removeEventListener('change', resize);
    document.removeEventListener('keydown', keydown);
  });
  return { compact, open, toggle, close };
}
