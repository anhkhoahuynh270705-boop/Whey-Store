import { AfterViewInit, Directive, ElementRef, OnDestroy, Renderer2, effect, inject } from '@angular/core';
import { IdVisibilityService } from '../service/id-visibility.service';

@Directive({
  selector: '[appTechnicalId]',
  standalone: true,
})
export class TechnicalIdDirective implements AfterViewInit, OnDestroy {
  private readonly visibility = inject(IdVisibilityService);
  private readonly element = inject(ElementRef<HTMLElement>);
  private readonly renderer = inject(Renderer2);
  private observer?: MutationObserver;
  private originalAriaLabel: string | null = null;

  constructor() {
    effect(() => this.refreshMask());
  }

  ngAfterViewInit(): void {
    this.originalAriaLabel = this.element.nativeElement.getAttribute('aria-label');
    this.refreshMask();
    if (typeof MutationObserver !== 'undefined') {
      this.observer = new MutationObserver(() => this.refreshMask());
      this.observer.observe(this.element.nativeElement, { childList: true, characterData: true, subtree: true });
    }
  }

  ngOnDestroy(): void {
    this.observer?.disconnect();
  }

  private refreshMask(): void {
    const host = this.element.nativeElement;
    const isVisible = this.visibility.visible();
    if (isVisible) {
      this.renderer.removeClass(host, 'technical-id-masked');
      this.renderer.removeAttribute(host, 'data-id-mask');
      if (host.getAttribute('aria-label') === 'ID đã ẩn') {
        if (this.originalAriaLabel) this.renderer.setAttribute(host, 'aria-label', this.originalAriaLabel);
        else this.renderer.removeAttribute(host, 'aria-label');
      }
      return;
    }

    const idText = (host.textContent ?? '').trim();
    if (!idText) return;
    this.renderer.setAttribute(host, 'data-id-mask', '*'.repeat(idText.length));
    this.renderer.addClass(host, 'technical-id-masked');
    this.renderer.setAttribute(host, 'aria-label', 'ID đã ẩn');
  }
}
