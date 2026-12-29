import { CommonModule } from '@angular/common';
import { Component, Input, OnChanges, SimpleChanges } from '@angular/core';
import { Product } from './product.model';
import { localMediaAssetUrl, mediaAssetUrl } from './media-url';

interface ProductImageCrop {
  sheet: string;
  index: number;
}

const QUICK_CATALOG_IMAGE_ORDER: Record<string, string[]> = {
  'grocery-kitchen': [
    'farm-fresh-bananas', 'sona-masoori-rice', 'creamy-dairy-milk', 'daily-wheat-bread', 'groundnut-cooking-oil',
    'crunchy-almond-granola', 'farm-eggs-six-pack', 'fragrant-garam-masala', 'garden-fresh-spinach', 'ruby-red-tomatoes',
  ],
  'snacks-drinks': [
    'classic-salted-chips', 'choco-chip-cookies', 'sparkling-lemon-drink', 'mango-fruit-juice', 'roasted-arabica-coffee',
    'masala-instant-noodles', 'smooth-milk-chocolate', 'multigrain-crackers', 'salted-popcorn', 'vanilla-ice-cream',
  ],
  'household-essentials': [
    'fresh-linen-laundry-liquid', 'citrus-surface-cleaner', 'soft-facial-tissues', 'clear-storage-box', 'warm-led-bulb',
    'ruled-notebook-set', 'gentle-dishwashing-liquid', 'kitchen-paper-towels', 'jasmine-floor-cleaner', 'closet-hanger-pack',
  ],
  'other-categories': [
    'everyday-cotton-tshirt', 'casual-canvas-sneakers', 'commuter-backpack', 'plush-bear-toy', 'training-football',
    'adult-dog-food', 'steel-water-bottle', 'classic-slim-wallet', 'soft-cotton-towel-set', 'travel-neck-pillow',
  ],
  'electronics-technology': [
    'mini-bluetooth-speaker', 'ergonomic-wireless-mouse', 'fast-wall-charger', 'braided-usb-c-cable', 'hd-webcam',
    'compact-usb-c-hub', 'pocket-ssd-drive', 'clip-on-desk-light', 'quiet-wireless-keyboard', 'magnetic-phone-stand',
  ],
};

const PRODUCT_IMAGE_CROPS = new Map<string, ProductImageCrop>(
  Object.entries(QUICK_CATALOG_IMAGE_ORDER).flatMap(([sheet, slugs]) =>
    slugs.map((slug, index) => [slug, { sheet, index }] as const),
  ),
);

@Component({
  selector: 'nova-product-image',
  standalone: true,
  imports: [CommonModule],
  template: `
    @if (useUploadedImage) {
      <img class="product-photo" [src]="resolvedImageUrl" [alt]="resolvedAlt" loading="lazy" decoding="async" (error)="onProductImageError()">
    } @else if (crop; as imageCrop) {
      <span class="quick-product-photo" role="img" [attr.aria-label]="resolvedAlt">
        <img aria-hidden="true" alt="" loading="lazy" decoding="async" [src]="cropLocalOnly ? imageCrop.localUrl : imageCrop.url"
          [style.left]="imageCrop.left" [style.top]="imageCrop.top" (error)="onCropError(imageCrop)">
      </span>
    } @else if (showProductImage) {
      <img class="product-photo" [src]="resolvedImageUrl" [alt]="resolvedAlt" loading="lazy" decoding="async" (error)="onProductImageError()">
    } @else {
      <span class="product-image-fallback" role="img" [attr.aria-label]="resolvedAlt">
        <span aria-hidden="true">{{ fallbackIcon }}</span>
        <small>Image unavailable</small>
      </span>
    }
  `,
  styleUrl: './product-image.component.css',
})
export class ProductImageComponent implements OnChanges {
  @Input({ required: true }) product!: Product;
  @Input() altText = '';
  private failedImageUrl = '';
  private imageLocalOnly = false;
  cropLocalOnly = false;
  private cropFailed = false;

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['product']) {
      this.failedImageUrl = '';
      this.imageLocalOnly = false;
      this.cropLocalOnly = false;
      this.cropFailed = false;
    }
  }

  get resolvedAlt(): string {
    return this.altText || this.product?.imageAltText || this.product?.name || 'Product image';
  }

  get resolvedImageUrl(): string {
    return this.imageLocalOnly ? localMediaAssetUrl(this.product?.imageUrl) : mediaAssetUrl(this.product?.imageUrl);
  }

  get showProductImage(): boolean {
    return Boolean(this.product?.id >= 0 && this.resolvedImageUrl && this.resolvedImageUrl !== this.failedImageUrl);
  }

  get useUploadedImage(): boolean {
    return this.showProductImage && (!this.product?.imageIllustrative || !this.crop);
  }

  get fallbackIcon(): string {
    const category = this.product?.category?.toLowerCase() ?? '';
    if (category.includes('beauty') || category.includes('skin') || category.includes('hair')) return '✦';
    if (category.includes('electronic') || category.includes('audio') || category.includes('tech')) return '⌁';
    if (category.includes('toy') || category.includes('sport')) return '◉';
    return '◇';
  }

  onProductImageError(): void {
    const local = localMediaAssetUrl(this.product?.imageUrl);
    if (!this.imageLocalOnly && local && local !== this.resolvedImageUrl) this.imageLocalOnly = true;
    else this.failedImageUrl = this.resolvedImageUrl;
  }

  onCropError(crop: { url: string; localUrl: string }): void {
    if (!this.cropLocalOnly && crop.url !== crop.localUrl) this.cropLocalOnly = true;
    else this.cropFailed = true;
  }

  get crop(): { url: string; localUrl: string; left: string; top: string } | null {
    if (this.cropFailed || !this.product?.imageIllustrative) return null;
    const productCrop = this.product.slug ? PRODUCT_IMAGE_CROPS.get(this.product.slug) : undefined;
    if (!productCrop) return null;
    // Uploaded images must take precedence over the original sample artwork.
    const expectedSampleUrl = `/assets/products/quick-catalog/${this.product.slug}.svg`;
    if (this.product.id >= 0 && this.product.imageUrl !== expectedSampleUrl) return null;

    const column = productCrop.index % 5;
    const row = Math.floor(productCrop.index / 5);
    const localUrl = `/assets/products/quick-catalog/original-sheets/${productCrop.sheet}.png`;
    return { url: mediaAssetUrl(localUrl), localUrl, left: `-${column * 100}%`, top: `-${row * 100}%` };
  }
}
