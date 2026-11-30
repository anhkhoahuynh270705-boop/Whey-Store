import { Injectable, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Subject } from 'rxjs';
import { NotificationItem } from '../models/notification.model';
import { AuthService } from './auth.service';
import { ToastService } from '../../shared/toast/service/toast.service';
import { environment } from '../../../environments/environment';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private http = inject(HttpClient);
  private auth = inject(AuthService);
  private toast = inject(ToastService);

  readonly notifications = signal<NotificationItem[]>([]);
  readonly unreadCount = signal<number>(0);
  readonly isOpen = signal<boolean>(false);

  readonly paymentSuccess$ = new Subject<{ orderId?: number; title: string; content: string }>();

  private ws: WebSocket | null = null;
  private reconnectTimer: any = null;
  private isConnecting = false;

  constructor() {
    this.init();
  }

  async init(): Promise<void> {
    await this.auth.waitForInit();
    if (this.auth.isLoggedIn) {
      this.fetchNotifications();
      this.fetchUnreadCount();
      this.connectWebSocket();
    }
  }

  fetchNotifications(): void {
    if (!this.auth.isLoggedIn) return;
    this.http.get<any>(`${environment.apiUrl}/notifications?size=20`).subscribe({
      next: (res) => {
        const items: NotificationItem[] = res?.content ?? (Array.isArray(res) ? res : []);
        this.notifications.set(items);
      },
      error: (err) => console.warn('Could not load notifications', err),
    });
  }

  fetchUnreadCount(): void {
    if (!this.auth.isLoggedIn) return;
    this.http.get<{ unreadCount: number }>(`${environment.apiUrl}/notifications/unread-count`).subscribe({
      next: (res) => {
        this.unreadCount.set(res.unreadCount || 0);
      },
      error: (err) => console.warn('Could not load unread count', err),
    });
  }

  async connectWebSocket(): Promise<void> {
    if (this.isConnecting || (this.ws && this.ws.readyState === WebSocket.OPEN)) return;
    const userId = this.auth.userId;
    if (!userId) return;

    this.isConnecting = true;

    let wsUrl: string;
    if (environment.apiUrl.startsWith('http')) {
      const parsed = new URL(environment.apiUrl);
      const wsProtocol = parsed.protocol === 'https:' ? 'wss:' : 'ws:';
      wsUrl = `${wsProtocol}//${parsed.host}/ws/notifications?userId=${encodeURIComponent(userId)}`;
    } else {
      const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
      wsUrl = `${wsProtocol}//${window.location.host}/ws/notifications?userId=${encodeURIComponent(userId)}`;
    }

    try {
      this.ws = new WebSocket(wsUrl);

      this.ws.onopen = () => {
        this.isConnecting = false;
        if (this.reconnectTimer) {
          clearTimeout(this.reconnectTimer);
          this.reconnectTimer = null;
        }
      };

      this.ws.onmessage = (event) => {
        try {
          const item: NotificationItem = JSON.parse(event.data);
          this.handleIncomingNotification(item);
        } catch (e) {
          console.error('Failed to parse websocket message', e);
        }
      };

      this.ws.onerror = (err) => {
        this.isConnecting = false;
      };

      this.ws.onclose = () => {
        this.isConnecting = false;
        this.ws = null;
        if (this.auth.isLoggedIn) {
          this.scheduleReconnect();
        }
      };
    } catch (e) {
      this.isConnecting = false;
      this.scheduleReconnect();
    }
  }

  private scheduleReconnect(): void {
    if (this.reconnectTimer) return;
    this.reconnectTimer = setTimeout(() => {
      this.reconnectTimer = null;
      if (this.auth.isLoggedIn) {
        this.connectWebSocket();
      }
    }, 5000);
  }

  private handleIncomingNotification(item: NotificationItem): void {
    this.notifications.update((list) => [item, ...list.filter((n) => n.id !== item.id)]);
    this.unreadCount.update((c) => c + 1);

    this.toast.success(item.content, item.title);

    if (item.type === 'PAYMENT_SUCCESS') {
      this.paymentSuccess$.next({
        orderId: item.referenceId,
        title: item.title,
        content: item.content,
      });
    }
  }

  markAsRead(id: number): void {
    this.http.put(`${environment.apiUrl}/notifications/${id}/read`, {}).subscribe({
      next: () => {
        this.notifications.update((list) =>
          list.map((n) => (n.id === id ? { ...n, read: true } : n)),
        );
        this.unreadCount.update((c) => Math.max(0, c - 1));
      },
      error: (err) => console.error('Failed to mark notification as read', err),
    });
  }

  markAllAsRead(): void {
    this.http.put(`${environment.apiUrl}/notifications/read-all`, {}).subscribe({
      next: () => {
        this.notifications.update((list) => list.map((n) => ({ ...n, read: true })));
        this.unreadCount.set(0);
      },
      error: (err) => console.error('Failed to mark all notifications as read', err),
    });
  }

  toggleDropdown(): void {
    this.isOpen.update((v) => !v);
  }

  closeDropdown(): void {
    this.isOpen.set(false);
  }
}
