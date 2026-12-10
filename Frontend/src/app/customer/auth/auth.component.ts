import { Component, OnInit, inject } from '@angular/core';
import { Router, ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-auth',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './auth.component.html',
  styleUrl: './auth.component.scss',
})
export class AuthComponent implements OnInit {
  private auth = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  readonly portalName: string | undefined = this.route.snapshot.data['portalName'];
  private readonly homePath: string = this.getHomePath();
  readonly authError = this.route.snapshot.queryParamMap.get('authError') === 'true';

  private getHomePath(): string {
    const requestedPath = this.route.snapshot.queryParamMap.get('returnUrl');
    const safeRequestedPath = requestedPath?.startsWith('/') && !requestedPath.startsWith('//')
      ? requestedPath
      : null;
    return safeRequestedPath ?? this.route.snapshot.data['homePath'] ?? '/home';
  }

  get loginFailedRole(): boolean {
    const roles: string[] = this.route.snapshot.data['roles'] ?? [];
    if (roles.includes('CUSTOMER')) return !this.auth.isCustomer();
    return (
      this.auth.isLoggedIn && roles.length > 0 && !roles.some((role) => this.auth.hasRole(role))
    );
  }

  ngOnInit(): void {
    if (this.auth.isLoggedIn && !this.loginFailedRole && !this.authError) {
      this.router.navigateByUrl(this.homePath);
      return;
    }

    if (this.portalName || this.authError) return;

    const path = this.route.snapshot.url[0]?.path;
    if (path === 'register') {
      this.auth.register(window.location.origin + '/home');
    } else {
      this.auth.login(window.location.origin + '/home');
    }
  }

  goLogin(): void {
    this.auth.login(window.location.origin + this.homePath, undefined, !!this.portalName);
  }

  goRegister(): void {
    this.auth.register(window.location.origin + '/home');
  }
}
