import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { afterEach, expect, it, vi } from 'vitest';
import { AdminInventoryListComponent } from './admin-inventory-list.component';
import { AdminInventoryService } from '../service/inventory.service';
import { ToastService } from '../../../shared/toast/service/toast.service';

afterEach(() => { TestBed.resetTestingModule(); vi.restoreAllMocks(); vi.useRealTimers(); });

it('refreshes inventory without overwriting a pending stock entry and pauses in hidden tabs', () => {
  vi.useFakeTimers();
  const hidden = vi.spyOn(document, 'hidden', 'get').mockReturnValue(false);
  const service = { getInventory: vi.fn(() => of([{ productId: 1, sku: 'whey', availableQty: 10 }])) };
  TestBed.configureTestingModule({ imports: [AdminInventoryListComponent], providers: [
    { provide: AdminInventoryService, useValue: service },
    { provide: ToastService, useValue: {} },
  ] }).overrideComponent(AdminInventoryListComponent, { set: { template: '' } });
  const f = TestBed.createComponent(AdminInventoryListComponent);
  f.detectChanges(); vi.advanceTimersByTime(0);
  f.componentInstance.deltas.at(0).setValue(17);
  service.getInventory.mockReturnValue(of([{ productId: 1, sku: 'whey', availableQty: 8 }]));
  vi.advanceTimersByTime(10000);
  expect(f.componentInstance.items[0].availableQty).toBe(8);
  expect(f.componentInstance.deltas.at(0).value).toBe(17);
  hidden.mockReturnValue(true); document.dispatchEvent(new Event('visibilitychange'));
  const calls = service.getInventory.mock.calls.length;
  vi.advanceTimersByTime(30000);
  expect(service.getInventory).toHaveBeenCalledTimes(calls);
  hidden.mockReturnValue(false); document.dispatchEvent(new Event('visibilitychange'));
  vi.advanceTimersByTime(0);
  expect(service.getInventory).toHaveBeenCalledTimes(calls + 1);
});
