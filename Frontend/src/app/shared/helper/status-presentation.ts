export const ORDER_STATUS_TONES: Record<string, string> = {
  PENDING: 'warning', RESERVED: 'warning', PROCESSING: 'info',
  CONFIRMED: 'info', AWAITING_DELIVERY: 'info',
  PACKING: 'purple', SHIPPING: 'orange',
  PAID: 'success', COMPLETED: 'success',
  CANCELLED: 'error', PAYMENT_FAILED: 'error', FAILED: 'error',
  UNVERIFIED: 'warning', NEEDS_ATTENTION: 'warning',
};
export const orderStatusTone = (status: string) => ORDER_STATUS_TONES[status] ?? 'muted';
export const orderStatusColor = (status: string) => `var(--status-${orderStatusTone(status)})`;
export const orderStatusClass = (status: string) => `badge badge-${orderStatusTone(status)}`;
