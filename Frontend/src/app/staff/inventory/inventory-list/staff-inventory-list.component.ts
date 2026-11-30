import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { liveRefresh } from '../../../shared/helper/live-refresh';
import { Subject, merge, switchMap, catchError, of } from 'rxjs';
import { TechnicalIdDirective } from '../../../shared/sensitive/id-visibility/technical-id.directive';
import { Component, ChangeDetectorRef, DestroyRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormControl } from '@angular/forms';
import { InventoryItem } from '../model/inventory.model';
import { StaffInventoryService } from '../service/inventory.service';

@Component({
  selector: 'app-staff-inventory-list',
  standalone: true,
  imports: [TechnicalIdDirective, CommonModule, ReactiveFormsModule],
  templateUrl: './staff-inventory-list.component.html',
  styleUrl: './staff-inventory-list.component.scss',
})
export class StaffInventoryListComponent implements OnInit {
  items: InventoryItem[] = [];
  loading = true;
  private destroyRef = inject(DestroyRef);
  private refresh = new Subject<void>();
  searchControl = new FormControl('', { nonNullable: true });
  private inventoryService = inject(StaffInventoryService);
  protected cdr = inject(ChangeDetectorRef);

  load(): void {
    this.loading = true;
    this.refresh.next();
  }

  ngOnInit(): void {
    merge(liveRefresh(), this.refresh)
      .pipe(
        switchMap(() => this.inventoryService.getInventory().pipe(catchError(() => of(null)))),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (d) => {
          if (d == null) {
            this.loading = false;
            this.cdr.markForCheck();
            return;
          }
          this.items = d;
          this.loading = false;
          this.cdr.markForCheck();
        },
        error: () => {
          this.loading = false;
          this.cdr.markForCheck();
        },
      });
  }

  get filtered(): InventoryItem[] {
    const q = this.searchControl.value.toLowerCase().trim();
    return !q ? this.items : this.items.filter((i) => i.sku.toLowerCase().includes(q));
  }

  get lowStock(): number {
    return this.items.filter((i) => i.availableQty < 10).length;
  }
}
