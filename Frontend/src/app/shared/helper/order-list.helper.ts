import { orderStatusClass, orderStatusColor } from './status-presentation';
const STATUS_LABELS: Record<string, string> = {
  PENDING: 'Chờ thanh toán',
  RESERVED: 'Đã giữ hàng',
  PROCESSING: 'Đang xử lý',
  CONFIRMED: 'Đã xác nhận',
  PACKING: 'Đang đóng gói',
  SHIPPING: 'Đang giao hàng',
  AWAITING_DELIVERY: 'Chờ nhận hàng',
  PAID: 'Đã thanh toán',
  COMPLETED: 'Hoàn tất',
  CANCELLED: 'Đã hủy',
  PAYMENT_FAILED: 'Thanh toán thất bại',
};


export const statusOptions: string[] = ['', ...Object.keys(STATUS_LABELS)];

export function statusLabel(status: string): string {
  return STATUS_LABELS[status] ?? status;
}

export function statusClass(status: string): string {
  return orderStatusClass(status);
}

const STATUS_ICONS: Record<string, string> = {
  PENDING: 'fas fa-clock',
  RESERVED: 'fas fa-hourglass-half',
  PROCESSING: 'fas fa-spinner',
  CONFIRMED: 'fas fa-check-circle',
  PACKING: 'fas fa-box',
  SHIPPING: 'fas fa-truck',
  PAID: 'fas fa-credit-card',
  AWAITING_DELIVERY: 'fas fa-truck',
  COMPLETED: 'fas fa-check-double',
  CANCELLED: 'fas fa-times-circle',
  PAYMENT_FAILED: 'fas fa-exclamation-triangle',
};


export function statusIcon(status: string): string {
  return STATUS_ICONS[status] ?? 'fas fa-circle';
}

export function statusColor(status: string): string {
  return orderStatusColor(status);
}
