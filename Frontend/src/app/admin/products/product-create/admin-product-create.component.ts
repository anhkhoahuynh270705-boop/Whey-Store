import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { ReactiveFormsModule, FormBuilder, FormGroup, FormArray, Validators } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { Brand, Category } from '../model/product.model';
import { ImgCountPipe } from '../helper/img-count.pipe';
import { AdminProductsService } from '../service/products.service';
import { AdminInventoryService } from '../../inventory/service/inventory.service';
import { ToastService } from '../../../shared/toast/service/toast.service';

@Component({
  selector: 'app-admin-product-create',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, ImgCountPipe],
  templateUrl: './admin-product-create.component.html',
  styleUrl: './admin-product-create.component.scss',
})
export class AdminProductCreateComponent implements OnInit {
  form!: FormGroup;
  categories: Category[] = [];
  brands: Brand[] = [];
  loading = false;
  initLoading = true;

  imageSlots: (string | null)[] = [null, null, null, null];
  uploadingSlots: boolean[] = [false, false, false, false];

  private productsService = inject(AdminProductsService);
  private inventoryService = inject(AdminInventoryService);
  private toast = inject(ToastService);
  private fb = inject(FormBuilder);
  private router = inject(Router);
  protected cdr = inject(ChangeDetectorRef);

  ngOnInit(): void {
    this.buildForm();
    let pending = 2;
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
  }

  private buildForm(): void {
    this.form = this.fb.group({
      name: ['', [Validators.required, Validators.minLength(2)]],
      description: [''],
      categoryId: [null, Validators.required],
      brandId: [null, Validators.required],
      price: [null, [Validators.required, Validators.min(0)]],
      salePrice: [null],
      status: ['ACTIVE', Validators.required],
      variants: this.fb.array([this.newVariant()]),
    });
  }

  get variants(): FormArray {
    return this.form.get('variants') as FormArray;
  }

  newVariant(): FormGroup {
    return this.fb.group({
      flavors: this.fb.array([this.fb.control('', Validators.required)]),
      weights: this.fb.array([this.fb.control(null, [Validators.required, Validators.min(1)])]),
      servingSize: [null],
      sku: ['', Validators.required],
      stock: [0, [Validators.required, Validators.min(0)]],
    });
  }

  getFlavors(variantIndex: number): FormArray {
    return this.variants.at(variantIndex).get('flavors') as FormArray;
  }

  addFlavor(variantIndex: number): void {
    this.getFlavors(variantIndex).push(this.fb.control('', Validators.required));
  }

  removeFlavor(variantIndex: number, flavorIndex: number): void {
    const arr = this.getFlavors(variantIndex);
    if (arr.length > 1) arr.removeAt(flavorIndex);
  }

  getWeights(variantIndex: number): FormArray {
    return this.variants.at(variantIndex).get('weights') as FormArray;
  }

  addWeight(variantIndex: number): void {
    this.getWeights(variantIndex).push(
      this.fb.control(null, [Validators.required, Validators.min(1)]),
    );
  }

  removeWeight(variantIndex: number, weightIndex: number): void {
    const arr = this.getWeights(variantIndex);
    if (arr.length > 1) arr.removeAt(weightIndex);
  }

  addVariant(): void {
    this.variants.push(this.newVariant());
  }

  removeVariant(i: number): void {
    if (this.variants.length > 1) this.variants.removeAt(i);
    else this.toast.warning('Sản phẩm cần ít nhất 1 hương vị / kích thước');
  }

  vf(i: number, field: string) {
    return this.variants.at(i).get(field);
  }

  triggerFilePick(index: number): void {
    (document.getElementById(`img-input-${index}`) as HTMLInputElement)?.click();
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
        this.imageSlots[index] = res.url;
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

  f(name: string) {
    return this.form.get(name);
  }

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading = true;
    const v = this.form.value;
    const firstVariant = v.variants[0];

    const images = this.imageSlots
      .map((url, i) => (url ? { id: null, imageUrl: url, isPrimary: i === 0 } : null))
      .filter(Boolean) as { id: null; imageUrl: string; isPrimary: boolean }[];

    const firstFlavors = (firstVariant.flavors as string[])
      .map((x) => (x ?? '').trim())
      .filter(Boolean);
    const firstWeights = (firstVariant.weights as (number | null)[])
      .map((x) => (x !== null && x !== undefined ? Number(x) : null))
      .filter((x): x is number => x !== null && x > 0);

    const productPayload = {
      name: v.name,
      slug: '',
      description: v.description || null,
      categoryId: Number(v.categoryId),
      brandId: Number(v.brandId),
      price: Number(v.price),
      salePrice: v.salePrice ? Number(v.salePrice) : null,
      weightGrams: firstWeights[0] ?? null,
      weights: firstWeights.length > 0 ? firstWeights.join(', ') : null,
      flavor: firstFlavors.length > 0 ? firstFlavors.join(', ') : null,
      servingSize: firstVariant.servingSize ? Number(firstVariant.servingSize) : null,
      status: v.status,
      images,
    };

    this.productsService.createProduct(productPayload).subscribe({
      next: (product) => {
        const inventoryRequests = v.variants.map((variant: any) =>
          this.inventoryService.createItem(product.id, variant.sku.trim(), Number(variant.stock)),
        );

        forkJoin(inventoryRequests).subscribe({
          next: () => {
            this.loading = false;
            this.toast.success('Tạo sản phẩm và cập nhật kho thành công!');
            this.cdr.markForCheck();
            setTimeout(() => this.router.navigate(['/products', product.id]), 800);
          },
          error: () => {
            this.loading = false;
            this.toast.warning(
              'Sản phẩm đã tạo nhưng có lỗi khi tạo kho — vui lòng kiểm tra lại tồn kho',
            );
            this.cdr.markForCheck();
            setTimeout(() => this.router.navigate(['/products', product.id]), 1200);
          },
        });
      },
      error: (err: any) => {
        this.loading = false;
        this.toast.error(err?.error?.message ?? 'Lỗi khi tạo sản phẩm');
        this.cdr.markForCheck();
      },
    });
  }

  cancel(): void {
    this.router.navigate(['/products']);
  }
}
