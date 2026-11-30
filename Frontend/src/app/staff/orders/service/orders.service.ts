import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { PageResponse } from '../model/order.model';
import { Order } from '../model/order.model';

@Injectable({ providedIn: 'root' })
export class StaffOrdersService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  getAllOrders(page = 0, size = 100): Observable<PageResponse<Order>> {
    const params = new HttpParams().set('page', page).set('size', size).set('all', true);
    return this.http.get<PageResponse<Order>>(`${this.api}/orders`, { params });
  }

  getOrder(id: number): Observable<Order> {
    return this.http.get<Order>(`${this.api}/orders/${id}`);
  }

  updateStatus(id: number, status: string, note?: string): Observable<Order> {
    return this.http.put<Order>(`${this.api}/orders/${id}/status`, { status, note });
  }
}
