import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { PageTransitionDirective } from './core/routing/page-transition.directive';
import { NavbarComponent } from './shared/navbar/navbar.component';
import { ToastComponent } from './shared/toast/toast-modal/toast.component';
import { ConfirmDialogComponent } from './shared/confirm/confirm-dialog/confirm-dialog.component';
import { FooterComponent } from './shared/footer/footer.component';
import { AiChatComponent } from './shared/ai/ai-chat/ai-chat.component';
import { AuthService } from './core/services/auth.service';
import { CartService } from './customer/cart/service/cart.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    RouterOutlet,
    PageTransitionDirective,
    NavbarComponent,
    FooterComponent,
    AiChatComponent,
    ToastComponent,
    ConfirmDialogComponent,
  ],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App implements OnInit {
  protected cdr = inject(ChangeDetectorRef);
  private authService = inject(AuthService);
  private cartService = inject(CartService);

  get customerPortalBlocked(): boolean {
    return this.authService.isLoggedIn && !this.authService.isCustomer();
  }

  ngOnInit(): void {
    if (this.authService.isCustomer()) {
      this.cartService.mergeOnLogin();
    } else if (!this.authService.isLoggedIn) {
      this.cartService.loadCart();
    }
  }
}
