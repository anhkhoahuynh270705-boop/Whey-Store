export const STATUS_LABEL: Record<string, string> = {
  AWAITING_DELIVERY: 'Chờ nhận hàng',
  PENDING: 'Chờ xác nhận',
  CONFIRMED: 'Đã xác nhận',
  PACKING: 'Đang đóng gói',
  SHIPPING: 'Đang giao hàng',
  COMPLETED: 'Hoàn tất',
  CANCELLED: 'Đã hủy',
  RESERVED: 'Đang xử lý',
  PAID: 'Đã thanh toán',
  PAYMENT_FAILED: 'Thanh toán thất bại',
};

export const STATUS_COLOR: Record<string, string> = {
  AWAITING_DELIVERY: '#3B82F6',
  PENDING: '#F5A524',
  CONFIRMED: '#3B82F6',
  PACKING: '#8B5CF6',
  SHIPPING: '#FF6A00',
  COMPLETED: '#22C55E',
  CANCELLED: '#EF4444',
  RESERVED: '#F5A524',
  PAID: '#3B82F6',
  PAYMENT_FAILED: '#EF4444',
};

export const STATUS_ICON: Record<string, string> = {
  AWAITING_DELIVERY: 'fas fa-truck',
  PENDING: 'fas fa-clock',
  CONFIRMED: 'fas fa-check-circle',
  PACKING: 'fas fa-box',
  SHIPPING: 'fas fa-truck',
  COMPLETED: 'fas fa-check-double',
  CANCELLED: 'fas fa-times-circle',
  RESERVED: 'fas fa-hourglass-half',
  PAID: 'fas fa-credit-card',
  PAYMENT_FAILED: 'fas fa-exclamation-triangle',
};

export const PAYMENT_LABEL: Record<string, string> = {
  BANK_TRANSFER: 'Chuyển khoản ngân hàng (VietQR)',
  COD: 'Thanh toán khi nhận hàng (COD)',
  MOCK_GATEWAY: 'Cổng VNPAY / Thẻ ATM',
  VNPAY: 'Cổng thanh toán trực tuyến VNPAY',
  MOMO: 'Ví MoMo',
};

export const PROGRESS_STEPS = [
  { key: 'PENDING', label: 'Đặt hàng', icon: 'fas fa-shopping-cart' },
  { key: 'CONFIRMED', label: 'Xác nhận', icon: 'fas fa-check-circle' },
  { key: 'PACKING', label: 'Đóng gói', icon: 'fas fa-box' },
  { key: 'SHIPPING', label: 'Đang giao', icon: 'fas fa-truck' },
  { key: 'COMPLETED', label: 'Hoàn tất', icon: 'fas fa-flag-checkered' },
];
