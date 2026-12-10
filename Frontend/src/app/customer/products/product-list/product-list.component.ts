import { Component, ChangeDetectorRef, DestroyRef, inject, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, timer, switchMap, catchError, of, distinctUntilChanged } from 'rxjs';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup } from '@angular/forms';
import {
  Brand,
  Category,
  PageResponse,
  ProductFilter,
  ProductListItem,
} from '../model/product.model';
import { ProductsService } from '../service/products.service';
import { CartService } from '../../cart/service/cart.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-product-list',
  standalone: true,
  imports: [RouterLink, CommonModule, ReactiveFormsModule],
  templateUrl: './product-list.component.html',
  styleUrl: './product-list.component.scss',
})
export class ProductListComponent implements OnInit {
  readonly formatPrice = formatPrice;
  products: PageResponse<ProductListItem> | null = null;
  categories: Category[] = [];
  brands: Brand[] = [];
  loading = false;
  currentPage = 0;

  filterForm: FormGroup;

  sortOptions = [
    { label: 'Phù hợp nhất', value: '' },
    { label: 'Mới nhất', value: 'id,desc' },
    { label: 'Giá tăng dần', value: 'price,asc' },
    { label: 'Giá giảm dần', value: 'price,desc' },
    { label: 'Tên A-Z', value: 'name,asc' },
  ];

  private productsService = inject(ProductsService);
  private route = inject(ActivatedRoute);
  private cart = inject(CartService);
  private toast = inject(ToastService);
  private fb = inject(FormBuilder);
  private destroyRef = inject(DestroyRef);
  private requests = new Subject<{ filter: ProductFilter; delay: number }>();
  private categorySlugFromUrl: string | null = null;
  private categoryFilterInitialized = false;
  protected cdr = inject(ChangeDetectorRef);

  constructor() {
    this.filterForm = this.fb.group({
      search: [''],
      categoryId: [null],
      brandId: [null],
      minPrice: [undefined],
      maxPrice: [undefined],
      sort: [''],
    });
  }

  ngOnInit(): void {
    this.productsService.getCategories().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (c) => {
        this.categories = c;
        this.syncCategoryFilter(this.categorySlugFromUrl);
        this.cdr.markForCheck();
      },
    });
    this.productsService.getBrands().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (b) => {
        this.brands = b;
        this.cdr.markForCheck();
      },
    });
    this.requests.pipe(
      // Cancel the old HTTP request immediately, before waiting for the next keystroke.
      switchMap(({ filter, delay }) => timer(delay).pipe(
        switchMap(() => this.productsService.getProducts(filter)),
        catchError(() => of(null)),
      )),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe(data => {
      this.products = data;
      this.loading = false;
      this.cdr.markForCheck();
    });
    this.filterForm.valueChanges.pipe(
      distinctUntilChanged((a, b) => JSON.stringify(a) === JSON.stringify(b)),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe(() => this.loadProducts(0, 300));
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      this.categorySlugFromUrl = params.get('category');
      this.syncCategoryFilter(this.categorySlugFromUrl);
    });
  }

  private syncCategoryFilter(categorySlug: string | null): void {
    if (categorySlug && this.categories.length === 0) return;

    const selectedCategory = categorySlug
      ? this.categories.find((category) => category.slug === categorySlug)
      : undefined;
    const categoryId = selectedCategory?.id ?? null;
    const categoryControl = this.filterForm.get('categoryId');
    const categoryChanged = categoryControl?.value !== categoryId;

    if (categoryChanged) categoryControl?.setValue(categoryId, { emitEvent: false });
    if (categoryChanged || !this.categoryFilterInitialized) {
      this.categoryFilterInitialized = true;
      this.loadProducts(0);
    }
  }

  loadProducts(page: number = 0, delay = 0): void {
    this.loading = true;
    this.cdr.markForCheck();
    this.currentPage = page;
    const filter: ProductFilter = {
      ...this.filterForm.value,
      search: (this.filterForm.value.search ?? '').trim(),
      page: page,
      size: 12,
    };
    this.requests.next({ filter, delay });
  }

  onFilterChange(): void {
    this.loadProducts(0);
  }

  goToPage(page: number): void {
    this.loadProducts(page);
  }

  addToCart(product: ProductListItem): void {
    this.cart.addItem(product.id, 1);
    this.toast.success(`Đã thêm "${product.name}" vào giỏ hàng!`);
  }

  get pages(): number[] {
    const total = this.products?.totalPages ?? 0;
    return Array.from({ length: total }, (_, i) => i);
  }
}
