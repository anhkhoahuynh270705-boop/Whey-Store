import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, RouterOutlet, provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { PageTransitionDirective } from './page-transition.directive';

@Component({ template: 'Page content' })
class Page {}
@Component({ imports: [RouterOutlet, PageTransitionDirective], template: '<router-outlet pageTransition />' })
class Host {}

describe('page entrance animation', () => {
  let hidden = false;
  let reduced = false;
  const cancel = vi.fn();
  const animate = vi.fn(() => ({ cancel }));
  const original = Object.getOwnPropertyDescriptor(HTMLElement.prototype, 'animate');
  beforeEach(() => {
    hidden = false; reduced = false;
    animate.mockClear(); cancel.mockClear();
    vi.spyOn(document, 'hidden', 'get').mockImplementation(() => hidden);
    vi.stubGlobal('matchMedia', vi.fn(() => ({ matches: reduced })));
    Object.defineProperty(HTMLElement.prototype, 'animate', { configurable: true, value: animate });
    TestBed.configureTestingModule({ providers: [provideRouter([{ path: 'page', component: Page }])] });
  });
  afterEach(() => {
    TestBed.resetTestingModule(); vi.restoreAllMocks(); vi.unstubAllGlobals();
    if (original) Object.defineProperty(HTMLElement.prototype, 'animate', original);
    else delete (HTMLElement.prototype as Partial<HTMLElement>).animate;
  });
  async function navigate() {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();
    await TestBed.inject(Router).navigateByUrl('/page');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Page content');
    return fixture;
  }
  it('animates visible page content', async () => {
    await navigate();
    expect(animate).toHaveBeenCalledOnce();
  });
  it('completes navigation without animation in a hidden document', async () => {
    hidden = true;
    await navigate();
    expect(animate).not.toHaveBeenCalled();
  });
  it('respects reduced motion', async () => {
    reduced = true;
    await navigate();
    expect(animate).not.toHaveBeenCalled();
  });
  it('cancels an animation when the tab becomes hidden', async () => {
    await navigate();
    hidden = true;
    document.dispatchEvent(new Event('visibilitychange'));
    expect(cancel).toHaveBeenCalledOnce();
  });
  it('does not replay on a query-only navigation', async () => {
    await navigate();
    await TestBed.inject(Router).navigateByUrl('/page?sort=price');
    expect(animate).toHaveBeenCalledOnce();
  });
  it('navigates when the browser has no Web Animations API', async () => {
    delete (HTMLElement.prototype as Partial<HTMLElement>).animate;
    await navigate();
    expect(animate).not.toHaveBeenCalled();
  });
});
