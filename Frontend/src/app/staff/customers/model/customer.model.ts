export interface ShippingAddress {
  fullName: string;
  phone: string;
  addressLine: string;
  ward?: string;
  district?: string;
  city: string;
  note?: string;
}

export interface Order {
  id: number;
  orderNumber: string;
  userId: string;
  status: string;
  totalAmount: number;
  shippingAddress: string;
  shippingDetails?: string | null;
  userFullName?: string | null;
  userEmail?: string | null;
  paymentMethod: string;
  createdAt: string;
  updatedAt: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface CustomerSummary {
  email: string;
  userId: string;
  fullName: string;
  phone: string;
  address: string;
  avatarUrl?: string | null;
  orderCount: number;
  totalSpent: number;
  lastOrderAt: string;
}
