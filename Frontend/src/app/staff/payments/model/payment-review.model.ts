export interface BankTransferReview {
  orderId: number;
  orderNumber: string;
  customerName: string | null;
  customerEmail: string | null;
  amount: number;
  shippingAddress: string;
  orderedAt: string;
  paymentCreatedAt: string;
  items?: Array<{
    productName: string;
    quantity: number;
    unitPrice: number;
    subtotal: number;
  }>;
}
