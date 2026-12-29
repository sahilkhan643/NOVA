import { Component, Input, OnChanges } from '@angular/core';
import { localMediaAssetUrl, mediaAssetUrl } from './media-url';

@Component({
  selector: 'nova-category-image',
  standalone: true,
  template: `
    @if (source; as image) {
      <span class="frame" [class.sprite]="image.sprite">
        <img [src]="image.url" alt="" loading="lazy" decoding="async"
          [style.left]="image.sprite ? '-' + ((spriteIndex % 3) * 100) + '%' : null"
          [style.top]="image.sprite ? '-' + (Math.floor(spriteIndex / 3) * 100) + '%' : null"
          (error)="failed(image.url)">
      </span>
    } @else {
      <span class="symbol" aria-hidden="true">{{ symbol }}</span>
    }
  `,
  styles: [`
    :host,.frame{display:block;width:100%;height:100%;min-width:0;min-height:0}
    .frame{position:relative;overflow:hidden}
    img{display:block;width:100%;height:100%;object-fit:cover}
    .sprite img{position:absolute;width:300%;height:300%;max-width:none;max-height:none;object-fit:fill}
    .symbol{display:grid;place-items:center;width:100%;height:100%;font-size:24px}
  `],
})
export class CategoryImageComponent implements OnChanges {
  @Input() imageUrl: string | null = null;
  @Input() fallbackUrl = '';
  @Input() spriteUrl = '';
  @Input() spriteIndex = 0;
  @Input() symbol = '🛍️';
  readonly Math = Math;
  private failures = new Set<string>();

  ngOnChanges(): void { this.failures = new Set(); }

  get source(): { url: string; sprite: boolean } | null {
    for (const [raw, sprite] of [[this.imageUrl, false], [this.fallbackUrl, false], [this.spriteUrl, true]] as const) {
      if (!raw) continue;
      for (const url of [mediaAssetUrl(raw), localMediaAssetUrl(raw)]) {
        if (url && !this.failures.has(url)) return { url, sprite };
      }
    }
    return null;
  }

  failed(url: string): void { this.failures.add(url); }
}
