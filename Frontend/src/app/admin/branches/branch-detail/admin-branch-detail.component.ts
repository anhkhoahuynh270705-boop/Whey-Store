import { ChangeDetectionStrategy, Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AdminBranchService } from '../service/branch.service';
import { Branch } from '../model/branch.model';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { ConfirmDialogService } from '../../../shared/confirm/service/confirm-dialog.service';

@Component({
  selector: 'app-admin-branch-detail', standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CommonModule, RouterLink],
  templateUrl: './admin-branch-detail.component.html',
  styleUrls: ['../../products/product-detail/admin-product-detail.component.scss', '../branch-page.scss'],
})
export class AdminBranchDetailComponent implements OnInit {
  private readonly api = inject(AdminBranchService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmDialogService);
  readonly branch = signal<Branch | null>(null);
  readonly loading = signal(true);
  readonly deleting = signal(false);

  ngOnInit(): void { this.load(); }
  load(): void {
    this.loading.set(true);
    this.api.get(Number(this.route.snapshot.paramMap.get('id')))
      .pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
        next: branch => { this.branch.set(branch); this.loading.set(false); },
        error: () => { this.branch.set(null); this.loading.set(false); },
      });
  }
  async deleteBranch(): Promise<void> {
    const branch = this.branch();
    if (!branch || this.deleting()) return;
    this.deleting.set(true);
    const confirmed = await this.confirm.open({ title: 'Xóa chi nhánh?',
      message: `"${branch.name}" sẽ bị xóa vĩnh viễn. Hành động này không thể hoàn tác.`,
      confirmLabel: 'Xóa', cancelLabel: 'Giữ lại', variant: 'danger' });
    if (this.destroyRef.destroyed) return;
    if (!confirmed) { this.deleting.set(false); return; }
    this.api.delete(branch.id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => { this.toast.success('Đã xóa chi nhánh.'); void this.router.navigate(['/branches']); },
      error: () => { this.deleting.set(false); this.toast.error('Không thể xóa chi nhánh. Vui lòng thử lại.'); },
    });
  }
}
