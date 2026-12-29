import { ImageFallbackDirective } from './image-fallback.directive';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, EventEmitter, Input, Output, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { StorefrontApiService } from './storefront-api.service';
import { StorefrontSection } from './storefront.model';
import { Brand, Category, Product, StorefrontCampaign } from './product.model';
import { ProductImageComponent } from './product-image.component';
import { ProductAddComponent } from './product-add.component';
import { CategoryImageComponent } from './category-image.component';
import { mediaAssetUrl } from './media-url';
import { categoryArtwork } from './category-art';

export interface StorefrontCategoryGroup {
  root: Category;
  categories: Category[];
}


@Component({
  selector: 'nova-storefront-home',
  standalone: true,
  imports: [ImageFallbackDirective, CommonModule, ProductImageComponent, ProductAddComponent, CategoryImageComponent],
  templateUrl: './storefront-home.component.html',
  styleUrl: './storefront-home.component.css',
})
export class StorefrontHomeComponent {
  private readonly api = inject(StorefrontApiService);
  private readonly router = inject(Router);
  @Input() groups: StorefrontCategoryGroup[] = [];
  @Input() brands: Brand[] = [];
  @Input() selectedBrand = '';
  @Input() campaigns: StorefrontCampaign[] = [];
  @Input() showExtras = false;
  @Output() categorySelected = new EventEmitter<string>();
  @Output() brandSelected = new EventEmitter<string>();
  @Output() advisorSelected = new EventEmitter<void>();
  @Output() productSelected = new EventEmitter<Product>();
  @Output() addToCart = new EventEmitter<Product>();
  readonly sections = signal<StorefrontSection[]>([]);
  readonly loadingSections = signal(false);
  readonly sectionError = signal('');
  readonly failedBrandLogos = signal<Set<number>>(new Set());

  brandDescription(brand: Brand): string {
    const descriptions: Record<string, string> = {
      amul: 'Daily Essentials',
      'nova-sample': 'Demo Brand',
      'swiss-beauty': 'Makeup & Beauty',
    };
    return descriptions[brand.slug] ?? 'Explore products';
  }

  markBrandLogoFailed(id: number): void {
    this.failedBrandLogos.update((ids) => new Set([...ids, id]));
  }

  ngOnInit(): void { if (!this.showExtras) this.loadSections(); }
  loadSections(): void {
    this.loadingSections.set(true); this.sectionError.set('');
    this.api.homepage().subscribe({
      next: sections => { this.sections.set(sections); this.loadingSections.set(false); },
      error: (error: HttpErrorResponse) => {
        // Keep existing navigation available while an older API is being deployed.
        if (error.status === 404 || error.status === 405 || error.status === 403) {
          const nav = (id: number, title: string, slug: string, sectionType: 'SHOP_BY_CATEGORY'|'SHOP_BY_BRAND', displayOrder: number): StorefrontSection =>
            ({id,title,slug,sectionType,selectionMode:'AUTO',displayOrder,active:true,maxProducts:12,layoutType:'CAROUSEL',description:'',configuration:{},products:[]});
          this.sections.set([nav(-1,'Shop by category','shop-by-category','SHOP_BY_CATEGORY',0),nav(-2,'Shop by brand','shop-by-brand','SHOP_BY_BRAND',10)]);
        } else this.sectionError.set('Storefront sections could not be loaded.');
        this.loadingSections.set(false);
      }
    });
  }
  openSection(section: StorefrontSection): void {
    const path = section.configuration?.seeAllPath;
    if (path?.startsWith('/')) { void this.router.navigateByUrl(path); return; }
    if (section.selectionMode === 'CATEGORY' && section.configuration?.targetSlug) {
      this.categorySelected.emit(section.configuration.targetSlug); return;
    }
    void this.router.navigate(['/collections', section.slug]);
  }

  categoryGroupImage(slug: string): string | null {
    return categoryArtwork(slug).fallbackUrl || null;
  }

  categoryImage(category: Category): string | null {
    return category.imageUrl || this.categoryGroupImage(category.slug);
  }

  categoryBackground(category: Category): string {
    return category.imageUrl ? `url("${mediaAssetUrl(category.imageUrl)}")` : `url("${this.categorySpriteUrl(category.slug)}")`;
  }

  mediaUrl(value: string | null | undefined): string { return mediaAssetUrl(value); }

  categorySpriteUrl(categorySlug: string): string { return categoryArtwork(categorySlug).spriteUrl; }

  categorySpriteIndex(categorySlug: string): number { return categoryArtwork(categorySlug).spriteIndex; }

  categorySymbol(slug: string): string {
    const symbols: Record<string, string> = {
      'vegetables-fruits': '🥕', 'atta-rice-dal': '🍚', 'oil-ghee-masala': '🫙', 'dairy-bread-eggs': '🥛',
      'bakery-biscuits': '🥐', 'dry-fruits-cereals': '🥜', 'chicken-meat-fish': '🍗', kitchenware: '🍳',
      'chips-namkeen': '🍟', 'sweets-chocolates': '🍫', 'drinks-juices': '🧃', 'tea-coffee-health-drinks': '☕',
      'instant-food': '🍜', 'sauces-spreads': '🥫', 'frozen-food': '🧊', 'ice-cream': '🍦',
      'bath-body': '🧼', 'hair-care': '💇', 'skin-face': '🧴', 'beauty-cosmetics': '💄', 'feminine-hygiene': '🌸',
      'baby-care': '🍼', 'health-pharma': '💊', 'sexual-wellness': '💜', 'home-lifestyle': '🏠',
      'cleaners-supplies': '🧽', electronics: '📱', 'stationery-games': '✏️', fashion: '👕', footwear: '👟',
      accessories: '👜', toys: '🧸', sports: '⚽', 'pet-supplies': '🐾', automotive: '🚗', audio: '🎧',
      workspace: '💻', home: '🛋️', wearables: '⌚', everyday: '📦',
    };
    return symbols[slug] ?? '🛍️';
  }

  categoryTone(index: number): string {
    return `tone-${index % 6}`;
  }

  brandInitials(name: string): string {
    return name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]).join('').toUpperCase();
  }

  formatProductPrice(product: Product): string {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: product.currency, maximumFractionDigits: 0 }).format(product.price);
  }
}
