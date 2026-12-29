import { Component, Input, OnDestroy, signal } from '@angular/core';
import { AdminProductImageDraft, AdminProductImageSourceType } from './product.model';

@Component({
  selector: 'nova-catalog-image-picker',
  standalone: true,
  templateUrl: './catalog-image-picker.component.html',
  styleUrl: './catalog-image-picker.component.css',
})
export class CatalogImagePickerComponent implements OnDestroy {
  @Input() label = 'Image';
  @Input() existingUrl: string | null | undefined = null;
  readonly preview = signal('');
  readonly file = signal<File | null>(null);
  readonly sourceType = signal<AdminProductImageSourceType | ''>('');
  readonly sourceReference = signal('');
  readonly rightsConfirmed = signal(false);
  readonly error = signal('');

  selectFile(file: File | null): void {
    if (!file) return;
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 5 * 1024 * 1024 || !file.size) {
      this.reset();
      this.error.set('Choose a JPEG, PNG or WebP image up to 5 MB.');
      return;
    }
    this.releasePreview();
    this.file.set(file);
    this.preview.set(URL.createObjectURL(file));
    this.error.set('');
  }

  onFileChange(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.selectFile(input.files?.[0] ?? null);
    input.value = '';
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    this.selectFile(event.dataTransfer?.files[0] ?? null);
  }

  validate(): boolean {
    if (this.error()) return false;
    if (!this.file()) return true;
    if (!this.sourceType() || !this.sourceReference().trim() || !this.rightsConfirmed()) {
      this.error.set('Choose the image source, add its reference and confirm publishing rights.');
      return false;
    }
    return true;
  }

  draft(name: string): AdminProductImageDraft | null {
    const file = this.file();
    if (!file) return null;
    return {
      file, altText: (name.trim() + ' ' + this.label).trim().slice(0, 180),
      sourceType: this.sourceType(), sourceReference: this.sourceReference().trim(),
      rightsConfirmed: this.rightsConfirmed(),
    };
  }

  clearError(): void { this.error.set(''); }

  reset(): void {
    this.releasePreview();
    this.file.set(null);
    this.sourceType.set('');
    this.sourceReference.set('');
    this.rightsConfirmed.set(false);
    this.error.set('');
  }

  private releasePreview(): void {
    if (this.preview()) URL.revokeObjectURL(this.preview());
    this.preview.set('');
  }

  ngOnDestroy(): void { this.releasePreview(); }
}
