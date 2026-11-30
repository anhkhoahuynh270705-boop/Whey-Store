import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { liveRefresh } from '../../../shared/helper/live-refresh';
import { Subject, merge, switchMap, catchError, of } from 'rxjs';
import { TechnicalIdDirective } from '../../../shared/sensitive/id-visibility/technical-id.directive';
import { Component, ChangeDetectorRef, DestroyRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import {
  FormArray,
  FormBuilder,
  FormControl,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { InventoryItem } from '../model/inventory.model';
import { AdminInventoryService } from '../service/inventory.service';
import { ToastService } from '../../../shared/toast/service/toast.service';

@Component({
  selector: 'app-admin-inventory-list',
  standalone: true,
  imports: [TechnicalIdDirective, CommonModule, ReactiveFormsModule],
  templateUrl: './admin-inventory-list.component.html',
  styleUrl: './admin-inventory-list.component.scss',
})
export class AdminInventoryListComponent implements OnInit {
  items: InventoryItem[] = [];
  loading = true;
  private destroyRef = inject(DestroyRef);
  private refresh = new Subject<void>();

  private inventoryService = inject(AdminInventoryService);
  private toast = inject(ToastService);
  protected cdr = inject(ChangeDetectorRef);
  private fb = inject(FormBuilder);

  deltas = new FormArray<FormControl<number>>([]);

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
          const controls = new Map(
            this.items.map((item, i) => [item.productId, this.deltas.at(i)]),
          );
          this.items = d;
          this.deltas.clear();
          d.forEach((item) =>
            this.deltas.push(
              controls.get(item.productId) ??
                this.fb.nonNullable.control(1, [
                  Validators.required,
                  Validators.min(1),
                  Validators.pattern(/^\d+$/),
                ]),
            ),
          );
          this.loading = false;
          this.cdr.markForCheck();
        },
        error: () => {
          this.loading = false;
          this.cdr.markForCheck();
        },
      });
  }

  addStock(index: number): void {
    const control = this.deltas.at(index);
    if (control.invalid) {
      control.markAsTouched();
      return;
    }

    const item = this.items[index];
    const delta = control.value;

    this.inventoryService
      .addStock(item.productId, delta)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          control.setValue(1);
          this.toast.success(`Đã nhập thêm +${delta} vào kho thành công!`);
          this.load(); // tải lại, đồng thời đặt lại ô nhập về 1
        },
      });
  }
}
