import { CurrencyPipe } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { StorefrontApiService } from './storefront-api.service';
import { StorefrontSection } from './storefront.model';
import { ProductImageComponent } from './product-image.component';
import { ProductAddComponent } from './product-add.component';
import { AppComponent } from './app.component';

@Component({
  selector:'nova-collection-page', standalone:true,
  imports:[CurrencyPipe,RouterLink,ProductImageComponent,ProductAddComponent],
  template:`
    <section class="collection-page">
      <a routerLink="/">← Back to storefront</a>
      @if (section(); as s) {
        <h1>{{ s.title }}</h1><p>{{ s.description }}</p>
        <div class="collection-grid">
          @for (product of s.products; track product.id) {
            <article class="home-product-card">
              <button class="home-product-image" type="button" (click)="admin.openProduct(product)" [attr.aria-label]="'View '+product.name">
                <nova-product-image [product]="product"></nova-product-image>
              </button>
              <div class="home-product-info"><span class="home-product-brand">{{ product.brand }}</span>
                <button type="button" class="home-product-name" (click)="admin.openProduct(product)">{{ product.name }}</button>
                <strong>{{ product.price | currency:product.currency:'symbol':'1.0-0' }}</strong>
                <nova-product-add [product]="product"></nova-product-add>
              </div>
            </article>
          } @empty { <p>No eligible products in this collection yet.</p> }
        </div>
        @if (s.products.length >= 24 && s.products.length < s.maxProducts) {
          <button type="button" [disabled]="loading()" (click)="more()">Load more</button>
        }
      }
      @if (loading()) { <p role="status">Loading collection…</p> }
      @if (error()) { <p role="alert">{{ error() }} <button type="button" (click)="load()">Retry</button></p> }
    </section>`,
  styles:[`.home-product-card{border:1px solid #e0e7e1;border-radius:14px;overflow:hidden;background:var(--card-bg,#fff)}.home-product-image{display:grid;place-items:center;width:100%;height:160px;border:0;background:#f2f6f1}.home-product-image nova-product-image{width:100%;height:100%}.home-product-info{display:grid;gap:7px;padding:12px}.home-product-brand{font-size:12px;color:#617267}.home-product-name{border:0;background:none;color:inherit;text-align:left;font:inherit;font-weight:700;cursor:pointer}.collection-page{max-width:1200px;margin:24px auto;padding:0 16px}.collection-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(155px,100%),1fr));gap:14px}.collection-page>a{color:inherit}.collection-page>button{margin:16px 0;padding:10px 18px}`],
})
export class CollectionPageComponent {
  readonly admin=inject(AppComponent);
  private api=inject(StorefrontApiService);
  private route=inject(ActivatedRoute);
  private destroy=inject(DestroyRef);
  readonly section=signal<StorefrontSection|null>(null);
  readonly loading=signal(false);
  readonly error=signal('');
  private slug=''; private page=0;
  constructor(){
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroy)).subscribe(params=>{
      this.slug=params.get('slug')??''; this.page=0; this.section.set(null); this.load();
    });
  }
  load(){this.loading.set(true);this.error.set('');
    this.api.section(this.slug,this.page).subscribe({
      next:s=>{this.section.set(this.page && this.section() ? {...s,products:[...this.section()!.products,...s.products]}:s);this.loading.set(false);},
      error:()=>{this.error.set('Collection could not be loaded.');this.loading.set(false);}
    });
  }
  more(){this.page++;this.load();}
}
