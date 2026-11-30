import { Injectable, signal } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class IdVisibilityService {
  private readonly storageKey = 'gymstore:technical-ids-visible';
  private readonly state = signal(this.readPreference());
  readonly visible = this.state.asReadonly();

  toggle(): void {
    const visible = !this.state();
    this.state.set(visible);
    try {
      localStorage.setItem(this.storageKey, String(visible));
    } catch {
      /* Storage may be unavailable. */
    }
  }

  private readPreference(): boolean {
    try {
      return localStorage.getItem(this.storageKey) === 'true';
    } catch {
      return false;
    }
  }
}
