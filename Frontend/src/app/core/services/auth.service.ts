import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, of, tap, catchError, firstValueFrom } from 'rxjs';
import { environment } from '../../../environments/environment';
import { BffSession, MembershipInfo, UserProfile } from '../models/auth.model';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private _initDone = false;
  private _initPromise: Promise<boolean> | null = null;
  readonly session = signal<BffSession>({ authenticated: false, roles: [] });
  readonly profile = signal<UserProfile | null>(null);
  readonly membership = signal<MembershipInfo | null>(null);

  init(_mode: 'check-sso' | 'login-required' = 'check-sso'): Promise<boolean> {
    this._initPromise = firstValueFrom(
      this.http.get<BffSession>(`${environment.apiUrl}/auth/session`, { withCredentials: true }),
    )
      .then((res) => {
        this._initDone = true;
        this.session.set(res ?? { authenticated: false, roles: [] });
        if (res?.authenticated && res.userId) {
          this.profile.set({
            id: res.userId,
            username: res.username ?? '',
            email: res.email ?? '',
            fullName: res.fullName ?? '',
            phone: res.phone ?? '',
            address: res.address ?? null,
            avatarUrl: res.avatarUrl ?? null,
          });
          if (this.isCustomer()) this.loadMembership().subscribe();
        } else {
          this.profile.set(null);
          this.membership.set(null);
        }
        return !!res?.authenticated;
      })
      .catch((err) => {
        console.warn('BFF session check failed:', err);
        this._initDone = true;
        this.session.set({ authenticated: false, roles: [] });
        this.profile.set(null);
        return false;
      });
    return this._initPromise;
  }

  waitForInit(): Promise<boolean> {
    if (this._initDone) return Promise.resolve(true);
    if (this._initPromise) return this._initPromise.then(() => true);
    return Promise.resolve(true);
  }

  login(redirectUri?: string, loginHint?: string, forceLogin = true): Promise<void> {
    const target = redirectUri || window.location.origin + '/home';
    const params = new URLSearchParams({ redirect_uri: target });
    if (forceLogin) params.set('prompt', 'login');
    if (loginHint) params.set('login_hint', loginHint);
    window.location.href = `${environment.apiUrl}/auth/bff/login?${params.toString()}`;
    return Promise.resolve();
  }

  logout(redirectUri?: string): void {
    const targetUri = redirectUri || window.location.origin + '/home';
    const params = new URLSearchParams({ redirect_uri: targetUri });
    this.http
      .post<{ success: boolean; logoutUrl?: string }>(
        `${environment.apiUrl}/auth/bff/logout?${params.toString()}`,
        {},
        { withCredentials: true },
      )
      .pipe(catchError(() => of({ success: true, logoutUrl: targetUri })))
      .subscribe((res) => {
        this.session.set({ authenticated: false, roles: [] });
        this.profile.set(null);
        window.location.href = res.logoutUrl || targetUri;
      });
  }

  register(redirectUri?: string): void {
    const target = redirectUri || window.location.origin + '/home';
    const params = new URLSearchParams({ redirect_uri: target, action: 'register' });
    window.location.href = `${environment.apiUrl}/auth/bff/login?${params.toString()}`;
  }

  get isLoggedIn(): boolean {
    return !!this.session().authenticated;
  }

  get userId(): string | undefined {
    return this.session().userId ?? undefined;
  }

  get username(): string | undefined {
    return this.session().username ?? undefined;
  }

  get fullName(): string | undefined {
    const prof = this.profile()?.fullName?.trim();
    if (prof) return prof;
    const sess = this.session().fullName?.trim();
    return sess || undefined;
  }

  get firstName(): string | undefined {
    const v = this.session().firstName?.trim();
    return v || undefined;
  }

  get lastName(): string | undefined {
    const v = this.session().lastName?.trim();
    return v || undefined;
  }

  get email(): string | undefined {
    const prof = this.profile()?.email?.trim();
    if (prof) return prof;
    const v = this.session().email?.trim();
    return v || undefined;
  }

  get phone(): string | undefined {
    const prof = this.profile()?.phone?.trim();
    if (prof) return prof;
    const v = this.session().phone?.trim();
    return v || undefined;
  }

  get address(): string | undefined {
    const prof = this.profile()?.address?.trim();
    if (prof) return prof;
    const v = this.session().address?.trim();
    return v || undefined;
  }

  loadProfile(): Observable<UserProfile | null> {
    if (!this.isLoggedIn) return of(null);
    return this.http.get<UserProfile>(`${environment.apiUrl}/auth/profile`).pipe(
      tap((p) => this.profile.set(p)),
      catchError(() => of(null)),
    );
  }

  loadMembership(): Observable<MembershipInfo | null> {
    if (!this.isLoggedIn) return of(null);
    return this.http.get<MembershipInfo>(`${environment.apiUrl}/orders/membership`).pipe(
      tap((m) => this.membership.set(m)),
      catchError(() => of(null)),
    );
  }

  updateProfile(payload: {
    fullName: string;
    email: string;
    phone: string;
    address: string;
    avatarUrl?: string | null;
  }): Observable<UserProfile> {
    return this.http
      .put<UserProfile>(`${environment.apiUrl}/auth/profile`, payload)
      .pipe(
        tap((p) => {
          this.profile.set(p);
          this.session.update((s) => {
            const emailChanged =
              (s.email ?? '').trim().toLowerCase() !== (p.email ?? '').trim().toLowerCase();
            return {
              ...s,
              username: p.username || s.username,
              fullName: p.fullName,
              email: p.email,
              emailVerified: emailChanged ? false : s.emailVerified,
              phone: p.phone,
              address: p.address,
              avatarUrl: p.avatarUrl ?? null,
            };
          });
        }),
      );
  }

  sendEmailVerificationCode(): Observable<{ success: boolean; message: string }> {
    return this.http.post<{ success: boolean; message: string }>(
      `${environment.apiUrl}/auth/profile/email-verification/send`,
      {},
      { withCredentials: true },
    );
  }

  verifyEmailCode(code: string): Observable<{ success: boolean; emailVerified: boolean; message: string }> {
    return this.http
      .post<{ success: boolean; emailVerified: boolean; message: string }>(
        `${environment.apiUrl}/auth/profile/email-verification/verify`,
        { code },
        { withCredentials: true },
      )
      .pipe(tap(() => this.session.update((session) => ({ ...session, emailVerified: true }))));
  }

  get emailVerified(): boolean {
    return !!this.session().emailVerified;
  }

  get avatarUrl(): string | undefined {
    const prof = this.profile()?.avatarUrl?.trim();
    if (prof) return prof;
    const v = this.session().avatarUrl?.trim();
    return v || undefined;
  }

  get roles(): string[] {
    return this.session().roles ?? [];
  }

  hasRole(role: string): boolean {
    return this.roles.includes(role);
  }

  isCustomer(): boolean {
    return this.hasRole('CUSTOMER') && !this.hasRole('ADMIN') && !this.hasRole('STAFF');
  }
}
