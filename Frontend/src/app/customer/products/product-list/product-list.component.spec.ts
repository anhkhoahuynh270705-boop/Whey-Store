import { TestBed } from '@angular/core/testing';
import { Observable, of, Subject } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ProductListComponent } from './product-list.component';
import { ProductsService } from '../service/products.service';
import { CartService } from '../../cart/service/cart.service';
import { ToastService } from '../../../shared/toast/service/toast.service';

describe('Product search requests', () => {
  const empty = { content: [], page: 0, size: 12, totalElements: 0, totalPages: 0, last: true };
  let responses: Subject<typeof empty>[];
  let cancelled: number[];
  let service: { getProducts: ReturnType<typeof vi.fn>; getCategories: ReturnType<typeof vi.fn>; getBrands: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    vi.useFakeTimers();
    responses = [];
    cancelled = [];
    service = {
      getCategories: vi.fn(() => of([])), getBrands: vi.fn(() => of([])),
      getProducts: vi.fn(() => new Observable<typeof empty>(subscriber => {
        const id = responses.length;
        const response = new Subject<typeof empty>();
        responses.push(response);
        const sub = response.subscribe(subscriber);
        return () => { cancelled.push(id); sub.unsubscribe(); };
      })),
    };
    TestBed.configureTestingModule({ imports: [ProductListComponent], providers: [
      { provide: ProductsService, useValue: service },
      { provide: CartService, useValue: {} },
      { provide: ToastService, useValue: {} },
    ] }).overrideComponent(ProductListComponent, { set: { template: '' } });
  });
  afterEach(() => { TestBed.resetTestingModule(); vi.useRealTimers(); });

  it('debounces typing and immediately cancels an older request', () => {
    const fixture = TestBed.createComponent(ProductListComponent);
    fixture.detectChanges();
    vi.advanceTimersByTime(0);
    expect(service.getProducts).toHaveBeenCalledTimes(1);
    fixture.componentInstance.filterForm.patchValue({ search: 'w' });
    expect(cancelled).toContain(0);
    vi.advanceTimersByTime(150);
    fixture.componentInstance.filterForm.patchValue({ search: 'whey' });
    vi.advanceTimersByTime(299);
    expect(service.getProducts).toHaveBeenCalledTimes(1);
    vi.advanceTimersByTime(1);
    expect(service.getProducts).toHaveBeenCalledTimes(2);
    expect(service.getProducts.mock.lastCall?.[0]).toMatchObject({ search: 'whey', page: 0, sort: '' });
    responses[0].next({ ...empty, totalElements: 99 });
    responses[1].next({ ...empty, totalElements: 2 });
    expect(fixture.componentInstance.products?.totalElements).toBe(2);
  });

  it('recovers after an error and unsubscribes when destroyed', () => {
    const fixture = TestBed.createComponent(ProductListComponent);
    fixture.detectChanges();
    vi.advanceTimersByTime(0);
    responses[0].error(new Error('offline'));
    expect(fixture.componentInstance.loading).toBe(false);
    fixture.componentInstance.goToPage(1);
    vi.advanceTimersByTime(0);
    expect(service.getProducts).toHaveBeenCalledTimes(2);
    fixture.destroy();
    expect(cancelled).toContain(1);
  });
});
