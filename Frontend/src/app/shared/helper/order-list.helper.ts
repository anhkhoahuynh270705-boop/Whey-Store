const STATUS_LABELS: Record<string, string> = {
  PENDING: 'Chờ thanh toán',
  RESERVED: 'Đã giữ hàng',
  AWAITING_DELIVERY: 'Chờ nhận hàng',
  PAID: 'Đã thanh toán',
  COMPLETED: 'Hoàn tất',
  CANCELLED: 'Đã hủy',
};

const STATUS_BADGES: Record<string, string> = {
  PENDING: 'badge-warning',
  RESERVED: 'badge-warning',
  AWAITING_DELIVERY: 'badge-primary',
  PAID: 'badge-primary',
  COMPLETED: 'badge-success',
  CANCELLED: 'badge-error',
};

export const statusOptions: string[] = ['', ...Object.keys(STATUS_LABELS)];

export function statusLabel(status: string): string {
  return STATUS_LABELS[status] ?? status;
}

export function statusClass(status: string): string {
  return 'badge ' + (STATUS_BADGES[status] ?? 'badge-muted');
}
