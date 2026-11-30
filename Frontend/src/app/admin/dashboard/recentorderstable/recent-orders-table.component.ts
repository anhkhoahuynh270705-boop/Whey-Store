import { Component, input, ChangeDetectionStrategy } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Order } from '../../orders/model/order.model';
import { money } from '../helper/dashboard-metrics';
import { StatusBadgeComponent } from '../statusbadge/status-badge.component';

@Component({
  selector: 'app-recent-orders-table',
  standalone: true,
  imports: [RouterLink, StatusBadgeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './recent-orders-table.component.html',
  styleUrl: './recent-orders-table.component.scss',
})
export class RecentOrdersTableComponent {
  title = input('Đơn hàng gần đây');
  description = input('Theo dõi những đơn hàng mới nhất của cửa hàng');
  emptyMessage = input('Đơn hàng mới sẽ xuất hiện tại đây khi khách đặt hàng.');
  orders = input<Order[]>([]);
  loading = input(false);
  error = input(false);
  money = money;
  date(value: string) {
    return new Date(value).toLocaleDateString('vi-VN', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
    });
  }
  time(value: string) {
    return new Date(value).toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' });
  }
}
