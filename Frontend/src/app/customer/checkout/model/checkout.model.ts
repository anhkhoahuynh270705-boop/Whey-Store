import { CheckoutRequest } from '../../orders/model/order.model';

export interface CheckoutStatus {
  processInstanceId: string;
  status: 'ACTIVE' | 'WAITING_PAYMENT' | 'COMPLETED' | 'FAILED' | 'NEEDS_ATTENTION';
  paymentMethod?: string;
  orderId?: number;
  message?: string;
}

export interface CheckoutAttempt {
  key: string;
  fingerprint: string;
  state: 'pending' | 'accepted' | 'completed' | 'failed';
  processId?: string;
  request?: CheckoutRequest;
}
