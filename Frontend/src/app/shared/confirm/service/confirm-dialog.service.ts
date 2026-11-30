import { Injectable, signal } from '@angular/core';
import { ConfirmOptions } from '../model/confirm-dialog.model';

export type ConfirmVariant = 'danger' | 'warning' | 'info' | 'success';

interface DialogState extends ConfirmOptions {
  currentInputValue: string;
  resolve: (result: any) => void;
}

@Injectable({ providedIn: 'root' })
export class ConfirmDialogService {
  readonly state = signal<DialogState | null>(null);

  /** Hộp thoại xác nhận có/không thông thường */
  open(options: ConfirmOptions): Promise<boolean> {
    return new Promise<boolean>((resolve) => {
      this.state.set({
        ...options,
        currentInputValue: options.inputValue ?? '',
        resolve: (result: any) => resolve(!!result),
      });
    });
  }

  /** Hộp thoại xác nhận kèm ô nhập lý do/ghi chú, trả về string khi xác nhận hoặc null khi hủy */
  prompt(options: ConfirmOptions): Promise<string | null> {
    return new Promise<string | null>((resolve) => {
      this.state.set({
        ...options,
        hasInput: true,
        currentInputValue: options.inputValue ?? '',
        resolve: (result: any) => resolve(result !== null && result !== false ? String(result ?? '') : null),
      });
    });
  }

  confirm(inputValue?: string): void {
    const s = this.state();
    if (s) {
      const val = s.hasInput ? (inputValue ?? s.currentInputValue) : true;
      s.resolve(val);
      this.state.set(null);
    }
  }

  cancel(): void {
    const s = this.state();
    if (s) {
      s.resolve(s.hasInput ? null : false);
      this.state.set(null);
    }
  }
}
