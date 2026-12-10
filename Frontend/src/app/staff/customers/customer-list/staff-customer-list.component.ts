import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { ShippingAddress, CustomerSummary } from '../model/customer.model';
import { StaffCustomersService } from '../service/customers.service';
import { formatDate, formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-staff-customer-list',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './staff-customer-list.component.html',
  styleUrl: './staff-customer-list.component.scss',
})
export class StaffCustomerListComponent implements OnInit {
  readonly formatPrice = formatPrice;
  readonly formatDate = formatDate;
  customers: CustomerSummary[] = [];
  loading = true;
  searchControl = new FormControl('', { nonNullable: true });
  minOrdersControl = new FormControl<number | null>(null);
  minSpentControl = new FormControl<number | null>(null);
  fromDateControl = new FormControl('', { nonNullable: true });
  toDateControl = new FormControl('', { nonNullable: true });

  private customersService = inject(StaffCustomersService);
  protected cdr = inject(ChangeDetectorRef);

  ngOnInit(): void {
    forkJoin({
      orders: this.customersService.getCustomersOrders(),
      users: this.customersService.getUsers(),
    }).subscribe({
      next: ({ orders, users }) => {
        const userMap = new Map(users.map((u) => [u.id, u]));
        const map = new Map<string, CustomerSummary>();

        for (const o of orders) {
          let addr: ShippingAddress | null = null;
          try {
            addr =
              typeof (o.shippingDetails || o.shippingAddress) === 'string'
                ? JSON.parse(o.shippingDetails || o.shippingAddress)
                : null;
          } catch {
            addr = null;
          }

          const key = o.userId;
          const user = userMap.get(key);
          const name =
            o.userFullName?.trim() || addr?.fullName || user?.fullName?.trim() || 'Chưa cập nhật họ tên';
          const email = o.userEmail?.trim() || user?.email?.trim() || 'Chưa cập nhật email';
          const phone = addr?.phone || user?.phone?.trim() || 'Chưa có';
          const fullAddress = addr
            ? [addr.addressLine, addr.ward, addr.district, addr.city].filter(Boolean).join(', ')
            : o.shippingAddress || user?.address?.trim() || 'Chưa cập nhật';

          if (!map.has(key)) {
            map.set(key, {
              userId: o.userId,
              fullName: name,
              email,
              phone,
              address: fullAddress,
              avatarUrl: user?.avatarUrl ?? null,
              orderCount: 1,
              totalSpent: o.status === 'COMPLETED' ? Number(o.totalAmount || 0) : 0,
              lastOrderAt: o.createdAt,
            });
          } else {
            const existing = map.get(key)!;
            existing.orderCount++;
            existing.totalSpent += o.status === 'COMPLETED' ? Number(o.totalAmount || 0) : 0;
          }
        }

        this.customers = Array.from(map.values());
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.cdr.markForCheck();
      },
    });
  }

  get filteredCustomers(): CustomerSummary[] {
    const q = this.searchControl.value.trim().toLocaleLowerCase('vi');
    const minOrders = this.minOrdersControl.value;
    const minSpent = this.minSpentControl.value;
    const from = this.fromDateControl.value ? new Date(`${this.fromDateControl.value}T00:00:00`).getTime() : null;
    const to = this.toDateControl.value ? new Date(`${this.toDateControl.value}T23:59:59.999`).getTime() : null;
    return this.customers.filter((customer) => {
      const searchable = [customer.fullName, customer.email, customer.phone, customer.address, customer.userId]
        .join(' ')
        .toLocaleLowerCase('vi');
      const lastOrder = new Date(customer.lastOrderAt).getTime();
      return (!q || searchable.includes(q)) &&
        (minOrders == null || customer.orderCount >= minOrders) &&
        (minSpent == null || customer.totalSpent >= minSpent) &&
        (from == null || lastOrder >= from) && (to == null || lastOrder <= to);
    });
  }

  resetFilters(): void {
    this.searchControl.setValue('');
    this.minOrdersControl.setValue(null);
    this.minSpentControl.setValue(null);
    this.fromDateControl.setValue('');
    this.toDateControl.setValue('');
  }
}
