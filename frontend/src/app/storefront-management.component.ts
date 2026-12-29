import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { NovaApiService } from './nova-api.service';
import { StorefrontApiService } from './storefront-api.service';
import { AdminProduct } from './product.model';
import { ProductImageComponent } from './product-image.component';
import { ProductVisibilityControlsComponent } from './product-visibility-controls.component';
import { defaultPlacement, ManualProduct, ProductPlacement, SectionDraft, SectionType, SelectionMode, StorefrontSection, VisibilityItem } from './storefront.model';

type Tab = 'Homepage Sections'|'Product Placement'|'Category Visibility'|'Brand Visibility'|'Storefront Preview';
const blank = ():SectionDraft => ({
  title:'',slug:'',description:'',sectionType:'CUSTOM_COLLECTION',selectionMode:'MANUAL',
  displayOrder:0,active:true,maxProducts:12,layoutType:'CAROUSEL',
  configuration:{newArrivalDays:7,windowDays:30,targetSlug:'',seeAllPath:''}
});
const draftFrom = (s:StorefrontSection):SectionDraft => ({
  title:s.title,slug:s.slug,description:s.description,sectionType:s.sectionType,selectionMode:s.selectionMode,
  displayOrder:s.displayOrder,active:s.active,maxProducts:s.maxProducts,layoutType:s.layoutType,
  configuration:{...s.configuration}
});
@Component({
  selector:'nova-storefront-management',standalone:true,
  imports:[FormsModule,ProductImageComponent,ProductVisibilityControlsComponent],
  templateUrl:'./storefront-management.component.html',
  styleUrl:'./storefront-management.component.css'
})
export class StorefrontManagementComponent implements OnInit {
  private api=inject(StorefrontApiService); private nova=inject(NovaApiService);
  readonly tabs:Tab[]=['Homepage Sections','Product Placement','Category Visibility','Brand Visibility','Storefront Preview'];
  readonly types:SectionType[]=['NEW_ARRIVALS','FEATURED','TRENDING','BEST_SELLERS','SPECIAL_OFFERS','SHOP_BY_CATEGORY','SHOP_BY_BRAND','CUSTOM_COLLECTION'];
  readonly tab=signal<Tab>('Homepage Sections');
  readonly sections=signal<StorefrontSection[]>([]);
  readonly products=signal<AdminProduct[]>([]);
  readonly categories=signal<VisibilityItem[]>([]);
  readonly brands=signal<VisibilityItem[]>([]);
  readonly loading=signal(false); readonly busy=signal(false);
  readonly message=signal(''); readonly error=signal(''); readonly dirty=signal(false);
  readonly editing=signal<number|null>(null); readonly editorOpen=signal(false);
  readonly preview=signal<StorefrontSection|null>(null);
  readonly previewSections=signal<StorefrontSection[]>([]);
  readonly manual=signal<ManualProduct[]>([]);
  readonly selectedProduct=signal<number|null>(null);
  readonly placement=signal<ProductPlacement>(defaultPlacement());
  readonly placementLoaded=signal(false);
  readonly visibilityChanges=signal<Record<string,boolean>>({});
  readonly dragged=signal<number|null>(null);
  draft:SectionDraft=blank(); productSearch=''; assignmentSearch=''; assignmentId:number|null=null; assignmentPriority=100;
  ngOnInit(){this.load();}
  load(){
    this.loading.set(true);this.error.set('');
    forkJoin({sections:this.api.sections(),products:this.nova.adminProducts(),categories:this.api.visibility('categories'),brands:this.api.visibility('brands')}).subscribe({
      next:r=>{this.sections.set(r.sections);this.products.set(r.products);this.categories.set(r.categories);this.brands.set(r.brands);this.loading.set(false);this.refreshFeatured();},
      error:()=>{this.loading.set(false);this.error.set('Could not load storefront settings. Check admin access and the database migration.');}
    });
  }
  
