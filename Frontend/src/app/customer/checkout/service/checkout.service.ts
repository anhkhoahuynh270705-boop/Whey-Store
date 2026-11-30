import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpContext } from '@angular/common/http';
import { Observable, firstValueFrom, timeout } from 'rxjs';
import { EXPECTED_HTTP_STATUSES } from '../../../core/interceptors/expected-http-statuses';
import { requestFingerprint, selectAttempt } from './checkout-attempt';
import { environment } from '../../../../environments/environment';
import { CheckoutRequest, CheckoutResponse } from '../../orders/model/order.model';
import { CheckoutAttempt, CheckoutStatus } from '../model/checkout.model';

@Injectable({ providedIn: 'root' })
export class CheckoutService {
  private readonly http = inject(HttpClient);
  private readonly api = environment.apiUrl;

  previous(owner: string): CheckoutAttempt | null {
    const raw = localStorage.getItem(this.storageKey(owner));
    return raw ? (JSON.parse(raw) as CheckoutAttempt) : null;
  }

  async submit(owner: string, request: CheckoutRequest): Promise<CheckoutAttempt> {
    const fingerprint = await requestFingerprint(request);
    return navigator.locks.request(this.storageKey(owner), async () => {
      let previous = this.previous(owner);
      if (previous && !previous.processId && previous.state === 'pending') {
        try {
          previous = await this.recoverUnlocked(owner, previous);
        } catch (error: any) {
          if (error.status !== 404) throw error;
          previous = { ...previous!, fingerprint };
        }
      }
      const attempt = selectAttempt(previous, fingerprint);
      if (attempt.processId) return attempt;
      return this.sendUnlocked(owner, attempt, request);
    });
  }

  private async sendUnlocked(
    owner: string,
    attempt: CheckoutAttempt,
    request: CheckoutRequest,
  ): Promise<CheckoutAttempt> {
    this.save(owner, { ...attempt, request });
    let response: CheckoutResponse;
    try {
      response = await firstValueFrom(this.checkout(request, attempt.key).pipe(timeout(20000)));
    } catch (error: any) {
      // Validation rejects before workflow start. Timeouts/5xx/409 remain unresolved.
      if (error.status === 400 || error.status === 422)
        this.save(owner, { ...attempt, state: 'failed' });
      throw error;
    }
    attempt.processId = response.processInstanceId;
    attempt.state = 'accepted';
    attempt.request = undefined;
    this.save(owner, attempt);
    return attempt;
  }

  status(processId: string): Observable<CheckoutStatus> {
    return this.http.get<CheckoutStatus>(
      `${this.api}/orders/checkout/process/${encodeURIComponent(processId)}`,
    );
  }

  private async recoverUnlocked(owner: string, attempt: CheckoutAttempt): Promise<CheckoutAttempt> {
    const response = await firstValueFrom(
      this.http
        .get<CheckoutResponse>(
          `${this.api}/orders/checkout/attempt/${encodeURIComponent(attempt.key)}`,
          { context: new HttpContext().set(EXPECTED_HTTP_STATUSES, [404]) },
        )
        .pipe(timeout(20000)),
    );
    const recovered: CheckoutAttempt = {
      ...attempt,
      processId: response.processInstanceId,
      state: 'accepted',
      request: undefined,
    };
    this.save(owner, recovered);
    return recovered;
  }

  async finish(owner: string, key: string, state: 'completed' | 'failed'): Promise<boolean> {
    return navigator.locks.request(this.storageKey(owner), () => {
      const attempt = this.previous(owner);
      if (
        !attempt ||
        attempt.key !== key ||
        attempt.state === 'completed' ||
        attempt.state === 'failed'
      )
        return false;
      this.save(owner, { ...attempt, state });
      return true;
    });
  }

  private storageKey(owner: string): string {
    return `checkout-v2:${owner}`;
  }
  private save(owner: string, attempt: CheckoutAttempt): void {
    localStorage.setItem(this.storageKey(owner), JSON.stringify(attempt));
  }

  checkout(request: CheckoutRequest, idempotencyKey: string): Observable<CheckoutResponse> {
    return this.http.post<CheckoutResponse>(`${this.api}/orders/checkout`, request, {
      headers: { 'Idempotency-Key': idempotencyKey },
    });
  }
}
