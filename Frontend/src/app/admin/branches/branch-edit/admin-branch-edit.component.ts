import { ChangeDetectionStrategy, Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AdminBranchService } from '../service/branch.service';
import { Branch } from '../model/branch.model';
import { ToastService } from '../../../shared/toast/service/toast.service';

@Component({
  selector: 'app-admin-branch-edit', standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CommonModule, RouterLink, ReactiveFormsModule],
  templateUrl: './admin-branch-edit.component.html',
  styleUrls: ['../../products/product-edit/admin-product-edit.component.scss', '../branch-page.scss'],
})
export class AdminBranchEditComponent implements OnInit {
  private readonly api = inject(AdminBranchService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly toast = inject(ToastService);
  private readonly fb = inject(FormBuilder);
  readonly branch = signal<Branch | null>(null);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly form = this.fb.nonNullable.group({
    code: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(24)]],
    name: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(120)]],
    address: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(500)]],
    phone: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(32)]],
    managerName: ['', Validators.maxLength(120)],
    email: ['', [Validators.email, Validators.maxLength(160)]], active: [true],
  });
  ngOnInit(): void { this.load(); }
  load(): void {
    this.loading.set(true);
    this.api.get(Number(this.route.snapshot.paramMap.get('id'))).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: branch => {
        this.branch.set(branch);
        this.form.reset({ ...branch, managerName: branch.managerName ?? '', email: branch.email ?? '' });
        this.loading.set(false);
      },
      error: () => { this.branch.set(null); this.loading.set(false); },
    });
  }
  cancel(): void { if (!this.saving()) void this.router.navigate(['/branches', this.branch()!.id]); }
  save(): void {
    const branch = this.branch();
    if (!branch || this.saving()) return;
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const v = this.form.getRawValue();
    this.saving.set(true);
    this.api.update(branch.id, { ...v, code: v.code.trim().toUpperCase(), name: v.name.trim(),
      address: v.address.trim(), phone: v.phone.trim(), managerName: v.managerName.trim() || null, email: v.email.trim() || null,
    }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => { this.saving.set(false); this.toast.success('Đã cập nhật chi nhánh.'); void this.router.navigate(['/branches', branch.id]); },
      error: error => { this.saving.set(false); this.toast.error(typeof error.error?.message === 'string' ? error.error.message : 'Không thể lưu chi nhánh. Vui lòng thử lại.'); },
    });
  }
}
