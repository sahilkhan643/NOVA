import { Directive, ElementRef, HostListener, inject } from '@angular/core';
import { localMediaAssetUrl } from './media-url';

/** Retry verified static images from the bundled copy if the CDN is unavailable. */
@Directive({ selector: 'img[novaImageFallback]', standalone: true })
export class ImageFallbackDirective {
  private readonly element = inject<ElementRef<HTMLImageElement>>(ElementRef);

  @HostListener('error')
  onError(): void {
    const image = this.element.nativeElement;
    const current = image.currentSrc || image.src;
    const local = localMediaAssetUrl(current);
    if (local && new URL(local, document.baseURI).href !== current) image.src = local;
  }
}
