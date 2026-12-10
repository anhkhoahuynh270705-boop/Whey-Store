import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { of, Subject } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AdminBranchEditComponent } from './admin-branch-edit.component';
import { AdminBranchService } from '../service/branch.service';
import { ToastService } from '../../../shared/toast/service/toast.service';

describe('branch edit page', () => {
  const branch = { id: 7, code: 'HN01', name: 'Ha Noi', address: 'Address', phone: '0123456789', managerName: null, email: null, active: true };
  const api = { get: vi.fn(), update: vi.fn() };
  beforeEach(() => {
    vi.resetAllMocks(); api.get.mockReturnValue(of(branch));
    TestBed.configureTestingModule({ providers: [provideRouter([]),
      { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: '7' }) } } },
      { provide: AdminBranchService, useValue: api },
      { provide: ToastService, useValue: { success: vi.fn(), error: vi.fn() } },
    ] });
  });
  afterEach(() => TestBed.resetTestingModule());
  it('loads the existing branch, saves trimmed fields and returns to details', () => {
    const fixture = TestBed.createComponent(AdminBranchEditComponent);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture.detectChanges();
    expect(api.get).toHaveBeenCalledWith(7);
    const component = fixture.componentInstance;
    component.form.controls.name.setValue(' Updated ');
    const response = new Subject<any>(); api.update.mockReturnValue(response);
    component.save(); component.save();
    expect(api.update).toHaveBeenCalledTimes(1);
    const { id, ...fields } = branch;
    expect(api.update).toHaveBeenCalledWith(id, { ...fields, name: 'Updated' });
    response.next(branch); response.complete();
    expect(navigate).toHaveBeenCalledWith(['/branches', 7]);
  });
  it('rejects blank required fields without calling the API', () => {
    const fixture = TestBed.createComponent(AdminBranchEditComponent); fixture.detectChanges();
    fixture.componentInstance.form.controls.name.setValue('   ');
    fixture.componentInstance.save();
    expect(api.update).not.toHaveBeenCalled();
    expect(fixture.componentInstance.form.controls.name.touched).toBe(true);
  });
});
