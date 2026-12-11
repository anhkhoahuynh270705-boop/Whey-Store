import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DestroyRef, ElementRef, afterNextRender, signal, viewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { from, mergeMap, map, catchError, of } from 'rxjs';
import { ProductsService } from '../../products/service/products.service';
import { WheyIntroComponent } from '../../../shared/whey-intro/whey-intro.component';
import { WheyProcessComponent } from '../../../shared/whey-process/whey-process.component';
import { ProductListItem } from '../../products/model/product.model';
import { CartService } from '../../cart/service/cart.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [RouterLink, CommonModule, WheyIntroComponent, WheyProcessComponent],
  templateUrl: './home.component.html',
  styleUrl: './home.component.scss',
})
export class HomeComponent implements OnInit {
  readonly statProgress = signal(0);
  private statFrame = 0;
  private destroyRef = inject(DestroyRef);

  private statsSection = viewChild.required<ElementRef<HTMLElement>>('statsSection');
  private statsObserver?: IntersectionObserver;
  private statsStarted = false;

  constructor() {
    afterNextRender(() => {
      if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
        this.statProgress.set(1);
        return;
      }
      if (typeof IntersectionObserver === 'undefined') {
        this.startStatAnimation();
        return;
      }
      this.statsObserver = new IntersectionObserver(
        (entries) => {
          if (entries.some((entry) => entry.isIntersecting && entry.intersectionRatio >= 0.3)) {
            this.startStatAnimation();
            this.statsObserver?.disconnect();
          }
        },
        { threshold: 0.3 },
      );
      this.statsObserver.observe(this.statsSection().nativeElement);
    });
    this.destroyRef.onDestroy(() => {
      cancelAnimationFrame(this.statFrame);
      this.statsObserver?.disconnect();
    });
  }

  private startStatAnimation(): void {
    if (this.statsStarted) return;
    this.statsStarted = true;
    const start = performance.now();
    const animate = (now: number) => {
      const elapsed = Math.min((now - start) / 1600, 1);
      this.statProgress.set(1 - Math.pow(1 - elapsed, 3));
      if (elapsed < 1) this.statFrame = requestAnimationFrame(animate);
    };
    this.statFrame = requestAnimationFrame(animate);
  }

  get productCount(): number {
    return Math.round(500 * this.statProgress());
  }
  get brandCount(): number {
    return Math.round(50 * this.statProgress());
  }
  get customerCount(): string {
    return (10 * this.statProgress()).toFixed(1).replace(/\.0$/, '');
  }

  readonly formatPrice = formatPrice;
  featured: ProductListItem[] = [];
  readonly categoryFallback = '/banner/banner.png';
  categories: { id: number; name: string; slug: string; image: string }[] = [];

  private productsService = inject(ProductsService);
  private cart = inject(CartService);
  private toast = inject(ToastService);
  protected cdr = inject(ChangeDetectorRef);

  ngOnInit(): void {
    this.productsService.getProducts({ size: 8, sort: 'id,desc' }).subscribe({
      next: (p) => {
        this.featured = p.content;
        this.cdr.markForCheck();
      },
      error: () => {
        this.cdr.markForCheck();
      },
    });

    this.productsService
      .getCategories()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (cats) => {
          this.categories = cats.map((c) => ({
            id: c.id,
            name: c.name,
            slug: c.slug,
            image: this.categoryFallback,
          }));
          this.loadCategoryImages();
          this.cdr.markForCheck();
        },
        error: () => {
          this.cdr.markForCheck();
        },
      });
  }

  private loadCategoryImages(): void {
    from(this.categories)
      .pipe(
        mergeMap(
          (category) =>
            this.productsService
              .getProducts({ categoryId: category.id, size: 8, sort: 'id,desc' })
              .pipe(
                map((page) => ({
                  category,
                  image:
                    page.content.find((product) => !!product.primaryImage)?.primaryImage ||
                    this.categoryFallback,
                })),
                catchError(() => of({ category, image: this.categoryFallback })),
              ),
          4,
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(({ category, image }) => {
        category.image = image;
        this.cdr.markForCheck();
      });
  }

  onCategoryImageError(event: Event): void {
    const image = event.target as HTMLImageElement;
    if (image.getAttribute('src') !== this.categoryFallback) image.src = this.categoryFallback;
  }

  addToCart(product: ProductListItem): void {
    this.cart.addItem(product.id, 1);
    this.toast.success(`Đã thêm "${product.name}" vào giỏ hàng!`);
  }
}
