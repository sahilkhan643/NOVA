import type { AdminProduct, Product } from './product.model';

export type SectionType = 'NEW_ARRIVALS'|'FEATURED'|'TRENDING'|'BEST_SELLERS'|'SPECIAL_OFFERS'|'SHOP_BY_CATEGORY'|'SHOP_BY_BRAND'|'CUSTOM_COLLECTION';
export type SelectionMode = 'AUTO'|'MANUAL'|'CATEGORY'|'BRAND';
export interface SectionConfiguration { newArrivalDays?: number|null; windowDays?: number|null; targetSlug?: string|null; seeAllPath?: string|null }
export interface StorefrontSection {
  id: number; title: string; slug: string; description: string; sectionType: SectionType; selectionMode: SelectionMode;
  displayOrder: number; active: boolean; maxProducts: number; layoutType: 'GRID'|'CAROUSEL';
  configuration: SectionConfiguration; products: Product[];
}
export type SectionDraft = Omit<StorefrontSection,'id'|'products'>;
export interface ProductPlacement {
  publicationStatus: 'DRAFT'|'PUBLISHED'|'ARCHIVED'; showOnHomepage: boolean; showOnCategory: boolean;
  showOnBrand: boolean; displayPriority: number; scheduledPublishAt: string|null; sectionIds: number[];
  offerPrice: number|null; offerStartAt: string|null; offerEndAt: string|null; offerSource: string|null;
}
export interface VisibilityItem { id:number; name:string; slug:string; active:boolean; visible:boolean }
export interface ManualProduct { product:AdminProduct; displayPriority:number; startAt:string|null; endAt:string|null }
export const defaultPlacement = (): ProductPlacement => ({
  publicationStatus:'DRAFT', showOnHomepage:true, showOnCategory:true, showOnBrand:true, displayPriority:100,
  scheduledPublishAt:null, sectionIds:[], offerPrice:null, offerStartAt:null, offerEndAt:null, offerSource:null
});
