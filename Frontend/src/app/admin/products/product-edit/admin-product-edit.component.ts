import { TechnicalIdDirective } from '../../../shared/sensitive/id-visibility/technical-id.directive';
import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { ReactiveFormsModule, FormBuilder, FormGroup, FormArray, Validators } from '@angular/forms';
import { Brand, Category, Product } from '../model/product.model';
import { ImgCountPipe } from '../helper/img-count.pipe';
import { AdminProductsService } from '../service/products.service';
import { ToastService } from '../../../shared/toast/service/toast.service';

@Component({
  selector: 'app-admin-product-edit',
  standalone: true,
  imports: [TechnicalIdDirective, CommonModule, ReactiveFormsModule, ImgCountPipe],
  templateUrl: './admin-product-edit.component.html',
  styleUrl: './admin-product-edit.component.scss',
})
export class AdminProductEditComponent implements OnInit {
  form!: FormGroup;
  product: Product | null = null;
  categories: Category[] = [];
  brands: Brand[] = [];
  initLoading = true;
  saving = false;
  imageSlots: ({ id: number | null; url: string } | null)[] = [null, null, null, null];
  uploadingSlots: boolean[] = [false, false, false, false];

  private productsService = inject(AdminProductsService);
  private toast = inject(ToastService);
  private fb = inject(FormBuilder);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  protected cdr = inject(ChangeDetectorRef);

  ngOnInit(): void {
    this.buildForm();
    const id = Number(this.route.snapshot.paramMap.get('id'));

    let pending = 3;
    const done = () => {
      if (--pending === 0) {
        this.initLoading = false;
        this.cdr.markForCheck();
      }
    };

    this.productsService.getCategories().subscribe({
      next: (c) => {
        this.categories = c;
        done();
      },
      error: done,
    });
    this.productsService.getBrands().subscribe({
      next: (b) => {
        this.brands = b;
        done();
      },
      error: done,
    });

    this.productsService.getProductById(id).subscribe({
      next: (p: Product) => {
        this.product = p;
        this.form.patchValue({
          name: p.name,
          description: p.description,
          categoryId: p.categoryId != null ? Number(p.categoryId) : null,
          brandId: p.brandId != null ? Number(p.brandId) : null,
          price: p.price,
          salePrice: p.salePrice,
          servingSize: p.servingSize,
          status: p.status,
        });

        const flavorList = p.flavor
          ? p.flavor
              .split(',')
              .map((s) => s.trim())
              .filter(Boolean)
          : [''];
        this.flavors.clear();
        flavorList.forEach((fl) => this.flavors.push(this.fb.control(fl)));

        const parsedWeights = p.weights
          ? p.weights
              .split(',')
              .map((s) => Number(s.trim()))
              .filter((n) => !Number.isNaN(n) && n > 0)
          : [];
        const weightList: (number | null)[] =
          parsedWeights.length > 0
            ? parsedWeights
            : p.weightGrams != null
              ? [p.weightGrams]
              : [null];
        this.weights.clear();
        weightList.forEach((w) => this.weights.push(this.fb.control(w, Validators.min(1))));

        const sorted = [...(p.images ?? [])].sort((a, b) =>
          a.isPrimary === b.isPrimary ? 0 : a.isPrimary ? -1 : 1,
        );
        sorted.slice(0, 4).forEach((img, i) => {
          this.imageSlots[i] = { id: img.id, url: img.imageUrl };
        });

        done();
      },
      error: () => {
        this.toast.error('Không tải được thông tin sản phẩm');
        done();
      },
    });
  }

  private buildForm(): void {
    this.form = this.fb.group({
      name: ['', [Validators.required, Validators.minLength(2)]],
      description: [''],
      categoryId: [null, Validators.required],
      brandId: [null, Validators.required],
      price: [null, [Validators.required, Validators.min(0)]],
      salePrice: [null],
      flavors: this.fb.array([this.fb.control('')]),
      weights: this.fb.array([this.fb.control(null, Validators.min(1))]),
      servingSize: [null],
      status: ['ACTIVE', Validators.required],
    });
  }

  f(name: string) {
    return this.form.get(name);
  }

  get flavors(): FormArray {
    return this.form.get('flavors') as FormArray;
  }

  addFlavor(): void {
    this.flavors.push(this.fb.control(''));
  }

  removeFlavor(index: number): void {
    if (this.flavors.length > 1) this.flavors.removeAt(index);
  }

  get weights(): FormArray {
    return this.form.get('weights') as FormArray;
  }

  addWeight(): void {
    this.weights.push(this.fb.control(null, Validators.min(1)));
  }

  removeWeight(index: number): void {
    if (this.weights.length > 1) this.weights.removeAt(index);
  }

  triggerFilePick(index: number): void {
    const input = document.getElementById(`img-input-${index}`) as HTMLInputElement;
    input?.click();
  }

  onFilePicked(event: Event, index: number): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      this.toast.error('Chỉ chấp nhận file ảnh');
      return;
    }
    if (file.size > 10 * 1024 * 1024) {
      this.toast.error('Kích thước ảnh tối đa là 10MB');
      return;
    }
    this.uploadingSlots[index] = true;
    this.cdr.markForCheck();
    this.productsService.uploadImage(file).subscribe({
      next: (res) => {
        const existingId = this.imageSlots[index]?.id ?? null;
        this.imageSlots[index] = { id: existingId, url: res.url };
        this.uploadingSlots[index] = false;
        this.toast.success('Đã tải ảnh lên Cloudinary');
        this.cdr.markForCheck();
      },
      error: () => {
        this.uploadingSlots[index] = false;
        this.cdr.markForCheck();
      },
    });
  }

  removeImage(index: number, event: MouseEvent): void {
    event.stopPropagation();
    this.imageSlots[index] = null;
    this.cdr.markForCheck();
  }

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if (!this.product) return;
    this.saving = true;
    const v = this.form.value;

    const images = this.imageSlots
      .map((slot, i) => (slot ? { id: slot.id, imageUrl: slot.url, isPrimary: i === 0 } : null))
      .filter(Boolean) as { id: number | null; imageUrl: string; isPrimary: boolean }[];

    const flavorList = (v.flavors as string[]).map((x) => (x ?? '').trim()).filter(Boolean);
    const weightList = (v.weights as (number | null)[])
      .map((x) => (x !== null && x !== undefined ? Number(x) : null))
      .filter((x): x is number => x !== null && x > 0);

    const payload = {
      name: v.name,
      slug: this.product.slug ?? '',
      description: v.description || null,
      categoryId: Number(v.categoryId),
      brandId: Number(v.brandId),
      price: Number(v.price),
      salePrice: v.salePrice ? Number(v.salePrice) : null,
      weightGrams: weightList[0] ?? null,
      weights: weightList.length > 0 ? weightList.join(', ') : null,
      flavor: flavorList.length > 0 ? flavorList.join(', ') : null,
      servingSize: v.servingSize ? Number(v.servingSize) : null,
      status: v.status,
      images,
    };

    this.productsService.updateProduct(this.product.id, payload).subscribe({
      next: () => {
        this.saving = false;
        this.toast.success('Cập nhật sản phẩm thành công!');
        this.cdr.markForCheck();
        setTimeout(() => this.router.navigate(['/products', this.product!.id]), 1000);
      },
      error: (err: any) => {
        this.saving = false;
        this.toast.error(err?.error?.message ?? 'Lỗi khi lưu');
        this.cdr.markForCheck();
      },
    });
  }

  cancel(): void {
    this.router.navigate(['/products', this.product?.id ?? '']);
  }

  goList(): void {
    this.router.navigate(['/products']);
  }
}
