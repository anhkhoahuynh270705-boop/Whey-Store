import { Component, inject } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-unauthorized',
  standalone: true,
  imports: [],
  templateUrl: './unauthorized.component.html',
  styleUrl: './unauthorized.component.scss',
})
export class UnauthorizedComponent {
  private auth = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  goHome(): void {
    const { homePath = '/home', loginPath, roles = [] } = this.route.snapshot.data;
    const allowed = (roles as string[]).some((role) => this.auth.hasRole(role));
    this.router.navigateByUrl(loginPath && !allowed ? loginPath : homePath);
  }

  async login(): Promise<void> {
    await this.auth.waitForInit();
    const homePath = this.route.snapshot.data['homePath'] ?? '/home';
    await this.auth.login(window.location.origin + homePath, undefined, true);
  }
}
