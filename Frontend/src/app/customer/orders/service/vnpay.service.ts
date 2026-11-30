import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class VnpayService {
  private http = inject(HttpClient);
  private api = `${environment.apiUrl}/payments/vnpay`;

  createLink(orderId: number, bankCode: '' | 'VNPAYQR' | 'VNBANK' = '') {
    return this.http.post<{ paymentUrl: string }>(`${this.api}/orders/${orderId}`, null, { params: bankCode ? { bankCode } : {} });
  }

  redirect(paymentUrl: string): void {
    window.location.assign(paymentUrl);
  }

  status(orderId: number) {
    return this.http.get<{
      status: 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDED' | 'UNVERIFIED';
      message: string;
    }>(`${this.api}/orders/${orderId}/status`);
  }
}
