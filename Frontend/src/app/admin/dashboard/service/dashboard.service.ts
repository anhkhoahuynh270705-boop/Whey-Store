import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, EMPTY, expand, reduce } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { Order } from '../../orders/model/order.model';
import { InventoryItem } from '../../inventory/model/inventory.model';
import { PageResponse, ProductListItem } from '../../products/model/product.model';

@Injectable({ providedIn: 'root' })
export class AdminDashboardService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  getDashboardOrders(): Observable<Order[]> {
    // Existing paginated API; totals must not be inferred from the five recent rows.
    return this.getRecentOrders(0, 100).pipe(
      expand(page => !page.last && page.page + 1 < page.totalPages
        ? this.getRecentOrders(page.page + 1, 100) : EMPTY),
      reduce((orders, page) => orders.concat(page.content), [] as Order[]),
    );
  }

  getRecentOrders(page = 0, size = 5): Observable<PageResponse<Order>> {
    const params = new HttpParams().set('page', page).set('size', size).set('all', true);
    return this.http.get<PageResponse<Order>>(`${this.api}/orders`, { params });
  }

  getProductCount(): Observable<PageResponse<ProductListItem>> {
    const params = new HttpParams().set('page', 0).set('size', 1);
    return this.http.get<PageResponse<ProductListItem>>(`${this.api}/products`, { params });
  }

  getInventory(): Observable<InventoryItem[]> {
    return this.http.get<InventoryItem[]>(`${this.api}/inventory`);
  }
}
