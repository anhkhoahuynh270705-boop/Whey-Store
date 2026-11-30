import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, EMPTY, catchError, expand, of, reduce } from 'rxjs';
import { PageResponse } from '../model/customer.model';
import { environment } from '../../../../environments/environment';
import { Order } from '../model/customer.model';
import { UserAccount } from '../../../admin/users-modal/model/users.model';

@Injectable({ providedIn: 'root' })
export class StaffCustomersService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  getUsers(): Observable<UserAccount[]> {
    return this.http.get<UserAccount[]>(`${this.api}/admin/users`).pipe(catchError(() => of([])));
  }

  getCustomersOrders(): Observable<Order[]> {
    return this.getAllOrders().pipe(
      expand((page) =>
        page.last || page.page + 1 >= page.totalPages ? EMPTY : this.getAllOrders(page.page + 1),
      ),
      reduce((orders, page) => orders.concat(page.content), [] as Order[]),
    );
  }

  getAllOrders(page = 0, size = 100): Observable<PageResponse<Order>> {
    const params = new HttpParams()
      .set('page', page)
      .set('size', size)
      .set('all', true)
      .set('sort', 'createdAt,desc');
    return this.http.get<PageResponse<Order>>(`${this.api}/orders`, { params });
  }
}
