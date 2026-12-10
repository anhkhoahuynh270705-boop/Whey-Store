import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { BankInfo, Order, PageResponse } from '../model/order.model';

@Injectable({ providedIn: 'root' })
export class OrdersService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  getOrders(page = 0, size = 10, sort?: string): Observable<PageResponse<Order>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (sort) params = params.set('sort', sort);
    return this.http.get<PageResponse<Order>>(`${this.api}/orders`, { params });
  }

  getOrder(id: number): Observable<Order> {
    return this.http.get<Order>(`${this.api}/orders/${id}`);
  }

  cancelOrder(id: number): Observable<Order> {
    return this.http.post<Order>(`${this.api}/orders/${id}/cancel`, null);
  }

  getBankInfo(orderId: number): Observable<BankInfo> {
    const params = new HttpParams().set('orderId', orderId);
    return this.http.get<BankInfo>(`${this.api}/payments/bank-info`, { params });
  }

  retryBankTransfer(orderId: number): Observable<unknown> {
    return this.http.post(`${this.api}/payments/${orderId}/bank-transfer/retry`, {});
  }

  downloadInvoice(orderId: number): Observable<Blob> {
    return this.http.get(`${this.api}/reports/invoice/${orderId}`, { responseType: 'blob' });
  }
}
