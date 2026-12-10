import { Component, ElementRef, HostListener, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../core/services/auth.service';
import { CartService } from '../../customer/cart/service/cart.service';
import { NotificationService } from '../../core/services/notification.service';
import { NotificationItem } from '../../core/models/notification.model';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, CommonModule],
  templateUrl: './navbar.component.html',
  styleUrl: './navbar.component.scss',
})
export class NavbarComponent {
  mobileOpen = false;
  scrolled = false;
  private elementRef = inject(ElementRef);
  private router = inject(Router);
  constructor(
    public auth: AuthService,
    public cart: CartService,
    public notificationService: NotificationService,
  ) {}

  get cartCount(): number {
    return this.cart.totalQuantity;
  }

  get displayName(): string {
    return this.auth.fullName || this.auth.username || 'Khách hàng';
  }

  get avatarInitial(): string {
    const name = this.displayName.trim();
    return name ? name.charAt(0).toUpperCase() : 'U';
  }

  toggleMobile(): void {
    this.mobileOpen = !this.mobileOpen;
  }

  openProfile(event: MouseEvent): void {
    event.stopPropagation();
    this.notificationService.closeDropdown();
    this.mobileOpen = false;
    this.router.navigateByUrl('/profile');
  }

  toggleNotifications(event: MouseEvent): void {
    event.stopPropagation();
    this.notificationService.toggleDropdown();
  }

  onNotificationClick(item: NotificationItem): void {
    if (!item.read) {
      this.notificationService.markAsRead(item.id);
    }
    this.notificationService.closeDropdown();
    if (item.linkUrl) {
      this.router.navigateByUrl(item.linkUrl);
    }
  }

  markAllNotificationsRead(event: MouseEvent): void {
    event.stopPropagation();
    this.notificationService.markAllAsRead();
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.elementRef.nativeElement.contains(event.target)) {
      this.notificationService.closeDropdown();
    }
  }

  @HostListener('document:keydown.escape')
  onEscapeKey(): void {
    if (this.mobileOpen) {
      this.mobileOpen = false;
      this.elementRef.nativeElement.querySelector('.hamburger')?.focus();
    }
    this.notificationService.closeDropdown();
  }

  @HostListener('window:scroll')
  onScroll(): void {
    this.scrolled = window.scrollY > 20;
  }
}
