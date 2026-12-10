import { orderStatusTone } from '../../../shared/helper/status-presentation';
import { Order } from '../../orders/model/order.model';
import { RevenuePoint, StatusSlice } from '../model/dashboard.model';

export const STATUS_META: Record<string, { label: string; tone: string }> = {
  PAYMENT_FAILED: { label: 'Thanh toán thất bại', tone: orderStatusTone('PAYMENT_FAILED') },
  PENDING: { label: 'Chờ thanh toán', tone: orderStatusTone('PENDING') },
  COMPLETED: { label: 'Hoàn tất', tone: orderStatusTone('COMPLETED') },
  CANCELLED: { label: 'Đã hủy', tone: orderStatusTone('CANCELLED') },
  PROCESSING: { label: 'Đang xử lý', tone: orderStatusTone('PROCESSING') },
  RESERVED: { label: 'Đã giữ hàng', tone: orderStatusTone('RESERVED') },
  PAID: { label: 'Đã thanh toán', tone: orderStatusTone('PAID') },
  AWAITING_DELIVERY: { label: 'Chờ nhận hàng', tone: orderStatusTone('AWAITING_DELIVERY') },
  CONFIRMED: { label: 'Đã xác nhận', tone: orderStatusTone('CONFIRMED') },
  PACKING: { label: 'Đang đóng gói', tone: orderStatusTone('PACKING') },
  SHIPPING: { label: 'Đang giao hàng', tone: orderStatusTone('SHIPPING') },
};

export const money = (value: number) =>
  new Intl.NumberFormat('vi-VN', {
    style: 'currency',
    currency: 'VND',
    maximumFractionDigits: 0,
  }).format(value);

export function dashboardMetrics(orders: Order[], now = new Date()) {
  const start = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 6);
  const days: RevenuePoint[] = Array.from({ length: 7 }, (_, i) => {
    const date = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i);
    return {
      label: date.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit' }),
      date: date.toDateString(),
      value: 0,
    };
  });
  const previous = new Date(start.getFullYear(), start.getMonth(), start.getDate() - 7);
  const end = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1);
  let revenue = 0,
    previousRevenue = 0;
  const counts = new Map<string, number>();
  for (const order of orders) {
    counts.set(order.status, (counts.get(order.status) ?? 0) + 1);
    if (order.status !== 'COMPLETED') continue;
    const amount = Number(order.totalAmount) || 0;
    revenue += amount;
    if (!order.completedAt) continue;
    const date = new Date(order.completedAt);
    if (date >= start && date < end) {
      const point = days.find((day) => day.date === date.toDateString());
      if (point) point.value += amount;
    } else if (date >= previous && date < start) previousRevenue += amount;
  }
  const weekRevenue = days.reduce((sum, day) => sum + day.value, 0);
  const trend =
    previousRevenue > 0 ? ((weekRevenue - previousRevenue) / previousRevenue) * 100 : null;
  const statuses: StatusSlice[] = [...counts]
    .map(([status, count]) => ({
      status,
      count,
      label: STATUS_META[status]?.label ?? status,
      tone: STATUS_META[status]?.tone ?? 'muted',
      percent: (count / orders.length) * 100,
    }))
    .sort((a, b) => b.count - a.count);
  return { revenue, days, statuses, weekRevenue, trend };
}
