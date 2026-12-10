import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { of, Subject } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AdminBranchListComponent } from './admin-branch-list.component';
import { AdminBranchService } from '../service/branch.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { Branch } from '../model/branch.model';

describe('branch view and deletion', () => {
  const branch: Branch = { id: 7, code: 'HN01', name: 'Ha Noi', address: 'Address', phone: '0123456789', managerName: null, email: null, active: true, createdAt: '2026-12-01T08:00:00', updatedAt: '2026-12-01T08:00:00' };
  const service = { list: vi.fn(), get: vi.fn(), delete: vi.fn() };
  const toast = { success: vi.fn(), error: vi.fn() };
  const router = { navigate: vi.fn() };
  beforeEach(() => {
    vi.resetAllMocks();
    service.list.mockReturnValue(of([branch]));
    service.get.mockReturnValue(of({ ...branch, address: 'Latest address' }));
    TestBed.configureTestingModule({ providers: [
      { provide: Router, useValue: router },
      { provide: AdminBranchService, useValue: service },
      { provide: ToastService, useValue: toast },
    ] });
  });
  afterEach(() => TestBed.resetTestingModule());
  function setup() {
    const fixture = TestBed.createComponent(AdminBranchListComponent);
    fixture.detectChanges();
    const dialog: HTMLDialogElement = fixture.nativeElement.querySelector('dialog');
    dialog.showModal = vi.fn();
    dialog.close = vi.fn();
    return { fixture, component: fixture.componentInstance, dialog };
  }
  it('opens the detail and edit pages', () => {
    const { component } = setup();
    component.openView(branch);
    expect(router.navigate).toHaveBeenCalledWith(['/branches', 7]);
    component.openEdit(branch);
    expect(router.navigate).toHaveBeenCalledWith(['/branches', 7, 'edit']);
    expect(service.delete).not.toHaveBeenCalled();
  });
  it('cancelling confirmation does not delete', () => {
    const { component, dialog } = setup();
    component.openDelete(branch);
    component.closeAction();
    expect(service.delete).not.toHaveBeenCalled();
    expect(dialog.close).toHaveBeenCalledOnce();
    expect(component.branches()).toEqual([branch]);
  });
  it('blocks duplicate requests and removes a row only after success', () => {
    const response = new Subject<void>();
    service.delete.mockReturnValue(response);
    const { component } = setup();
    component.openDelete(branch);
    component.deleteBranch();
    component.deleteBranch();
    expect(service.delete).toHaveBeenCalledTimes(1);
    expect(component.branches()).toEqual([branch]);
    response.next(); response.complete();
    expect(component.branches()).toEqual([]);
    expect(component.activeCount()).toBe(0);
    expect(component.deleting()).toBe(false);
  });
  it('preserves the row and allows retry after an API failure', () => {
    const response = new Subject<void>();
    service.delete.mockReturnValue(response);
    const { component } = setup();
    component.openDelete(branch);
    component.deleteBranch();
    response.error(new HttpErrorResponse({ status: 500 }));
    expect(component.branches()).toEqual([branch]);
    expect(component.selectedBranch()).toEqual(branch);
    expect(component.deleting()).toBe(false);
    expect(toast.error).toHaveBeenCalledOnce();
  });
});
