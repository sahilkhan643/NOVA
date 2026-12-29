import { Component, EventEmitter, Input, OnInit, Output, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ProductPlacement, StorefrontSection } from './storefront.model';
import { StorefrontApiService } from './storefront-api.service';

@Component({
  selector:'nova-product-visibility-controls', standalone:true, imports:[FormsModule],
  template:`
  <fieldset class="placement-controls">
    <legend>Product Visibility &amp; Placement</legend>
    <p>Choose where this listing appears. New listings start as drafts.</p>
    <div class="placement-fields">
      <label>Status<select name="publicationStatus" [ngModel]="value.publicationStatus" (ngModelChange)="change('publicationStatus',$event)">
        <option value="DRAFT">Draft</option><option value="PUBLISHED">Published</option><option value="ARCHIVED">Archived</option>
      </select></label>
      <label>Display priority<input name="displayPriority" type="number" min="0" max="1000000" [ngModel]="value.displayPriority" (ngModelChange)="change('displayPriority',+$event)"></label>
      <label>Schedule publication (optional)<input name="scheduledPublishAt" type="datetime-local" [ngModel]="local(value.scheduledPublishAt)" (ngModelChange)="date('scheduledPublishAt',$event)"></label>
    </div>
    <div class="placement-checks">
      <label><input name="showOnHomepage" type="checkbox" [ngModel]="value.showOnHomepage" (ngModelChange)="change('showOnHomepage',$event)"> Show on homepage</label>
      <label><input name="showOnCategory" type="checkbox" [ngModel]="value.showOnCategory" (ngModelChange)="change('showOnCategory',$event)"> Show on category page</label>
      <label><input name="showOnBrand" type="checkbox" [ngModel]="value.showOnBrand" (ngModelChange)="change('showOnBrand',$event)"> Show on brand page</label>
    </div>
    <strong>Manual homepage sections</strong>
    @for (section of manualSections(); track section.id) {
      <label class="placement-check"><input type="checkbox" [name]="'section'+section.id" [checked]="value.sectionIds.includes(section.id)" (change)="toggle(section.id,$any($event.target).checked)"> {{ section.title }}</label>
    } @empty { <small>No manual sections available.</small> }
    @if (error()) { <small role="alert">{{ error() }}</small> }
    <details><summary>Special offer (optional)</summary>
      <div class="placement-fields">
        <label>Offer price<input name="offerPrice" type="number" min="0" step=".01" [ngModel]="value.offerPrice" (ngModelChange)="change('offerPrice',$event)"></label>
        <label>Starts<input name="offerStartAt" type="datetime-local" [ngModel]="local(value.offerStartAt)" (ngModelChange)="date('offerStartAt',$event)"></label>
        <label>Ends<input name="offerEndAt" type="datetime-local" [ngModel]="local(value.offerEndAt)" (ngModelChange)="date('offerEndAt',$event)"></label>
        <label>Offer source<input name="offerSource" maxlength="200" [ngModel]="value.offerSource" (ngModelChange)="change('offerSource',$event)"></label>
      </div>
    </details>
  </fieldset>`
})
export class ProductVisibilityControlsComponent implements OnInit {
  private api=inject(StorefrontApiService);
  @Input({required:true}) value!:ProductPlacement;
  @Output() valueChange=new EventEmitter<ProductPlacement>();
  readonly manualSections=signal<StorefrontSection[]>([]);
  readonly error=signal('');
  ngOnInit(){this.api.sections().subscribe({next:s=>this.manualSections.set(s.filter(x=>x.selectionMode==='MANUAL')),error:()=>this.error.set('Could not load sections. Reopen this form to retry.')});}
  change<K extends keyof ProductPlacement>(key:K,val:ProductPlacement[K]){this.valueChange.emit({...this.value,[key]:val});}
  toggle(id:number,checked:boolean){this.change('sectionIds',checked?[...new Set([...this.value.sectionIds,id])]:this.value.sectionIds.filter(x=>x!==id));}
  local(iso:string|null){if(!iso)return '';const d=new Date(iso);if(Number.isNaN(d.getTime()))return '';return new Date(d.getTime()-d.getTimezoneOffset()*60000).toISOString().slice(0,16);}
  date(key:'scheduledPublishAt'|'offerStartAt'|'offerEndAt',val:string){this.change(key,val?new Date(val).toISOString():null);}
}
