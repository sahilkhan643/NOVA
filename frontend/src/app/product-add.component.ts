import { Component, Input, inject } from '@angular/core';
import { NovaApiService } from './nova-api.service';
import { Product } from './product.model';

@Component({
  selector: 'nova-product-add',
  standalone: true,
  template: `
    @if (quantity > 0) {
      <div class="stepper" role="group" [attr.aria-label]="product.name + ' quantity'">
        <button type="button" [disabled]="busy" (click)="api.changeQuantity(product.slug, -1)" [attr.aria-label]="'Decrease ' + product.name + ' quantity'">−</button>
        <strong aria-live="polite">{{ quantity }}</strong>
        <button type="button" [disabled]="busy || (!product.inStock && !product.demoRecord)" (click)="api.changeQuantity(product.slug, 1)" [attr.aria-label]="'Increase ' + product.name + ' quantity'">+</button>
      </div>
    } @else {
      <button class="add" type="button" [disabled]="busy || (!product.inStock && !product.demoRecord)"
        (click)="api.addToCart(product)" [attr.aria-label]="'Add ' + product.name + (product.demoRecord ? ' to preview bag' : ' to bag')">
        {{ !product.inStock && !product.demoRecord ? 'Sold out' : 'ADD +' }}
      </button>
    }
    @if (api.cartErrorSlug() === product.slug) { <small class="error" role="alert">{{ api.cartMessage() }}</small> }
  `,
  styles: [`
    :host{display:block;min-width:0}
    .add,.stepper{box-sizing:border-box;width:100%;min-width:68px;min-height:32px;border:1px solid #42964c;border-radius:8px;background:#fff;color:#16752a;font:inherit;font-size:11px;font-weight:750}
    .add{padding:0 8px;cursor:pointer;white-space:nowrap}
    .add:hover:not(:disabled),.stepper button:hover:not(:disabled){background:#e9f5e9}
    .stepper{display:grid;grid-template-columns:1fr minmax(16px,auto) 1fr;align-items:center;overflow:hidden;text-align:center}
    .stepper button{min-width:22px;min-height:30px;border:0;background:transparent;color:inherit;font:inherit;font-size:18px;cursor:pointer}
    button:disabled{opacity:.5;cursor:not-allowed}
    button:focus-visible{outline:2px solid #16752a;outline-offset:-2px}
    .error{display:block;margin-top:4px;color:#a32424;font-size:10px;line-height:1.3}
    :host-context(.storefront-night) .add,:host-context(.storefront-night) .stepper{background:#25352a;color:#b7e9ba;border-color:#69ad73}
  `],
})
export class ProductAddComponent {
  @Input({ required: true }) product!: Product;
  readonly api = inject(NovaApiService);

  get quantity(): number { return this.api.cart().find((line) => line.product.slug === this.product.slug)?.quantity ?? 0; }
  get busy(): boolean { return this.api.cartBusySlugs().length > 0; }
}
