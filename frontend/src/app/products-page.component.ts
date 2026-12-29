import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AppComponent } from './app.component';
import type { AdminProduct, AdminProductImageDraft, AdminProductImageSourceType } from './product.model';
import { ProductImageComponent } from './product-image.component';
import { ProductVisibilityControlsComponent } from './product-visibility-controls.component';
import { StorefrontApiService } from './storefront-api.service';
import { defaultPlacement, ProductPlacement } from './storefront.model';

@Component({
  selector: 'nova-products-admin-page',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, ProductImageComponent, ProductVisibilityControlsComponent],
  templateUrl: './products-page.component.html',
})
export class AdminProductsPageComponent {
  readonly admin = inject(AppComponent);
  private readonly storefront = inject(StorefrontApiService);
  readonly placement = signal<ProductPlacement>(defaultPlacement());
  readonly placementLoading = signal(false);
  readonly placementReady = signal(false);
  readonly placementSupported = signal(false);
  ngOnInit(): void {
    this.storefront.sections().subscribe({
      next:()=>{this.placementSupported.set(true);this.placementReady.set(true);},
      error:()=>{this.formValidationError.set('Placement controls require the updated backend and V36 database migration.');}
    });
  }
  readonly previewImage = signal('');
  private previewObjectUrl = '';
  readonly productFormOpen = signal(false);
  readonly draggingProductImageId = signal<number | null>(null);
  readonly draggingNewProductImage = signal(false);
  readonly pendingNewProductImage = signal<File | null>(null);
  readonly formValidationError = signal('');
  readonly newProductImageSourceType = signal<AdminProductImageSourceType | ''>('');
  readonly newProductImageSourceReference = signal('');
  readonly newProductImageRightsConfirmed = signal(false);
  private lastGeneratedSlug = '';
  onProductImageDragOver(event: DragEvent, productId: number): void {
    event.preventDefault();
    if (this.admin.imageUploadBusyId() !== productId) this.draggingProductImageId.set(productId);
  }

  onProductImageDragLeave(event: DragEvent, productId: number): void {
    const target = event.currentTarget;
    if (target instanceof HTMLElement && event.relatedTarget instanceof Node && target.contains(event.relatedTarget)) return;
    if (this.draggingProductImageId() === productId) this.draggingProductImageId.set(null);
  }

  onProductImageDrop(event: DragEvent, product: AdminProduct): void {
    event.preventDefault();
    event.stopPropagation();
    this.draggingProductImageId.set(null);
    const file = event.dataTransfer?.files?.item(0) ?? null;
    if (file) this.admin.uploadAdminProductImageFile(product, file);
  }

  onNewProductImageDragOver(event: DragEvent): void {
    event.preventDefault();
    this.draggingNewProductImage.set(true);
  }

  onNewProductImageDragLeave(event: DragEvent): void {
    const target = event.currentTarget;
    if (target instanceof HTMLElement && event.relatedTarget instanceof Node && target.contains(event.relatedTarget)) return;
    this.draggingNewProductImage.set(false);
  }

  onNewProductImageDrop(event: DragEvent): void {
    event.preventDefault();
    this.draggingNewProductImage.set(false);
    this.setNewProductImage(event.dataTransfer?.files?.item(0) ?? null);
  }

  onNewProductImageSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.setNewProductImage(input.files?.item(0) ?? null);
    input.value = '';
  }

  setNewProductImage(file: File | null): void {
    if (!file) return;
    if (file.size > 5 * 1024 * 1024 || !['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      this.admin.adminError.set('Choose a JPEG, PNG, or WebP image up to 5 MB.');
      return;
    }
    this.admin.adminError.set('');
    if (this.previewObjectUrl) URL.revokeObjectURL(this.previewObjectUrl);
    this.previewObjectUrl = URL.createObjectURL(file);
    this.previewImage.set(this.previewObjectUrl);
    this.pendingNewProductImage.set(file);
  }

  clearNewProductImage(): void {
    if (this.previewObjectUrl) URL.revokeObjectURL(this.previewObjectUrl);
    this.previewObjectUrl = '';
    this.previewImage.set('');
    this.pendingNewProductImage.set(null);
    this.newProductImageSourceType.set('');
    this.newProductImageSourceReference.set('');
    this.newProductImageRightsConfirmed.set(false);
  }

  newProductImageDraft(): AdminProductImageDraft | null {
    const file = this.pendingNewProductImage();
    if (!file) return null;
    return {
      file,
      altText: this.admin.adminProductForm().name.trim(),
      sourceType: this.newProductImageSourceType(),
      sourceReference: this.newProductImageSourceReference().trim(),
      rightsConfirmed: this.newProductImageRightsConfirmed(),
    };
  }

  updateProductName(value: string): void {
    this.admin.updateAdminProductForm('name', value);
    if (this.admin.editingAdminProductId() !== null) return;

    const currentSlug = this.admin.adminProductForm().slug;
    if (!currentSlug || currentSlug === this.lastGeneratedSlug) {
      const slug = value.normalize('NFKD').replace(/[\u0300-\u036f]/g, '')
        .toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '').slice(0, 140).replace(/-+$/g, '');
      this.admin.updateAdminProductForm('slug', slug);
      this.lastGeneratedSlug = slug;
    }
  }

  saveProduct(form: NgForm): void {
    if (!form.valid) {
      form.control.markAllAsTouched();
      const fieldNames: Record<string, string> = {
        catalogName: 'Product name', catalogBrand: 'Brand', catalogCategory: 'Category',
        catalogPrice: 'Price', catalogStock: 'Available stock',
        catalogPriceSource: 'Verified price source', catalogDescription: 'Description',
      };
      const missing = Object.entries(fieldNames)
        .filter(([control]) => form.controls[control]?.invalid)
        .map(([, label]) => label);
      const brandHint = form.controls['catalogBrand']?.invalid
        ? ' Add or activate the brand in Categories & brands if it is not listed.' : '';
      this.formValidationError.set(`Product not saved. Complete: ${missing.join(', ')}.${brandHint}`);
      requestAnimationFrame(() => {
        const firstInvalid = document.querySelector<HTMLElement>('#admin-product-form [name].ng-invalid');
        firstInvalid?.focus();
        firstInvalid?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      });
      return;
    }
    if (!this.admin.adminProductForm().slug) {
      this.formValidationError.set('Add a product name with letters or numbers so NOVA can create its product URL.');
      document.querySelector<HTMLInputElement>('[name="catalogName"]')?.focus();
      return;
    }
    if (!this.placementReady() || this.placementLoading()) return;
    const imageDraft = this.newProductImageDraft();
    if (imageDraft && this.placement().publicationStatus === 'PUBLISHED') {
      this.formValidationError.set('Save the new image as a draft, approve it in Image & rights, then publish the product.');
      return;
    }
    if (imageDraft && (!imageDraft.sourceType || !imageDraft.sourceReference || !imageDraft.rightsConfirmed)) {
      this.formValidationError.set('Product not saved. For the attached image, choose a source type, add a source or rights reference, and confirm NOVA may publish it.');
      document.querySelector<HTMLElement>('.admin-new-image-provenance')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      return;
    }
    this.formValidationError.set('');
    this.admin.saveAdminProduct(imageDraft, () => this.clearNewProductImage(), this.placement());
  }

  toggleProductForm(): void {
    this.productFormOpen.update((open) => !open);
    if (this.productFormOpen() && this.admin.editingAdminProductId() === null) this.placement.set(defaultPlacement());
  }

  editProduct(product: AdminProduct): void {
    this.clearNewProductImage();
    this.previewImage.set(product.imageUrl ? this.admin.mediaUrl(product.imageUrl) : '');
    this.admin.editAdminProduct(product);
    this.placementReady.set(false);
    this.placementLoading.set(true);
    this.storefront.placement(product.id).subscribe({
      next: value => { this.placement.set(value); this.placementReady.set(true); this.placementLoading.set(false); },
      error: () => { this.placementLoading.set(false); this.formValidationError.set('Could not load placement settings. Reopen the product to retry.'); }
    });
    this.productFormOpen.set(true);
    requestAnimationFrame(() => document.getElementById('admin-product-form')?.scrollIntoView({ behavior: 'smooth', block: 'start' }));
  }

  cancelProductEdit(): void {
    this.clearNewProductImage();
    this.admin.resetAdminProductForm();
    this.placement.set(defaultPlacement());
    this.placementReady.set(this.placementSupported());
    this.clearNewProductImage();
    this.productFormOpen.set(false);
  }
}
