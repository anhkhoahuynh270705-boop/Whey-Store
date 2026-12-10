import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, DestroyRef, ElementRef, inject, OnInit, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { Branch, BranchRequest } from '../model/branch.model';
import { AdminBranchService } from '../service/branch.service';
import { ToastService } from '../../../shared/toast/service/toast.service';

@Component({
  selector: 'app-admin-branch-list',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CommonModule, FormsModule, ReactiveFormsModule],
  templateUrl: './admin-branch-list.component.html',
  styleUrl: './admin-branch-list.component.scss',
})
export class AdminBranchListComponent implements OnInit {
  private readonly branchService = inject(AdminBranchService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly fb = inject(FormBuilder);
  private readonly router = inject(Router);

  readonly branches = signal<Branch[]>([]);
  readonly actionDialog = viewChild.required<ElementRef<HTMLDialogElement>>('actionDialog');
  readonly selectedBranch = signal<Branch | null>(null);
  readonly deleting = signal(false);

  openView(branch: Branch): void {
    void this.router.navigate(['/branches', branch.id]);
  }

  openDelete(branch: Branch): void {
    this.selectedBranch.set(branch);
    this.actionDialog().nativeElement.showModal();
  }

  closeAction(): void {
    if (this.deleting()) return;
    this.actionDialog().nativeElement.close();
    this.selectedBranch.set(null);
  }

  cancelAction(event: Event): void {
    event.preventDefault();
    this.closeAction();
  }

  deleteBranch(): void {
    const branch = this.selectedBranch();
    if (!branch || this.deleting()) return;
    this.deleting.set(true);
    this.branchService.delete(branch.id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.branches.update((branches) => branches.filter((item) => item.id !== branch.id));
        this.deleting.set(false);
        this.closeAction();
        this.toast.success('Đã xóa chi nhánh.');
      },
      error: (error: HttpErrorResponse) => {
        this.deleting.set(false);
        this.toast.error(this.apiMessage(error, 'Không thể xóa chi nhánh. Vui lòng thử lại.'));
      },
    });
  }
  readonly loading = signal(true);
  readonly loadError = signal(false);
  readonly editorOpen = signal(false);
  readonly saving = signal(false);
  readonly query = signal('');
  readonly statusFilter = signal('ALL');
  readonly activeCount = computed(() => this.branches().filter((branch) => branch.active).length);
  readonly inactiveCount = computed(() => this.branches().length - this.activeCount());
  readonly filteredBranches = computed(() => {
    const normalizedQuery = this.query().trim().toLocaleLowerCase('vi');
    const status = this.statusFilter();
    return this.branches().filter((branch) => {
      const matchesText = !normalizedQuery ||
        `${branch.code} ${branch.name} ${branch.address} ${branch.phone} ${branch.managerName ?? ''}`
          .toLocaleLowerCase('vi').includes(normalizedQuery);
      const matchesStatus = status === 'ALL' || (status === 'ACTIVE' ? branch.active : !branch.active);
      return matchesText && matchesStatus;
    });
  });

  readonly form = this.fb.nonNullable.group({
    code: ['', [Validators.required, Validators.maxLength(24)]],
    name: ['', [Validators.required, Validators.maxLength(120)]],
    address: ['', [Validators.required, Validators.maxLength(500)]],
    phone: ['', [Validators.required, Validators.maxLength(32)]],
    managerName: ['', Validators.maxLength(120)],
    email: ['', [Validators.email, Validators.maxLength(160)]],
    active: [true],
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(false);
    this.branchService.list().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (branches) => {
        this.branches.set(branches);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.loadError.set(true);
      },
    });
  }

  openCreate(): void {
    this.form.reset({ code: '', name: '', address: '', phone: '', managerName: '', email: '', active: true });
    this.editorOpen.set(true);
  }

  openEdit(branch: Branch): void {
    void this.router.navigate(['/branches', branch.id, 'edit']);
  }

  closeEditor(): void {
    if (this.saving()) return;
    this.editorOpen.set(false);
    this.form.reset();
  }

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const values = this.form.getRawValue();
    const request: BranchRequest = {
      ...values,
      code: values.code.trim().toUpperCase(),
      name: values.name.trim(),
      address: values.address.trim(),
      phone: values.phone.trim(),
      managerName: values.managerName.trim() || null,
      email: values.email.trim() || null,
    };
    this.saving.set(true);
    const request$ = this.branchService.create(request);
    request$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.saving.set(false);
        this.editorOpen.set(false);
        this.toast.success('Đã thêm chi nhánh.');
        this.load();
      },
      error: (error: HttpErrorResponse) => {
        this.saving.set(false);
        this.toast.error(this.apiMessage(error, 'Không thể lưu thông tin chi nhánh.'));
      },
    });
  }

  toggleActive(branch: Branch): void {
    this.branchService.setActive(branch.id, !branch.active)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (updated) => {
          this.branches.update((branches) => branches.map((item) => item.id === updated.id ? updated : item));
          this.toast.success(updated.active ? 'Đã mở hoạt động chi nhánh.' : 'Đã tạm ngừng chi nhánh.');
        },
        error: (error: HttpErrorResponse) => this.toast.error(this.apiMessage(error, 'Không thể cập nhật trạng thái chi nhánh.')),
      });
  }

  private apiMessage(error: HttpErrorResponse, fallback: string): string {
    return typeof error.error?.message === 'string' ? error.error.message : fallback;
  }
}
