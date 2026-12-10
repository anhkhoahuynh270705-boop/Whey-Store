import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { BankTransferReview } from '../model/payment-review.model';

@Injectable({ providedIn: 'root' })
export class StaffPaymentReviewService {
  private readonly http = inject(HttpClient);
  private readonly api = `${environment.apiUrl}/payments`;

  getPendingTransfers(): Observable<BankTransferReview[]> {
    return this.http.get<BankTransferReview[]>(`${this.api}/staff/bank-transfer/pending`);
  }

  confirmTransfer(orderId: number): Observable<unknown> {
    return this.http.patch(`${this.api}/${orderId}/bank-transfer/confirm`, {});
  }

  rejectTransfer(orderId: number, reason: string): Observable<unknown> {
    return this.http.post(`${this.api}/${orderId}/bank-transfer/reject`, { reason });
  }
}
