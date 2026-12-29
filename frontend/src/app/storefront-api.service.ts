import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { NovaApiService } from './nova-api.service';
import { ManualProduct, ProductPlacement, SectionDraft, StorefrontSection, VisibilityItem } from './storefront.model';
declare const NOVA_API_ROOT: string | undefined;
const root=typeof NOVA_API_ROOT==='string'?NOVA_API_ROOT:'http://localhost:8081/api/v1';
@Injectable({providedIn:'root'})
export class StorefrontApiService {
  private http=inject(HttpClient);
  private auth=inject(NovaApiService);
  private headers(){return new HttpHeaders({Authorization:'Bearer '+(this.auth.session()?.accessToken??'')});}
  homepage(){return this.http.get<StorefrontSection[]>(root+'/storefront/homepage');}
  section(slug:string,page=0,size=24){return this.http.get<StorefrontSection>(root+'/storefront/sections/'+encodeURIComponent(slug)+'/products',{params:new HttpParams().set('page',page).set('size',size)});}
  view(id:number,sessionId:string){return this.http.post<void>(root+'/storefront/products/'+id+'/view',{sessionId});}
  sections(){return this.http.get<StorefrontSection[]>(root+'/admin/homepage/sections',{headers:this.headers()});}
  saveSection(id:number|null,draft:SectionDraft){return id===null
    ?this.http.post<StorefrontSection>(root+'/admin/homepage/sections',draft,{headers:this.headers()})
    :this.http.put<StorefrontSection>(root+'/admin/homepage/sections/'+id,draft,{headers:this.headers()});}
  preview(id:number|null,section:SectionDraft){return this.http.post<StorefrontSection>(root+'/admin/homepage/sections/preview',{sectionId:id,section},{headers:this.headers()});}
  deleteSection(id:number){return this.http.delete<void>(root+'/admin/homepage/sections/'+id,{headers:this.headers()});}
  layout(items:{id:number;active:boolean}[]){return this.http.patch<void>(root+'/admin/homepage/sections/layout',items,{headers:this.headers()});}
  reorder(ids:number[]){return this.http.patch<void>(root+'/admin/homepage/sections/reorder',ids,{headers:this.headers()});}
  manual(id:number){return this.http.get<ManualProduct[]>(root+'/admin/homepage/sections/'+id+'/products',{headers:this.headers()});}
  add(id:number,productId:number,displayPriority:number){return this.http.post<void>(root+'/admin/homepage/sections/'+id+'/products',{productId,displayPriority},{headers:this.headers()});}
  remove(id:number,productId:number){return this.http.delete<void>(root+'/admin/homepage/sections/'+id+'/products/'+productId,{headers:this.headers()});}
  placement(id:number){return this.http.get<ProductPlacement>(root+'/admin/products/'+id+'/placements',{headers:this.headers()});}
  savePlacement(id:number,p:ProductPlacement){return this.http.put<ProductPlacement>(root+'/admin/products/'+id+'/placements',p,{headers:this.headers()});}
  visibility(kind:'categories'|'brands'){return this.http.get<VisibilityItem[]>(root+'/admin/storefront/'+kind,{headers:this.headers()});}
  setVisibility(kind:'categories'|'brands',id:number,visible:boolean){return this.http.patch<void>(root+'/admin/storefront/'+kind+'/'+id,{visible},{headers:this.headers()});}
}