  readonly featuredTotal=signal(0);
  get activeCount(){return this.sections().filter(s=>s.active).length;}
  get hiddenCount(){return this.sections().length-this.activeCount;}
  refreshFeatured(){
    const featured=this.sections().filter(s=>s.sectionType==='FEATURED');
    if(!featured.length){this.featuredTotal.set(0);return;}
    forkJoin(featured.map(s=>this.api.manual(s.id))).subscribe({next:rows=>this.featuredTotal.set(new Set(rows.flatMap(r=>r.map(x=>x.product.id))).size),error:()=>this.featuredTotal.set(0)});
  }
  changeTab(t:Tab){
    if(this.dirty() && !confirm('Discard unsaved changes?'))return;
    if(this.dirty())this.discardChanges();
    this.dirty.set(false);this.error.set('');this.message.set('');this.editorOpen.set(false);this.preview.set(null);this.tab.set(t);
    if(t==='Storefront Preview')this.loadPreview();
    if(t==='Homepage Sections')this.refreshFeatured();
  }
  mark(){this.dirty.set(true);this.message.set('');}
  discardChanges(){this.visibilityChanges.set({});this.dirty.set(false);this.reloadSections();}
  create(){if(this.dirty()&&!confirm('Discard unsaved changes?'))return;if(this.dirty())this.discardChanges();this.editing.set(null);this.draft=blank();this.draft.displayOrder=this.sections().length*10;this.editorOpen.set(true);this.preview.set(null);this.dirty.set(false);this.manual.set([]);}
  edit(s:StorefrontSection){if(this.dirty()&&!confirm('Discard unsaved changes?'))return;if(this.dirty())this.discardChanges();this.editing.set(s.id);this.draft=draftFrom(s);this.editorOpen.set(true);this.preview.set(null);this.dirty.set(false);this.manual.set([]);if(s.selectionMode==='MANUAL')this.loadManual(s.id);}
  closeEditor(){if(this.dirty()&&!confirm('Discard unsaved changes?'))return;if(this.dirty())this.discardChanges();this.editorOpen.set(false);this.preview.set(null);this.dirty.set(false);}
  titleChanged(){if(this.editing()===null)this.draft.slug=this.draft.title.toLowerCase().replace(/[^a-z0-9]+/g,'-').replace(/^-|-$/g,'');this.mark();}
  typeChanged(){const t=this.draft.sectionType;this.draft.selectionMode=t==='FEATURED'?'MANUAL':t==='CUSTOM_COLLECTION'?'MANUAL':'AUTO';this.mark();}
  save(){
    this.busy.set(true);this.error.set('');
    this.api.saveSection(this.editing(),this.draft).subscribe({
      next:s=>{this.busy.set(false);this.dirty.set(false);this.editing.set(s.id);this.draft=draftFrom(s);this.message.set('Section saved.');this.reloadSections();if(s.selectionMode==='MANUAL')this.loadManual(s.id);},
      error:e=>this.fail(e,'Could not save section.')
    });
  }
  reloadSections(){this.api.sections().subscribe({next:s=>{this.sections.set(s);this.refreshFeatured();},error:e=>this.fail(e,'Could not refresh sections.')});}
  removeSection(s:StorefrontSection){if(!confirm('Delete '+s.title+' and its section assignments? Products will be kept.'))return;
    this.busy.set(true);this.api.deleteSection(s.id).subscribe({next:()=>{this.busy.set(false);this.dirty.set(false);this.editorOpen.set(false);this.message.set('Section deleted.');this.reloadSections();},error:e=>this.fail(e,'Could not delete section.')});}
  toggleSection(s:StorefrontSection){this.sections.update(list=>list.map(x=>x.id===s.id?{...x,active:!x.active}:x));this.mark();}
  saveOrder(){
    this.busy.set(true);
    const changes=this.sections().map(s=>({id:s.id,active:s.active}));
    this.api.layout(changes).subscribe({
      next:()=>{this.busy.set(false);this.dirty.set(false);this.message.set('Section order and visibility saved.');this.reloadSections();},
      error:e=>this.fail(e,'Could not save section order and visibility.')
    });
  }
  drop(target:number){const from=this.dragged();this.dragged.set(null);if(from===null||from===target)return;
    const list=[...this.sections()];const a=list.findIndex(s=>s.id===from),b=list.findIndex(s=>s.id===target);
    if(a<0||b<0)return;list.splice(b,0,list.splice(a,1)[0]);this.sections.set(list);this.mark();
  }
  move(id:number,delta:number){const list=this.sections(),i=list.findIndex(s=>s.id===id),target=list[i+delta];if(target){this.dragged.set(id);this.drop(target.id);}}
  previewDraft(){this.busy.set(true);this.api.preview(this.editing(),this.draft).subscribe({next:s=>{this.preview.set(s);this.busy.set(false);},error:e=>this.fail(e,'Could not preview section.')});}
  previewSaved(s:StorefrontSection){this.api.preview(s.id,draftFrom(s)).subscribe({next:p=>this.preview.set(p),error:e=>this.fail(e,'Could not preview section.')});}
  loadManual(id:number){this.api.manual(id).subscribe({next:m=>this.manual.set(m),error:e=>this.fail(e,'Could not load assigned products.')});}
  get assignmentProducts(){const q=this.assignmentSearch.trim().toLowerCase();const assigned=new Set(this.manual().map(x=>x.product.id));return this.products().filter(p=>!assigned.has(p.id)&&(!q||(p.name+' '+p.brand).toLowerCase().includes(q))).slice(0,50);}
  assign(){const id=this.editing(),p=this.assignmentId;if(id===null||p===null)return;
    this.busy.set(true);this.api.add(id,p,this.assignmentPriority).subscribe({next:()=>{this.busy.set(false);this.assignmentId=null;this.message.set('Product assigned.');this.loadManual(id);this.refreshFeatured();},error:e=>this.fail(e,'Could not assign product.')});}
  unassign(productId:number){const id=this.editing();if(id===null||!confirm('Remove this product from the section?'))return;
    this.api.remove(id,productId).subscribe({next:()=>{this.loadManual(id);this.refreshFeatured();},error:e=>this.fail(e,'Could not remove assignment.')});}
  get filteredProducts(){const q=this.productSearch.trim().toLowerCase();return this.products().filter(p=>!q||(p.name+' '+p.brand+' '+p.category).toLowerCase().includes(q));}
  selectProduct(id:number){this.selectedProduct.set(id);this.placementLoaded.set(false);this.dirty.set(false);this.api.placement(id).subscribe({
    next:p=>{if(this.selectedProduct()===id){this.placement.set(p);this.placementLoaded.set(true);}},error:e=>this.fail(e,'Could not load product placement.')
  });}
  savePlacement(){const id=this.selectedProduct();if(id===null)return;this.busy.set(true);
    this.api.savePlacement(id,this.placement()).subscribe({next:p=>{this.placement.set(p);this.busy.set(false);this.dirty.set(false);this.message.set('Product placement saved.');this.refreshFeatured();},error:e=>this.fail(e,'Could not save product placement.')});}
  toggleVisibility(kind:'categories'|'brands',item:VisibilityItem){
    const key=kind+':'+item.id;const changes={...this.visibilityChanges()};
    if(changes[key]!==undefined)delete changes[key];else changes[key]=!item.visible;
    this.visibilityChanges.set(changes);this.dirty.set(Object.keys(changes).length>0);
  }
  visible(kind:'categories'|'brands',item:VisibilityItem){return this.visibilityChanges()[kind+':'+item.id]??item.visible;}
  saveVisibility(){const changes=Object.entries(this.visibilityChanges());if(!changes.length)return;this.busy.set(true);
    forkJoin(changes.map(([key,visible])=>{const [kind,id]=key.split(':');return this.api.setVisibility(kind as 'categories'|'brands',+id,visible);})).subscribe({
      next:()=>{this.busy.set(false);this.dirty.set(false);this.visibilityChanges.set({});this.message.set('Visibility saved.');this.load();},
      error:e=>{this.fail(e,'Some visibility changes may have saved. Reload before retrying.');this.visibilityChanges.set({});this.dirty.set(false);this.load();}
    });}
  loadPreview(){this.loading.set(true);this.api.homepage().subscribe({next:s=>{this.previewSections.set(s);this.loading.set(false);},error:e=>{this.loading.set(false);this.fail(e,'Could not load storefront preview.');}});}
  fail(e:any,fallback:string){this.busy.set(false);this.error.set(e?.error?.detail||e?.error?.message||fallback);}
  label(type:string){return type.toLowerCase().replace(/_/g,' ').replace(/\b\w/g,c=>c.toUpperCase());}
  trackProduct(id:number){return this.products().find(p=>p.id===id);}
}
