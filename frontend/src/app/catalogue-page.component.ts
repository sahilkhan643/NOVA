import { CommonModule } from '@angular/common';
import { Component, computed, ElementRef, inject, OnInit, signal, ViewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AppComponent } from './app.component';
import { AdminRecordDialogComponent } from './admin-record-dialog.component';
import { CatalogImagePickerComponent } from './catalog-image-picker.component';
import { mediaAssetUrl } from './media-url';
import { Brand, Category, MediaAsset } from './product.model';
import { NovaApiService } from './nova-api.service';

@Component({
  selector: 'nova-catalogue-admin-page',
  standalone: true,
  imports: [CommonModule, FormsModule, AdminRecordDialogComponent, CatalogImagePickerComponent],
  templateUrl: './catalogue-page.component.html',
  styleUrl: './admin-record-cards.css',
})
export class AdminCataloguePageComponent implements OnInit {
  readonly admin = inject(AppComponent);
  private readonly api = inject(NovaApiService);
  readonly pendingImages = signal<MediaAsset[]>([]);
  readonly mediaBusy = signal(false);
  readonly mediaMessage = signal('');
  private readonly selection = signal<{ kind: 'category' | 'brand'; id: number } | null>(null);
  readonly selectedCategory = computed(() => {
    const selected = this.selection();
    return selected?.kind === 'category' ? this.admin.adminCategories().find(item => item.id === selected.id) ?? null : null;
  });
  readonly selectedBrand = computed(() => {
    const selected = this.selection();
    return selected?.kind === 'brand' ? this.admin.adminBrands().find(item => item.id === selected.id) ?? null : null;
  });
  readonly confirmingDelete = signal(false);
  @ViewChild(AdminRecordDialogComponent) private dialog!: AdminRecordDialogComponent;
  @ViewChild('categoryName') private categoryName!: ElementRef<HTMLInputElement>;
  @ViewChild('brandName') private brandName!: ElementRef<HTMLInputElement>;
  @ViewChild('categoryPicker') private categoryPicker!: CatalogImagePickerComponent;
  @ViewChild('brandPicker') private brandPicker!: CatalogImagePickerComponent;
  readonly imageUrl = mediaAssetUrl;

  ngOnInit(): void { this.refreshPendingImages(); }

  refreshPendingImages(): void {
    this.mediaBusy.set(true);
    this.api.pendingMediaAssets().subscribe({
      next: assets => {
        this.pendingImages.set(assets.filter(asset => asset.assetType === 'CATEGORY_IMAGE' || asset.assetType === 'BRAND_LOGO'));
        this.mediaBusy.set(false);
      },
      error: () => {
        this.mediaBusy.set(false);
        this.mediaMessage.set('Pending images could not be loaded. Use Refresh to retry.');
      },
    });
  }

  reviewImage(asset: MediaAsset, status: 'APPROVED' | 'REJECTED'): void {
    this.mediaBusy.set(true);
    this.mediaMessage.set('');
    this.api.moderateMediaAsset(asset.id, status).subscribe({
      next: () => {
        this.mediaMessage.set(`Image #${asset.id} ${status.toLowerCase()}.`);
        this.refreshPendingImages();
        this.admin.loadAdmin();
      },
      error: () => {
        this.mediaBusy.set(false);
        this.mediaMessage.set('Image review failed. Please retry.');
      },
    });
  }

  categoryImage(): string {
    return this.imageUrl(this.admin.adminCategories().find(item => item.id === this.admin.editingAdminCategoryId())?.imageUrl);
  }

  brandImage(): string {
    return this.imageUrl(this.admin.adminBrands().find(item => item.id === this.admin.editingAdminBrandId())?.imageUrl);
  }

  saveCategory(): void {
    if (!this.categoryPicker.validate()) return;
    this.admin.saveAdminCategory(this.categoryPicker.draft(this.admin.adminCategoryForm().name), () => {
      this.categoryPicker?.reset();
      this.refreshPendingImages();
    });
  }

  saveBrand(): void {
    if (!this.brandPicker.validate()) return;
    this.admin.saveAdminBrand(this.brandPicker.draft(this.admin.adminBrandForm().name), () => {
      this.brandPicker?.reset();
      this.refreshPendingImages();
    });
  }

  cancelCategory(): void {
    this.categoryPicker.reset();
    this.admin.resetAdminCategoryForm();
  }

  cancelBrand(): void {
    this.brandPicker.reset();
    this.admin.resetAdminBrandForm();
  }

  openCategory(category: Category): void { this.openRecord('category', category.id); }
  openBrand(brand: Brand): void { this.openRecord('brand', brand.id); }

  private openRecord(kind: 'category' | 'brand', id: number): void {
    this.selection.set({ kind, id });
    this.confirmingDelete.set(false);
    this.admin.adminError.set('');
    this.admin.adminSuccess.set('');
    this.dialog.open();
  }

  onDialogClosed(): void {
    this.selection.set(null);
    this.confirmingDelete.set(false);
  }

  parentName(category: Category): string {
    return category.parentId === null ? 'Top level' : this.admin.adminCategories().find(item => item.id === category.parentId)?.name ?? 'Parent category';
  }

  childNames(category: Category): string {
    return this.admin.adminCategories().filter(item => item.parentId === category.id).map(item => item.name).join(', ') || 'None';
  }

  imageOwner(asset: MediaAsset): string {
    const records = asset.assetType === 'BRAND_LOGO' ? this.admin.adminBrands() : this.admin.adminCategories();
    return records.find(item => String(item.id) === asset.ownerKey)?.name ?? `ID ${asset.ownerKey}`;
  }

  editCategory(category: Category): void {
    this.dialog.close();
    this.categoryPicker.reset();
    this.admin.editAdminCategory(category);
    this.focusField(this.categoryName);
  }

  editBrand(brand: Brand): void {
    this.dialog.close();
    this.brandPicker.reset();
    this.admin.editAdminBrand(brand);
    this.focusField(this.brandName);
  }

  private focusField(field: ElementRef<HTMLInputElement>): void {
    field.nativeElement.focus({ preventScroll: true });
    field.nativeElement.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }

  deleteBrand(brand: Brand): void {
    this.admin.requestBrandDelete(brand);
    this.admin.confirmBrandDelete();
    this.dialog.close();
  }
}
