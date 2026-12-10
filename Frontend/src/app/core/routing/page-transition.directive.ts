import { DOCUMENT, DestroyRef, Directive, ElementRef, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

/** Animate route content without the document snapshot lifecycle of View Transitions. */
@Directive({ selector: 'router-outlet[pageTransition]', standalone: true })
export class PageTransitionDirective {
  private readonly document = inject(DOCUMENT);
  private readonly anchor = inject<ElementRef<HTMLElement>>(ElementRef);
  private animation?: Animation;

  constructor() {
    const destroyRef = inject(DestroyRef);
    const outlet = inject(RouterOutlet);
    outlet.activateEvents.pipe(takeUntilDestroyed(destroyRef)).subscribe(() => this.enter());
    outlet.deactivateEvents.pipe(takeUntilDestroyed(destroyRef)).subscribe(() => this.stop());
    const visibility = () => { if (this.document.hidden) this.stop(); };
    this.document.addEventListener('visibilitychange', visibility);
    destroyRef.onDestroy(() => {
      this.stop();
      this.document.removeEventListener('visibilitychange', visibility);
    });
  }

  private enter(): void {
    this.stop();
    const window = this.document.defaultView;
    const page = this.anchor.nativeElement.nextElementSibling as HTMLElement | null;
    if (!window || this.document.hidden || !page?.animate
        || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const styles = window.getComputedStyle(this.document.documentElement);
    const duration = Number.parseFloat(styles.getPropertyValue('--page-transition-duration')) || 220;
    const easing = styles.getPropertyValue('--page-transition-easing').trim() || 'ease-out';
    this.animation = page.animate([
      { opacity: 0, transform: 'translateY(8px)' },
      { opacity: 1, transform: 'translateY(0)' },
    ], { duration, easing });
  }

  private stop(): void {
    this.animation?.cancel();
    this.animation = undefined;
  }
}
