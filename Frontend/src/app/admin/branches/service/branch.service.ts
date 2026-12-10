import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { Branch, BranchRequest } from '../model/branch.model';

@Injectable({ providedIn: 'root' })
export class AdminBranchService {
  private readonly http = inject(HttpClient);
  private readonly api = `${environment.apiUrl}/branches`;

  list(): Observable<Branch[]> {
    return this.http.get<Branch[]>(this.api);
  }

  get(id: number): Observable<Branch> {
    return this.http.get<Branch>(`${this.api}/${id}`);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.api}/${id}`);
  }

  create(request: BranchRequest): Observable<Branch> {
    return this.http.post<Branch>(this.api, request);
  }

  update(id: number, request: BranchRequest): Observable<Branch> {
    return this.http.put<Branch>(`${this.api}/${id}`, request);
  }

  setActive(id: number, active: boolean): Observable<Branch> {
    return this.http.patch<Branch>(`${this.api}/${id}/status`, { active });
  }
}
