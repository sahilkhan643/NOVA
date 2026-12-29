import type { ProductPlacement } from './storefront.model';
import { StorefrontApiService } from './storefront-api.service';
import { ImageFallbackDirective } from './image-fallback.directive';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, HostListener, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { catchError, filter, finalize, forkJoin, map, of, switchMap } from 'rxjs';
import { NovaApiService } from './nova-api.service';
import { quickCatalogPreviews } from './quick-catalog-preview';
import { AddressResponse, AdminBrandRequest, AdminCategoryRequest, AdminOrderResponse, AdminProduct, AdminProductImageDraft, AdminProductRequest, AdminProductImageSourceType, AdminUserResponse, AdvisorResponse, Brand, BudgetResponse, BudgetSuggestionResponse, Category, ComparisonShareLinkSummary, ComparisonVerdictResponse, NotificationResponse, OrderReceiptResponse, OrderResponse, OrderSupportResponse, PriceAlertResponse, PriceHistoryResponse, Product, ProfileResponse, RecommendationResponse, RewardsResponse, ReviewInsightsResponse, ReviewReportResponse, ReviewResponse, SocialGroup, SocialGroupDetail, SocialMessageReportAdmin, StorefrontCampaign } from './product.model';
import { SWISS_BEAUTY_FILTERS, SWISS_BEAUTY_FOUNDATION_PRODUCTS, SwissBeautyFacet } from './swiss-beauty-collection';
import { StorefrontCategoryGroup, StorefrontHomeComponent } from './storefront-home.component';
import { ProductImageComponent } from './product-image.component';
import { ProductAddComponent } from './product-add.component';
import { CategoryImageComponent } from './category-image.component';
import { categoryArtwork } from './category-art';
import { AccountDashboardComponent } from './account-dashboard.component';
import { mediaAssetUrl } from './media-url';
import { ShoppingAssistantComponent } from './shopping-assistant.component';

type ViewName = 'discover' | 'saved' | 'compare' | 'cart' | 'orders' | 'budget' | 'social' | 'activity' | 'admin' | 'advisor' | 'account';
type UploadedImageSourceType = Exclude<Product['imageSourceType'], 'PLACEHOLDER'>;
type AdminNavigationItem = { label: string; icon: string; section: string; route: string };
type AdminNavigationGroup = { label: string; items: AdminNavigationItem[] };
type AdminSearchResult = { kind: 'Product' | 'Order' | 'Account' | 'Category' | 'Brand'; label: string; detail: string; section: string; filter: string };
type AdminAlertItem = { label: string; detail: string; count: number; section: string };
type StorefrontNavItem = { label: string; categorySlug: string | null; icon: 'all' | 'home' | 'toys' | 'fresh' | 'electronics' | 'mobiles' | 'beauty' | 'fashion' | 'pharmacy' };
type BeautyPromoSlide = { id: string; brandSlug: string; brand: string; headline: string; image: string };
type BeautyBrand = { slug: string; brand: string; headline: string; image: string; logoImage: string; monogram: string; featured: boolean; style: string };
type BeautyCategoryShortcut = { label: string; slug: string; icon: string };
type SwissBeautySelections = Partial<Record<SwissBeautyFacet, string[]>>;

const SCREENSHOT_BRAND_LOGO_SLUGS = new Set([
  'tresemme', 'dove', 'loreal-professionnel', 'bare-anatomy', 'love-beauty-and-planet',
  'swiss-beauty', 'mars', 'sugar', 'maybelline', 'lakme', 'loreal-paris', 'matt-look', 'sheglam',
  'renee', 'kay-beauty', 'insight-cosmetics', 'blue-heaven', 'ny-bae', 'faces-canada', 'colorbar', 'pac',
  'huda-beauty', 'mac', 'elf', 'makeup-revolution', 'wet-n-wild', 'nyx', 'milani', 'revlon', 'fenty-beauty',
  'dot-and-key', 'pilgrim', 'minimalist', 'the-derma-co', 'mamaearth', 'plum', 'foxtale', 'aqualogica',
  'dr-sheths', 'deconstruct', 'conscious-chemist', 'the-ordinary', 'cetaphil', 'cerave', 'neutrogena',
  'nivea', 'garnier', 'ponds', 'cosrx', 'beauty-of-joseon', 'anastasia-beverly-hills', 'avon',
  'himalaya', 'biotique', 'bobbi-brown', 'bella-vita',
]);
const REFERENCE_BRAND_LOGO_PNG_SLUGS = new Set([
  'anastasia-beverly-hills', 'avon', 'himalaya', 'biotique', 'bobbi-brown', 'bella-vita',
]);
type BeautyReferenceProductSpec = {
  brand: RegExp;
  name: RegExp;
  image: string;
  slug: string;
  title: string;
  brandName: string;
  size: string;
  price: number;
  originalPrice: number;
  category: string;
  description: string;
  featureSummary: string;
  imageTone: string;
  section: 'Makeup' | 'Skincare' | 'Haircare' | 'Fragrance';
};

const BEAUTY_REFERENCE_PRODUCT_SPECS: BeautyReferenceProductSpec[] = [
  { brand: /swiss\s*beauty/i, name: /liquid\s+concealer/i, image: 'product-swiss-concealer.png', slug: 'reference-swiss-beauty-liquid-concealer', title: 'Swiss Beauty Liquid Concealer', brandName: 'Swiss Beauty', size: '5.6 g', price: 199, originalPrice: 249, category: 'beauty-cosmetics', description: 'Illustrative beauty listing from the NOVA Beauty reference screen.', featureSummary: 'Liquid concealer · 5.6 g', imageTone: 'rose', section: 'Makeup' },
  { brand: /dot\s*(?:&|and)\s*key/i, name: /vitamin\s*c.*sunscreen|sunscreen.*vitamin\s*c/i, image: 'product-dot-key-sunscreen.png', slug: 'reference-dot-key-vitamin-c-sunscreen', title: 'Dot & Key Vitamin C Sunscreen', brandName: 'Dot & Key', size: '50 g', price: 399, originalPrice: 495, category: 'beauty-cosmetics', description: 'Illustrative beauty listing from the NOVA Beauty reference screen.', featureSummary: 'Vitamin C sunscreen · 50 g', imageTone: 'sunshine', section: 'Skincare' },
  { brand: /mars/i, name: /matte\s+lipstick/i, image: 'product-mars-lipstick.png', slug: 'reference-mars-matte-lipstick', title: 'MARS Matte Lipstick', brandName: 'MARS', size: '3.2 g', price: 179, originalPrice: 229, category: 'beauty-cosmetics', description: 'Illustrative beauty listing from the NOVA Beauty reference screen.', featureSummary: 'Matte lipstick · 3.2 g', imageTone: 'berry', section: 'Makeup' },
  { brand: /pilgrim/i, name: /hair\s+growth\s+serum/i, image: 'product-pilgrim-serum.png', slug: 'reference-pilgrim-hair-growth-serum', title: 'Pilgrim Hair Growth Serum', brandName: 'Pilgrim', size: '30 ml', price: 545, originalPrice: 650, category: 'beauty-cosmetics', description: 'Illustrative beauty listing from the NOVA Beauty reference screen.', featureSummary: 'Hair growth serum · 30 ml', imageTone: 'aqua', section: 'Haircare' },
  { brand: /maybelline/i, name: /sky\s+high.*mascara|mascara.*sky\s+high/i, image: 'product-maybelline-mascara.png', slug: 'reference-maybelline-sky-high-mascara', title: 'Maybelline Sky High Mascara', brandName: 'Maybelline', size: '6 ml', price: 599, originalPrice: 799, category: 'beauty-cosmetics', description: 'Illustrative beauty listing from the NOVA Beauty reference screen.', featureSummary: 'Sky High mascara · 6 ml', imageTone: 'blush', section: 'Makeup' },
  { brand: /minimalist/i, name: /niacinamide\s+serum/i, image: 'product-minimalist-serum.png', slug: 'reference-minimalist-niacinamide-serum', title: 'Minimalist Niacinamide Serum', brandName: 'Minimalist', size: '30 ml', price: 549, originalPrice: 599, category: 'beauty-cosmetics', description: 'Illustrative beauty listing from the NOVA Beauty reference screen.', featureSummary: 'Niacinamide serum · 30 ml', imageTone: 'stone', section: 'Skincare' },
  { brand: /sugar/i, name: /matte\s+lipstick/i, image: 'product-sugar-lipstick.png', slug: 'reference-sugar-matte-lipstick', title: 'SUGAR Matte Lipstick', brandName: 'SUGAR', size: '3.5 g', price: 499, originalPrice: 599, category: 'beauty-cosmetics', description: 'Illustrative beauty listing from the NOVA Beauty reference screen.', featureSummary: 'Matte lipstick · 3.5 g', imageTone: 'rose', section: 'Makeup' },
  { brand: /bella\s*vita/i, name: /date\s+woman.*perfume|perfume.*date\s+woman/i, image: 'product-bella-vita-perfume.png', slug: 'reference-bella-vita-date-woman-perfume', title: 'Bella Vita Date Woman Perfume', brandName: 'Bella Vita', size: '100 ml', price: 599, originalPrice: 899, category: 'beauty-cosmetics', description: 'Illustrative beauty listing from the NOVA Beauty reference screen.', featureSummary: 'Date Woman perfume · 100 ml', imageTone: 'orchid', section: 'Fragrance' },
];

const BEAUTY_REFERENCE_DEMO_PRODUCTS: Product[] = BEAUTY_REFERENCE_PRODUCT_SPECS.map((spec, index) => ({
  id: -(index + 1), slug: spec.slug, name: spec.title, brand: spec.brandName,
  category: spec.category, description: spec.description, featureSummary: spec.featureSummary,
  price: spec.price, currency: 'INR', inStock: false, ratingAverage: null, reviewCount: null,
  demoRecord: true, imageTone: spec.imageTone, active: true, imageUrl: null, imageAltText: spec.title,
  imageSourceType: 'PLACEHOLDER', imageSourceReference: 'User-provided NOVA Beauty UI screenshot',
  imageVerified: false, imageIllustrative: true, imageUsageRightsConfirmed: false,
  imageUploadedAt: null, imageStatus: 'NO_IMAGE',
}));

@Component({
  selector: 'nova-root',
  standalone: true,
  imports: [ShoppingAssistantComponent, ImageFallbackDirective, CommonModule, FormsModule, RouterLink, RouterOutlet, StorefrontHomeComponent, ProductImageComponent, ProductAddComponent, CategoryImageComponent, AccountDashboardComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css',
})
export class AppComponent implements OnInit, OnDestroy {
  private readonly storefrontApi = inject(StorefrontApiService);
  readonly collectionPage = signal(false);
  readonly router = inject(Router);
  mediaUrl(value: string | null | undefined): string { return mediaAssetUrl(value); }
  beautyBrandLogo(brand: BeautyBrand): string {
    const uploaded = this.brands().find((item) => item.slug === brand.slug)?.imageUrl;
    return mediaAssetUrl(uploaded || this.beautyAvailableBrands().find(item=>item.slug===brand.slug)?.imageUrl || brand.logoImage);
  }
  readonly api = inject(NovaApiService);
  readonly products = signal<Product[]>([]);
  readonly categories = signal<Category[]>([]);
  readonly brands = signal<Brand[]>([]);
  readonly homepageCampaigns = signal<StorefrontCampaign[]>([]);
  readonly beautyCampaigns = signal<StorefrontCampaign[]>([]);
  readonly recentSearches = signal<string[]>([]);
  readonly socialGroups = signal<SocialGroup[]>([]);
  readonly socialGroup = signal<SocialGroupDetail | null>(null);
  readonly socialLoading = signal(false);
  readonly socialBusy = signal(false);
  readonly socialNotificationsBusy = signal(false);
  readonly socialModerationBusy = signal(false);
  readonly reportedSocialMessages = signal<number[]>([]);
  readonly socialError = signal('');
  readonly socialNotice = signal('');
  readonly socialGroupName = signal('');
  readonly socialInviteDays = signal(7);
  readonly socialInviteUrl = signal('');
  readonly socialInviteId = signal<number | null>(null);
  readonly socialJoinToken = signal('');
  readonly socialMessage = signal('');
  readonly socialMessageProductId = signal<number | null>(null);
  readonly socialShareProductId = signal<number | null>(null);
  readonly socialShareNote = signal('');
  readonly adminCategories = signal<Category[]>([]);
  readonly adminBrands = signal<Brand[]>([]);
  readonly adminCategoryForm = signal<AdminCategoryRequest>({ slug: '', name: '', parentId: null });
  readonly adminBrandForm = signal<AdminBrandRequest>({ slug: '', name: '', websiteUrl: '' });
  readonly editingAdminCategoryId = signal<number | null>(null);
  readonly editingAdminBrandId = signal<number | null>(null);
  readonly brandDeleteCandidate = signal<Brand | null>(null);
  private productLoadId = 0;
  readonly recommendations = signal<RecommendationResponse | null>(null);
  readonly recommendationsLoading = signal(false);
  readonly rewardSummary = signal<RewardsResponse | null>(null);
  readonly rewardsLoading = signal(false);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly activeView = signal<ViewName>('discover');
  readonly storefrontMoreOpen = signal(false);
  readonly adminPortalMode = signal(false);
  readonly query = signal('');
  readonly category = signal('');
  readonly categoryArtwork = categoryArtwork;
  readonly categoryPageCategory = computed(() => this.categories().find((item) => item.slug === this.category())
    ?? (this.category() === 'beauty-cosmetics'
      ? { id: -1, slug: 'beauty-cosmetics', name: 'Beauty & Cosmetics', parentId: null, active: true }
      : null));
  readonly categoryPageParent = computed(() => {
    const selected = this.categoryPageCategory();
    return selected?.parentId ? this.categories().find((item) => item.id === selected.parentId) ?? null : null;
  });
  readonly categoryPageSubcategories = computed(() => {
    const selected = this.categoryPageCategory();
    return selected ? this.categories().filter((item) => item.active && item.parentId === selected.id) : [];
  });
  readonly categoryPageSiblings = computed(() => {
    const selected = this.categoryPageCategory();
    return selected?.parentId ? this.categories().filter((item) => item.active && item.parentId === selected.parentId && item.id !== selected.id) : [];
  });
  readonly beautyBrandPageSlug = signal('');
  readonly beautyBrandDirectoryOpen = signal(false);
  readonly beautyDirectorySearch = signal('');
  readonly beautyDirectoryCategory = signal('All Brands');
  readonly beautyDirectoryLetters = Array.from('ABCDEFGHIJKLMNOPQRSTUVWXYZ');
  readonly beautyDirectoryTabs = ['All Brands', 'Makeup', 'Skincare', 'Luxury'];
  readonly beautySearchOpen = signal(false);
  readonly beautyProductFilter = signal('All Products');
  readonly beautyProductTabs = ['All Products', 'Makeup', 'Skincare', 'Haircare', 'Fragrance'];
  readonly selectedBeautyBrand = computed(() => this.beautyBrands.find((brand) => brand.slug === this.beautyBrandPageSlug()) ?? null);
  readonly swissFoundationProducts = SWISS_BEAUTY_FOUNDATION_PRODUCTS;
  readonly swissFilters = SWISS_BEAUTY_FILTERS;
  readonly swissFilterGroups: { key: SwissBeautyFacet; label: string; options: readonly string[] }[] = [
    { key: 'coverage', label: 'COVERAGE', options: SWISS_BEAUTY_FILTERS.coverage },
    { key: 'finish', label: 'FINISH', options: SWISS_BEAUTY_FILTERS.finish },
    { key: 'color', label: 'COLOR', options: SWISS_BEAUTY_FILTERS.color },
  ];
  readonly swissExpandedFilter = signal<SwissBeautyFacet | 'price' | ''>('');
  readonly swissFilterSelections = signal<SwissBeautySelections>({});
  readonly swissMaxPrice = signal(949);
  readonly swissSearch = signal('');
  readonly swissSort = signal('featured');
  readonly swissProductCategories = [
    { label: 'Foundation', href: 'https://swissbeauty.in/collections/face/FOUNDATION', selected: true },
    { label: 'Primer and Setting Spray', href: 'https://swissbeauty.in/collections/face/Primer', selected: false },
    { label: 'Concealer', href: 'https://swissbeauty.in/collections/face/Concealer', selected: false },
    { label: 'Face Powder', href: 'https://swissbeauty.in/collections/face/Powder', selected: false },
  ];
  readonly filteredSwissFoundationProducts = computed(() => {
    const query = this.swissSearch().trim().toLowerCase();
    const selections = this.swissFilterSelections();
    let items = this.swissFoundationProducts.filter((item) => {
      if (query && !`${item.name} ${item.benefits.join(' ')}`.toLowerCase().includes(query)) return false;
      if (item.price > this.swissMaxPrice()) return false;
      return (Object.keys(selections) as SwissBeautyFacet[]).every((facet) => {
        const chosen = selections[facet] ?? [];
        if (!chosen.length) return true;
        const values = facet === 'color' ? item.colorTags : item.benefits;
        return chosen.some((value) => values.some((entry) => entry.toLowerCase() === value.toLowerCase()));
      });
    });
    if (this.swissSort() === 'price-asc') items = [...items].sort((a, b) => a.price - b.price);
    if (this.swissSort() === 'price-desc') items = [...items].sort((a, b) => b.price - a.price);
    if (this.swissSort() === 'best-selling') items = [...items].sort((a, b) => (b.reviews ?? 0) - (a.reviews ?? 0));
    if (this.swissSort() === 'new') items = [...items].sort((a, b) => Number(b.badge === 'New') - Number(a.badge === 'New'));
    return items;
  });
  readonly beautyBrandDesigns: BeautyBrand[] = [
    { slug: 'anastasia-beverly-hills', brand: 'Anastasia Beverly Hills', headline: 'Professional makeup favourites', image: '', monogram: 'ABH', featured: false, style: 'anastasia' },
    { slug: 'avon', brand: 'Avon', headline: 'Beauty and care essentials', image: '', monogram: 'A', featured: false, style: 'avon' },
    { slug: 'swiss-beauty', brand: 'Swiss Beauty', headline: 'Everyday makeup essentials', image: '/assets/beauty-promos/swiss-beauty-everyday.webp', monogram: 'SB', featured: true, style: 'swiss' },
    { slug: 'faces-canada', brand: 'Faces Canada', headline: 'Beauty made for real life', image: '/assets/beauty-promos/faces-canada.webp', monogram: 'FC', featured: true, style: 'faces' },
    { slug: 'elle-18', brand: 'Elle 18', headline: 'Bold, playful, expressive', image: '/assets/beauty-promos/elle-18-everyday.webp', monogram: '18', featured: true, style: 'elle' },
    { slug: 'mars', brand: 'MARS', headline: 'Trendy makeup for every look', image: '/assets/beauty-promos/mars-trendy.webp', monogram: 'M', featured: true, style: 'mars' },
    { slug: 'dot-and-key', brand: 'Dot & Key', headline: 'A brighter skincare routine', image: '/assets/beauty-brand-dot-key.webp', monogram: 'D&K', featured: true, style: 'dotkey' },
    { slug: 'pilgrim', brand: 'Pilgrim', headline: 'Discover your daily ritual', image: '', monogram: 'P', featured: true, style: 'pilgrim' },
    { slug: 'matt-look', brand: 'Matt Look Cosmetics', headline: 'Colour essentials for every look', image: '/assets/beauty-promos/matt-look-essentials.webp', monogram: 'ML', featured: true, style: 'mattlook' },
    { slug: 'sheglam', brand: 'SHEGLAM', headline: 'Viral favourites, made wearable', image: '/assets/beauty-promos/sheglam-pink-glam.webp', monogram: 'S', featured: true, style: 'sheglam' },
    { slug: 'colorbar', brand: 'Colorbar', headline: 'Bold colours, everyday glam', image: '/assets/beauty-promos/colorbar-bold-looks.webp', monogram: 'C', featured: true, style: 'colorbar' },
    { slug: 'insight-cosmetics', brand: 'Insight Cosmetics', headline: 'High-performance everyday makeup', image: '/assets/beauty-promos/insight-everyday-glam.webp', monogram: 'I', featured: true, style: 'insight' },
    { slug: 'blue-heaven', brand: 'Blue Heaven', headline: 'Everyday makeup for real you', image: '/assets/beauty-promos/blue-heaven-essentials.webp', monogram: 'BH', featured: true, style: 'blueheaven' },
    { slug: 'lakme', brand: 'Lakmé', headline: 'Iconic beauty essentials', image: '/assets/beauty-promos/lakme-iconic.webp', monogram: 'L', featured: true, style: 'lakme' },
    { slug: 'mac', brand: 'M·A·C', headline: 'Iconic formulas. Bold looks.', image: '/assets/beauty-promos/mac-iconic.webp', monogram: 'M', featured: true, style: 'mac' },
    { slug: 'maybelline', brand: 'Maybelline New York', headline: 'Your New York beauty edit', image: '/assets/beauty-promos/maybelline-neon-edit.webp', monogram: 'M', featured: true, style: 'maybelline' },
    { slug: 'renee', brand: 'RENÉE Cosmetics', headline: 'Bold looks for every day', image: '/assets/beauty-promos/renee-bold-looks.webp', monogram: 'R', featured: true, style: 'renee' },
    { slug: 'sugar', brand: 'SUGAR Cosmetics', headline: 'Make a statement', image: '/assets/beauty-promos/sugar-coral-glamour.webp', monogram: 'S', featured: true, style: 'sugar' },
    { slug: 'huda-beauty', brand: 'Huda Beauty', headline: 'Makeup for your next look', image: '', monogram: 'H', featured: false, style: 'huda' },
    { slug: 'ny-bae', brand: 'Ny Bae', headline: 'Playful colour, everyday', image: '', monogram: 'NY', featured: false, style: 'nybae' },
    { slug: 'pac', brand: 'PAC Cosmetics', headline: 'Tools and colour for artists', image: '', monogram: 'P', featured: false, style: 'pac' },
    { slug: 'miss-claire', brand: 'Miss Claire', headline: 'Everyday beauty picks', image: '', monogram: 'MC', featured: false, style: 'missclaire' },
    { slug: 'lotus-herbals', brand: 'Lotus Herbals', headline: 'Nature-inspired beauty', image: '/assets/beauty-brand-lotus.webp', monogram: 'L', featured: false, style: 'lotus' },
    { slug: 'bella-vita', brand: 'Bella Vita', headline: 'Find your signature scent', image: '/assets/beauty-brand-bella-vita.webp', monogram: 'BV', featured: false, style: 'bellavita' },
    { slug: 'kay-beauty', brand: 'Kay Beauty', headline: 'Colour for every expression', image: '', monogram: 'K', featured: false, style: 'kay' },
    { slug: 'minimalist', brand: 'Minimalist', headline: 'Straightforward skincare', image: '', monogram: 'M', featured: false, style: 'minimalist' },
    { slug: 'plum', brand: 'Plum', headline: 'Goodness that feels good', image: '', monogram: 'P', featured: false, style: 'plum' },
    { slug: 'the-derma-co', brand: 'The Derma Co.', headline: 'Targeted skincare essentials', image: '', monogram: 'DC', featured: false, style: 'dermaco' },
    { slug: 'loreal-paris', brand: "L'Oréal Paris", headline: 'Beauty for every day', image: '/assets/beauty-brand-loreal.webp', monogram: 'LP', featured: false, style: 'loreal' },
    { slug: 'nykaa', brand: 'Nykaa', headline: 'Beauty, all yours', image: '/assets/beauty-brand-collection.webp', monogram: 'N', featured: false, style: 'nykaa' },
    { slug: 'mamaearth', brand: 'Mamaearth', headline: 'Care inspired by nature', image: '', monogram: 'ME', featured: false, style: 'mamaearth' },
    { slug: 'tresemme', brand: 'TRESemmé', headline: 'Salon-inspired hair care', image: '', monogram: 'T', featured: false, style: 'tresemme' },
    { slug: 'dove', brand: 'Dove', headline: 'Everyday care for hair and skin', image: '', monogram: 'D', featured: false, style: 'dove' },
    { slug: 'loreal-professionnel', brand: "L'Oréal Professionnel", headline: 'Professional hair care', image: '', monogram: 'LP', featured: false, style: 'lorealpro' },
    { slug: 'bare-anatomy', brand: 'Bare Anatomy', headline: 'Personalised hair care', image: '', monogram: 'BA', featured: false, style: 'bareanatomy' },
    { slug: 'love-beauty-and-planet', brand: 'Love Beauty and Planet', headline: 'Beauty with a lighter footprint', image: '', monogram: 'LBP', featured: false, style: 'lovebeauty' },
    { slug: 'elf', brand: 'e.l.f. Cosmetics', headline: 'Beauty for every eye, lip and face', image: '', monogram: 'e.l.f.', featured: false, style: 'elf' },
    { slug: 'makeup-revolution', brand: 'Makeup Revolution', headline: 'Makeup made for everyone', image: '', monogram: 'MR', featured: false, style: 'revolution' },
    { slug: 'wet-n-wild', brand: 'Wet n Wild', headline: 'Colourful everyday makeup', image: '', monogram: 'WnW', featured: false, style: 'wetnwild' },
    { slug: 'nyx', brand: 'NYX Professional Makeup', headline: 'Professional makeup, playful colour', image: '', monogram: 'NYX', featured: false, style: 'nyx' },
    { slug: 'milani', brand: 'Milani', headline: 'Colour-rich beauty essentials', image: '', monogram: 'M', featured: false, style: 'milani' },
    { slug: 'revlon', brand: 'Revlon', headline: 'Beauty for bold self-expression', image: '', monogram: 'R', featured: false, style: 'revlon' },
    { slug: 'fenty-beauty', brand: 'Fenty Beauty', headline: 'Beauty for all', image: '', monogram: 'FB', featured: false, style: 'fenty' },
    { slug: 'foxtale', brand: 'Foxtale', headline: 'Skincare for everyday routines', image: '', monogram: 'F', featured: false, style: 'foxtale' },
    { slug: 'aqualogica', brand: 'Aqualogica', headline: 'Hydration-led skincare', image: '', monogram: 'A', featured: false, style: 'aqualogica' },
    { slug: 'himalaya', brand: 'Himalaya', headline: 'Herbal personal care', image: '', monogram: 'H', featured: false, style: 'himalaya' },
    { slug: 'biotique', brand: 'Biotique', headline: 'Advanced Ayurveda beauty care', image: '', monogram: 'B', featured: false, style: 'biotique' },
    { slug: 'bobbi-brown', brand: 'Bobbi Brown', headline: 'Makeup essentials for every day', image: '', monogram: 'BB', featured: false, style: 'bobbibrown' },
    { slug: 'dr-sheths', brand: "Dr. Sheth's", headline: 'Skincare made for Indian skin', image: '', monogram: 'DS', featured: false, style: 'drsheths' },
    { slug: 'deconstruct', brand: 'Deconstruct', headline: 'Straightforward active skincare', image: '', monogram: 'D', featured: false, style: 'deconstruct' },
    { slug: 'conscious-chemist', brand: 'Conscious Chemist', headline: 'Science-led skincare', image: '', monogram: 'CC', featured: false, style: 'consciouschemist' },
    { slug: 'the-ordinary', brand: 'The Ordinary', headline: 'Ingredient-focused skincare', image: '', monogram: 'TO', featured: false, style: 'ordinary' },
    { slug: 'cetaphil', brand: 'Cetaphil', headline: 'Gentle care for sensitive skin', image: '', monogram: 'C', featured: false, style: 'cetaphil' },
    { slug: 'cerave', brand: 'CeraVe', headline: 'Developed with dermatologists', image: '', monogram: 'C', featured: false, style: 'cerave' },
    { slug: 'neutrogena', brand: 'Neutrogena', headline: 'Skincare for everyday needs', image: '', monogram: 'N', featured: false, style: 'neutrogena' },
    { slug: 'nivea', brand: 'NIVEA', headline: 'Trusted skin care', image: '', monogram: 'N', featured: false, style: 'nivea' },
    { slug: 'garnier', brand: 'Garnier', headline: 'Beauty inspired by nature', image: '', monogram: 'G', featured: false, style: 'garnier' },
    { slug: 'ponds', brand: "POND'S", headline: 'Daily skin care essentials', image: '', monogram: 'P', featured: false, style: 'ponds' },
    { slug: 'cosrx', brand: 'COSRX', headline: 'Korean skincare essentials', image: '', monogram: 'C', featured: false, style: 'cosrx' },
    { slug: 'beauty-of-joseon', brand: 'Beauty of Joseon', headline: 'Korean skincare inspired by tradition', image: '', monogram: 'BJ', featured: false, style: 'beautyjoseon' },
  ].map((brand) => ({
    ...brand,
    logoImage: SCREENSHOT_BRAND_LOGO_SLUGS.has(brand.slug)
      ? `/assets/brand-logos/${brand.slug}.${REFERENCE_BRAND_LOGO_PNG_SLUGS.has(brand.slug) ? 'png' : 'webp'}`
      : '',
  }));
  readonly beautyAvailableBrands = signal<Brand[]>([]);
  get beautyBrands(): BeautyBrand[] {
    return this.beautyAvailableBrands().map(item=>{
      const design=this.beautyBrandDesigns.find(b=>b.slug===item.slug);
      return design ? {...design,brand:item.name} : {
        slug:item.slug,brand:item.name,headline:'Explore beauty products',image:'',logoImage:'',
        monogram:item.name.split(/\s+/).slice(0,2).map(x=>x[0]).join('').toUpperCase(),featured:false,style:'default'
      };
    });
  }
  get visibleBeautyIconBrands(): BeautyBrand[] {
    const visible=new Set(this.beautyAvailableBrands().map(b=>b.slug));
    return this.beautyIconBrands.filter(b=>b && visible.has(b.slug));
  }
  readonly beautyTrendingBrands = [
    'blue-heaven', 'elle-18', 'renee', 'faces-canada', 'huda-beauty', 'ny-bae', 'pac', 'miss-claire',
    'swiss-beauty', 'mars', 'lakme', 'colorbar', 'sheglam', 'maybelline', 'sugar', 'mac', 'insight-cosmetics', 'matt-look',
    'dot-and-key', 'pilgrim', 'minimalist', 'plum', 'the-derma-co', 'loreal-paris', 'kay-beauty', 'mamaearth', 'nykaa',
  ].map((slug) => this.beautyBrandDesigns.find((brand) => brand.slug === slug)!);
  readonly beautyIconBrands = ['swiss-beauty', 'mars', 'sugar', 'maybelline', 'dot-and-key', 'pilgrim']
    .map((slug) => this.beautyBrandDesigns.find((brand) => brand.slug === slug)!);
  readonly beautyBestsellerShortcuts: BeautyCategoryShortcut[] = [
    { label: 'Top Deals', slug: 'beauty-cosmetics', icon: '🏷️' },
    { label: 'Liquid Lipstick', slug: 'beauty-cosmetics', icon: '💄' },
    { label: 'Kajal', slug: 'beauty-cosmetics', icon: '✒️' },
    { label: 'Lip & Cheek', slug: 'beauty-cosmetics', icon: '🌺' },
    { label: 'Body Lotion', slug: 'bath-body', icon: '🧴' },
    { label: 'Serum', slug: 'skin-face', icon: '🧪' },
  ];
  readonly beautyPromoSlides: BeautyPromoSlide[] = [
    { id: 'swiss-beauty-everyday', brandSlug: 'swiss-beauty', brand: 'Swiss Beauty', headline: 'Everyday makeup essentials', image: '/assets/beauty-promos/swiss-beauty-everyday.webp' },
    { id: 'faces-canada', brandSlug: 'faces-canada', brand: 'Faces Canada', headline: 'Everyday beauty, elevated', image: '/assets/beauty-promos/faces-canada.webp' },
    { id: 'elle-18-everyday', brandSlug: 'elle-18', brand: 'Elle 18', headline: 'Everyday makeup essentials', image: '/assets/beauty-promos/elle-18-everyday.webp' },
    { id: 'colorbar-bold-looks', brandSlug: 'colorbar', brand: 'Colorbar', headline: 'Bold looks, every day', image: '/assets/beauty-promos/colorbar-bold-looks.webp' },
    { id: 'blue-heaven-essentials', brandSlug: 'blue-heaven', brand: 'Blue Heaven', headline: 'Everyday makeup essentials', image: '/assets/beauty-promos/blue-heaven-essentials.webp' },
    { id: 'insight-everyday-glam', brandSlug: 'insight-cosmetics', brand: 'Insight Cosmetics', headline: 'High-performance makeup for everyday looks', image: '/assets/beauty-promos/insight-everyday-glam.webp' },
    { id: 'lakme-iconic', brandSlug: 'lakme', brand: 'Lakmé', headline: 'Iconic beauty essentials', image: '/assets/beauty-promos/lakme-iconic.webp' },
    { id: 'mac-iconic', brandSlug: 'mac', brand: 'M·A·C', headline: 'Iconic formulas. Bold looks.', image: '/assets/beauty-promos/mac-iconic.webp' },
    { id: 'matt-look-essentials', brandSlug: 'matt-look', brand: 'Matt Look Cosmetics', headline: 'Colour essentials for every look', image: '/assets/beauty-promos/matt-look-essentials.webp' },
    { id: 'mars-trendy', brandSlug: 'mars', brand: 'MARS', headline: 'Trendy makeup for every look', image: '/assets/beauty-promos/mars-trendy.webp' },
    { id: 'maybelline-neon-edit', brandSlug: 'maybelline', brand: 'Maybelline New York', headline: 'Your New York beauty edit', image: '/assets/beauty-promos/maybelline-neon-edit.webp' },
    { id: 'renee-bold-looks', brandSlug: 'renee', brand: 'RENÉE Cosmetics', headline: 'Bold looks, every day', image: '/assets/beauty-promos/renee-bold-looks.webp' },
    { id: 'sheglam-pink-glam', brandSlug: 'sheglam', brand: 'SHEGLAM', headline: 'Pink glam, your way', image: '/assets/beauty-promos/sheglam-pink-glam.webp' },
    { id: 'sugar-coral-glamour', brandSlug: 'sugar', brand: 'SUGAR Cosmetics', headline: 'Colour made to stand out', image: '/assets/beauty-promos/sugar-coral-glamour.webp' },
    { id: 'dot-and-key', brandSlug: 'dot-and-key', brand: 'Dot & Key', headline: 'A brighter skincare routine', image: '/assets/beauty-brand-dot-key.webp' },
  ];
  readonly beautyHeroBanner = this.beautyPromoSlides[0];
  readonly beautyHeroImage = computed(() => mediaAssetUrl('/assets/beauty-reference/hero-right.png'));
  readonly beautyHeroAlt = computed(() => 'Rose-pink NOVA Beauty cosmetics and makeup products');
  readonly beautyShopPromoSlides = this.beautyPromoSlides.filter((slide) =>
    slide.id !== this.beautyHeroBanner.id,
  );
  private beautyBrandTimer: ReturnType<typeof setInterval> | null = null;
  readonly sort = signal('relevance');
  readonly filtersExpanded = signal(false);
  readonly brandFilter = signal('');
  readonly maxPriceFilter = signal<number | null>(null);
  readonly minRatingFilter = signal<number | null>(null);
  readonly inStockOnly = signal(false);
  readonly locationSelectorOpen = signal(false);
  readonly shoppingArea = signal('');
  readonly locationInput = signal('');
  readonly advisorBusy = signal(false);
  readonly advisorError = signal('');
  readonly advisorResult = signal<AdvisorResponse | null>(null);
  readonly advisorQuery = signal('');
  readonly advisorBudget = signal<number | null>(null);
  readonly advisorPreferences = signal('');
  readonly selectedProduct = signal<Product | null>(null);
  readonly productShareMessage = signal('');
  readonly productReviews = signal<ReviewResponse[]>([]);
  readonly reviewsLoading = signal(false);
  readonly reviewError = signal('');
  readonly reviewEligible = signal(false);
  readonly reviewRating = signal(5);
  readonly reviewTitle = signal('');
  readonly reviewBody = signal('');
  readonly reviewBusy = signal(false);
  readonly reviewSubmitted = signal(false);
  readonly reviewHelpfulBusy = signal<number | null>(null);
  readonly reportOpenReviewId = signal<number | null>(null);
  readonly reportReason = signal('NOT_RELEVANT');
  readonly reportDetails = signal('');
  readonly reportedReviewIds = signal<number[]>([]);
  readonly reportBusy = signal(false);
  readonly reviewInsights = signal<ReviewInsightsResponse | null>(null);
  readonly reviewInsightsLoading = signal(false);
  readonly priceHistory = signal<PriceHistoryResponse[]>([]);
  readonly priceAlertTarget = signal<number | null>(null);
  readonly priceAlertMessage = signal('');
  readonly priceAlertBusy = signal(false);
  readonly priceAlerts = signal<PriceAlertResponse[]>([]);
  readonly notifications = signal<NotificationResponse[]>([]);
  readonly pendingReviews = signal<ReviewResponse[]>([]);
  readonly pendingReviewReports = signal<ReviewReportResponse[]>([]);
  readonly pendingSocialReports = signal<SocialMessageReportAdmin[]>([]);
  readonly adminProducts = signal<AdminProduct[]>([]);
  readonly adminOrders = signal<AdminOrderResponse[]>([]);
  readonly adminUsers = signal<AdminUserResponse[]>([]);
  readonly adminSidebarCollapsed = signal(false);
  readonly adminMobileNavOpen = signal(false);
  readonly adminDarkMode = signal(false);
  readonly storefrontThemeMode = signal<'auto' | 'dark' | 'light'>('auto');
  readonly themeClock = signal(Date.now());
  readonly storefrontDarkMode = computed(() => {
    const mode = this.storefrontThemeMode();
    if (mode === 'dark') return true;
    if (mode === 'light') return false;
    const hour = new Date(this.themeClock()).getHours();
    return hour >= 19 || hour < 6;
  });
  readonly adminProfileMenuOpen = signal(false);
  readonly adminAlertMenuOpen = signal(false);
  readonly adminGlobalSearch = signal('');
  readonly adminSearchOpen = signal(false);
  readonly adminProductSearch = signal('');
  readonly adminProductStatus = signal<'ALL' | 'ACTIVE' | 'HIDDEN' | 'LOW_STOCK'>('ALL');
  readonly adminOrderSearch = signal('');
  readonly adminOrderStatus = signal('ALL');
  readonly adminUserSearch = signal('');
  readonly adminUserFilter = signal('ALL');
  readonly activeAdminSection = signal('admin-overview');
  readonly editingAdminProductId = signal<number | null>(null);
  readonly adminProductForm = signal<AdminProductRequest>({ slug: '', name: '', brand: '', categorySlug: 'grocery-kitchen', description: '', featureSummary: '', price: 0, currency: 'INR', stockQuantity: 0, imageTone: 'indigo', priceSource: '' });
  readonly imageUploadBusyId = signal<number | null>(null);
  readonly adminImageAltTexts = signal<Record<number, string>>({});
  readonly adminImageSourceTypes = signal<Record<number, UploadedImageSourceType>>({});
  readonly adminImageSourceReferences = signal<Record<number, string>>({});
  readonly adminImageRightsAttestations = signal<Record<number, boolean>>({});
  readonly adminLoading = signal(false);
  readonly adminBusy = signal(false);
  readonly adminError = signal('');
  readonly adminSuccess = signal('');
  readonly adminProductId = signal<number | null>(null);
  readonly adminPrice = signal<number | null>(null);
  readonly adminPriceSource = signal('manual seller catalogue review');
  readonly activityLoading = signal(false);
  readonly activityError = signal('');
  readonly unreadCount = computed(() => this.notifications().filter((item) => !item.readAt).length);
  readonly filteredAdminProducts = computed(() => {
    const query = this.adminProductSearch().trim().toLocaleLowerCase();
    const status = this.adminProductStatus();
    return this.adminProducts().filter((product) => {
      const matchesQuery = !query || [product.name, product.brand, product.slug, product.category]
        .some((value) => value.toLocaleLowerCase().includes(query));
      const matchesStatus = status === 'ALL'
        || (status === 'ACTIVE' && product.active)
        || (status === 'HIDDEN' && !product.active)
        || (status === 'LOW_STOCK' && product.active && product.stockQuantity <= 5);
      return matchesQuery && matchesStatus;
    });
  });
  readonly filteredAdminOrders = computed(() => {
    const query = this.adminOrderSearch().trim().toLocaleLowerCase();
    const status = this.adminOrderStatus();
    return this.adminOrders().filter((order) => {
      const matchesQuery = !query || [order.orderNumber, order.customerName, order.customerEmail,
        ...order.items.map((item) => item.name)].some((value) => value.toLocaleLowerCase().includes(query));
      return matchesQuery && (status === 'ALL' || order.status === status);
    });
  });
  readonly filteredAdminUsers = computed(() => {
    const query = this.adminUserSearch().trim().toLocaleLowerCase();
    const filter = this.adminUserFilter();
    return this.adminUsers().filter((user) => {
      const matchesQuery = !query || [user.displayName, user.email, user.phone ?? '', user.referralCode,
        user.locale, ...user.roles, ...user.shoppingInterests]
        .some((value) => value.toLocaleLowerCase().includes(query));
      const matchesFilter = filter === 'ALL'
        || ((filter === 'ACTIVE' || filter === 'SUSPENDED')
          ? user.status === filter
          : user.roles.includes(filter));
      return matchesQuery && matchesFilter;
    });
  });
  readonly lowStockAdminCount = computed(() => this.adminProducts()
    .filter((product) => product.active && product.stockQuantity <= 5).length);
  readonly openAdminOrderCount = computed(() => this.adminOrders()
    .filter((order) => order.status === 'PLACED' || order.status === 'CONFIRMED').length);
  readonly adminAttentionCount = computed(() => this.pendingReviews().length + this.pendingReviewReports().length
    + this.pendingSocialReports().length
    + this.adminProducts().filter((product) => product.imageModerationStatus === 'PENDING').length);
  readonly adminNavGroups = computed<AdminNavigationGroup[]>(() => [
    { label: 'Overview', items: [{ label: 'Dashboard', icon: '◫', section: 'admin-overview', route: '/admin/dashboard' }] },
    { label: 'Catalogue', items: [
      { label: 'Products', icon: '▦', section: 'admin-products', route: '/admin/products' },
      { label: 'Storefront Management', icon: '▧', section: 'admin-storefront', route: '/admin/storefront' },
      { label: 'Categories & brands', icon: '◇', section: 'admin-catalog-structure', route: '/admin/categories' },
      { label: 'Pricing', icon: '₹', section: 'admin-pricing', route: '/admin/pricing' },
    ] },
    { label: 'Operations', items: [
      { label: 'Orders', icon: '▤', section: 'admin-orders', route: '/admin/orders' },
      { label: 'Accounts', icon: '♙', section: 'admin-accounts', route: '/admin/accounts' },
    ] },
    { label: 'Trust & safety', items: [
      { label: 'Review queue', icon: '✦', section: 'admin-moderation', route: '/admin/reviews' },
      { label: 'Review reports', icon: '⚑', section: 'admin-review-reports', route: '/admin/review-reports' },
      { label: 'Group safety', icon: '♧', section: 'admin-social-reports', route: '/admin/group-safety' },
    ] },
  ]);
  readonly activeAdminSectionLabel = computed(() => this.adminNavGroups().flatMap((group) => group.items)
    .find((item) => item.section === this.activeAdminSection())?.label ?? 'Dashboard');
  readonly adminGlobalSearchResults = computed<AdminSearchResult[]>(() => {
    const query = this.adminGlobalSearch().trim().toLocaleLowerCase();
    if (!query) return [];
    const results: AdminSearchResult[] = [];
    for (const product of this.adminProducts()) {
      if (`${product.name} ${product.brand} ${product.slug} ${product.category}`.toLocaleLowerCase().includes(query)) {
        results.push({ kind: 'Product', label: product.name, detail: `${product.brand} · ${product.stockQuantity} in stock`, section: 'admin-products', filter: product.name });
      }
    }
    for (const order of this.adminOrders()) {
      if (`${order.orderNumber} ${order.customerName} ${order.customerEmail} ${order.items.map((item) => item.name).join(' ')}`.toLocaleLowerCase().includes(query)) {
        results.push({ kind: 'Order', label: order.orderNumber, detail: `${order.customerName} · ${order.status.toLocaleLowerCase()}`, section: 'admin-orders', filter: order.orderNumber });
      }
    }
    for (const user of this.adminUsers()) {
      if (`${user.displayName} ${user.email} ${user.roles.join(' ')}`.toLocaleLowerCase().includes(query)) {
        results.push({ kind: 'Account', label: user.displayName, detail: `${user.email} · ${user.roles.join(', ')}`, section: 'admin-accounts', filter: user.email });
      }
    }
    for (const category of this.adminCategories()) {
      if (`${category.name} ${category.slug}`.toLocaleLowerCase().includes(query)) {
        results.push({ kind: 'Category', label: category.name, detail: category.parentId ? 'Category · nested' : 'Category · top level', section: 'admin-catalog-structure', filter: '' });
      }
    }
    for (const brand of this.adminBrands()) {
      if (`${brand.name} ${brand.slug}`.toLocaleLowerCase().includes(query)) {
        results.push({ kind: 'Brand', label: brand.name, detail: 'Brand', section: 'admin-catalog-structure', filter: '' });
      }
    }
    return results.slice(0, 8);
  });
  readonly adminAlertItems = computed<AdminAlertItem[]>(() => {
    const items: AdminAlertItem[] = [];
    const orders = this.openAdminOrderCount();
    const lowStock = this.lowStockAdminCount();
    const reviews = this.pendingReviews().length;
    const reviewReports = this.pendingReviewReports().length;
    const socialReports = this.pendingSocialReports().length;
    const images = this.adminProducts().filter((product) => product.imageModerationStatus === 'PENDING').length;
    if (orders) items.push({ label: 'Orders need review', detail: 'Placed or confirmed orders', count: orders, section: 'admin-orders' });
    if (lowStock) items.push({ label: 'Low stock listings', detail: 'Active products with five or fewer units', count: lowStock, section: 'admin-products' });
    if (reviews) items.push({ label: 'Reviews awaiting moderation', detail: 'Customer reviews', count: reviews, section: 'admin-moderation' });
    if (reviewReports) items.push({ label: 'Review reports', detail: 'Customer-submitted reports', count: reviewReports, section: 'admin-review-reports' });
    if (socialReports) items.push({ label: 'Group message reports', detail: 'Messages flagged by shoppers', count: socialReports, section: 'admin-social-reports' });
    if (images) items.push({ label: 'Product images awaiting review', detail: 'Image provenance and rights checks', count: images, section: 'admin-products' });
    return items;
  });
  readonly adminAlertCount = computed(() => this.adminAlertItems().reduce((total, item) => total + item.count, 0));
  readonly authMode = signal<'login' | 'register'>('login');
  readonly authEmail = signal('');
  readonly authPassword = signal('');
  readonly authName = signal('');
  readonly authBusy = signal(false);
  readonly authError = signal('');
  readonly authNotice = signal('');
  readonly authReferralCode = signal('');
  readonly forgotPasswordMode = signal(false);
  readonly passwordResetToken = signal('');
  readonly passwordResetValue = signal('');
  readonly emailActionBusy = signal(false);
  readonly orders = signal<OrderResponse[]>([]);
  readonly latestOrder = signal<OrderResponse | null>(null);
  readonly ordersLoading = signal(false);
  readonly orderBusy = signal(false);
  readonly orderError = signal('');
  readonly orderReceipt = signal<OrderReceiptResponse | null>(null);
  readonly receiptBusyId = signal<number | null>(null);
  readonly supportOrderId = signal<number | null>(null);
  readonly supportQuestion = signal('');
  readonly supportResponse = signal<OrderSupportResponse | null>(null);
  readonly supportBusy = signal(false);
  readonly supportError = signal('');
  readonly budgetPlans = signal<BudgetResponse[]>([]);
  readonly budgetLoading = signal(false);
  readonly budgetBusy = signal(false);
  readonly budgetError = signal('');
  readonly budgetName = signal('My shopping plan');
  readonly budgetAmount = signal<number | null>(10000);
  readonly budgetPriorities = signal('');
  readonly budgetProductId = signal<number | null>(null);
  readonly budgetQuantity = signal(1);
  readonly budgetSuggestions = signal<Record<number, BudgetSuggestionResponse>>({});
  readonly budgetSuggestionsBusy = signal<number | null>(null);
  readonly comparisonPriorities = signal('');
  readonly comparisonVerdict = signal<ComparisonVerdictResponse | null>(null);
  readonly comparisonBusy = signal(false);
  readonly comparisonError = signal('');
  readonly comparisonSharedProducts = signal<Product[] | null>(null);
  readonly comparisonShareUrl = signal('');
  readonly comparisonShareId = signal<number | null>(null);
  readonly comparisonShareBusy = signal(false);
  readonly comparisonShareLinks = signal<ComparisonShareLinkSummary[]>([]);
  readonly referralSummary = signal<{ referralCode: string; totalReferrals: number; qualifiedReferrals: number; pendingReferrals: number; disclosure: string } | null>(null);
  readonly accountProfile = signal<ProfileResponse | null>(null);
  readonly addresses = signal<AddressResponse[]>([]);
  readonly profileName = signal('');
  readonly profilePhone = signal('');
  readonly profileLocale = signal('en-IN');
  readonly profileInterests = signal<string[]>([]);
  readonly profileBusy = signal(false);
  readonly profileMessage = signal('');
  readonly addressName = signal('');
  readonly addressLine1 = signal('');
  readonly addressLine2 = signal('');
  readonly addressCity = signal('');
  readonly addressRegion = signal('');
  readonly addressPostalCode = signal('');
  readonly addressCountry = signal('IN');
  readonly addressDefault = signal(false);
  readonly addressBusy = signal(false);
  readonly addressMessage = signal('');
  readonly editingAddressId = signal<number | null>(null);
  readonly selectedAddressId = signal<number | null>(null);
  readonly recipientName = signal('');
  readonly shippingLine1 = signal('');
  readonly shippingLine2 = signal('');
  readonly shippingCity = signal('');
  readonly shippingRegion = signal('');
  readonly shippingPostalCode = signal('');
  readonly shippingCountry = signal('IN');
  readonly bagCount = computed(() => this.api.cart().reduce((sum, line) => sum + line.quantity, 0));
  readonly subtotal = computed(() => this.api.cart().reduce((sum, line) => sum + line.product.price * line.quantity, 0));
  readonly topCategories = computed(() => {
    const order = ['grocery-kitchen', 'snacks-drinks', 'beauty-personal-care', 'household-essentials', 'other-categories', 'electronics-technology'];
    return this.categories().filter((item) => (item.parentId ?? null) === null).sort((a, b) => order.indexOf(a.slug) - order.indexOf(b.slug));
  });
  readonly storefrontNavItems: StorefrontNavItem[] = [
    { label: 'All', categorySlug: null, icon: 'all' },
    { label: 'Home', categorySlug: 'home-lifestyle', icon: 'home' },
    { label: 'Toys', categorySlug: 'toys', icon: 'toys' },
    { label: 'Fresh', categorySlug: 'vegetables-fruits', icon: 'fresh' },
    { label: 'Electronics', categorySlug: 'electronics', icon: 'electronics' },
    { label: 'Mobiles', categorySlug: 'everyday', icon: 'mobiles' },
    { label: 'Beauty', categorySlug: 'beauty-cosmetics', icon: 'beauty' },
    { label: 'Fashion', categorySlug: 'fashion', icon: 'fashion' },
    { label: 'Pharmacy', categorySlug: 'health-pharma', icon: 'pharmacy' },
  ];
  readonly categoryGroups = computed<StorefrontCategoryGroup[]>(() => {
    const all = this.categories();
    const groupOrder = ['grocery-kitchen', 'snacks-drinks', 'beauty-personal-care', 'household-essentials', 'other-categories', 'electronics-technology'];
    const childOrder: Record<string, string[]> = {
      'grocery-kitchen': ['vegetables-fruits', 'atta-rice-dal', 'oil-ghee-masala', 'dairy-bread-eggs', 'bakery-biscuits', 'dry-fruits-cereals', 'chicken-meat-fish', 'kitchenware'],
      'snacks-drinks': ['chips-namkeen', 'sweets-chocolates', 'drinks-juices', 'tea-coffee-health-drinks', 'instant-food', 'sauces-spreads', 'frozen-food', 'ice-cream'],
      'beauty-personal-care': ['bath-body', 'hair-care', 'skin-face', 'beauty-cosmetics', 'feminine-hygiene', 'baby-care', 'health-pharma', 'sexual-wellness'],
      'household-essentials': ['home-lifestyle', 'cleaners-supplies', 'electronics', 'stationery-games'],
      'other-categories': ['fashion', 'footwear', 'accessories', 'toys', 'sports', 'pet-supplies', 'automotive'],
      'electronics-technology': ['audio', 'workspace', 'home', 'wearables', 'everyday'],
    };
    return all.filter((item) => (item.parentId ?? null) === null)
      .sort((a, b) => groupOrder.indexOf(a.slug) - groupOrder.indexOf(b.slug))
      .map((root) => {
        const order = childOrder[root.slug] ?? [];
        const children = all.filter((item) => item.parentId === root.id)
          .sort((a, b) => order.indexOf(a.slug) - order.indexOf(b.slug));
        return { root, categories: children };
      });
  });
  readonly visibleProducts = computed(() => {
    if (this.activeView() === 'saved') return this.api.session()
      ? this.api.wishlistProducts()
      : this.products().filter((product) => this.api.saved().includes(product.slug));
    if (this.activeView() === 'compare') return this.comparisonSharedProducts()
      ?? this.products().filter((product) => this.api.compare().includes(product.slug));
    return this.products();
  });
  readonly filteredCatalogProducts = computed(() => {
    let items = this.visibleProducts();
    const category = this.category();
    if (this.activeView() === 'discover' && category && category !== 'beauty-cosmetics'
        && this.categories().some(item => item.slug === category)
        && !this.loading() && !this.error() && !items.length && !this.query().trim()) {
      items = quickCatalogPreviews(category);
    }
    if (this.activeView() !== 'discover') return items;
    const brand = this.brandFilter().trim().toLowerCase();
    const search = this.query().trim().toLowerCase();
    const beautyFilter = this.beautyProductFilter();
    const maxPrice = this.maxPriceFilter();
    const minRating = this.minRatingFilter();
    if (brand) items = items.filter((item) => item.brand.toLowerCase() === brand);
    if (search) items = items.filter((item) => `${item.name} ${item.brand} ${item.category}`.toLowerCase().includes(search));
    if (this.category() === 'beauty-cosmetics' && !this.beautyBrandPageSlug() && beautyFilter !== 'All Products') {
      const terms: Record<string, string[]> = {
        Makeup: ['makeup', 'cosmetic', 'lip', 'mascara', 'kajal', 'concealer', 'foundation', 'blush', 'eyeliner'],
        Skincare: ['skin', 'skincare', 'face', 'serum', 'moistur', 'cleanser', 'sunscreen', 'toner'],
        Haircare: ['hair', 'shampoo', 'conditioner', 'scalp'],
        Fragrance: ['fragrance', 'perfume', 'deodorant', 'body mist'],
      };
      const matchingTerms = terms[beautyFilter] ?? [];
      items = items.filter((item) => matchingTerms.some((term) => `${item.name} ${item.category}`.toLowerCase().includes(term)));
    }
    if (maxPrice !== null) items = items.filter((item) => item.price <= maxPrice);
    if (minRating !== null) items = items.filter((item) => (item.ratingAverage ?? 0) >= minRating);
    if (this.inStockOnly()) items = items.filter((item) => item.inStock);
    return items;
  });
  readonly beautyReferenceProducts = computed(() => {
    const products = [...this.filteredCatalogProducts()];
    if (this.sort() === 'price-asc') return products.sort((a,b)=>a.price-b.price);
    if (this.sort() === 'price-desc') return products.sort((a,b)=>b.price-a.price);
    if (this.sort() === 'name') return products.sort((a,b)=>a.name.localeCompare(b.name));
    return products;
  });
  readonly swissStorefrontProducts = computed(() => {
    const query=this.swissSearch().trim().toLowerCase(), selections=this.swissFilterSelections();
    let items=this.filteredCatalogProducts().filter(p=>{
      const text=[p.name,p.description,p.featureSummary].join(' ').toLowerCase();
      return (!query || text.includes(query)) && (this.swissMaxPrice()>=949 || p.price<=this.swissMaxPrice())
        && (Object.keys(selections) as SwissBeautyFacet[]).every(key=>
          !selections[key]?.length || selections[key]!.some(value=>text.includes(value.toLowerCase())));
    });
    if(this.swissSort()==='price-asc') items=items.sort((a,b)=>a.price-b.price);
    if(this.swissSort()==='price-desc') items=items.sort((a,b)=>b.price-a.price);
    return items;
  });

  ngOnInit(): void {
    this.syncAdminPortalRoute();
    this.restoreAdminPreferences();
    this.restoreStorefrontTheme();
    if (typeof window !== 'undefined') {
      this.storefrontThemeTimer = window.setInterval(() => this.themeClock.set(Date.now()), 60_000);
      this.resumeBeautyBrandAutoplay();
    }
    this.router.events.pipe(filter((event) => event instanceof NavigationEnd)).subscribe(() => this.syncAdminPortalRoute(true));
    const params = typeof window === 'undefined' ? null : new URLSearchParams(window.location.search);
    const inviteToken = params?.get('invite') ?? null;
    const referralCode = params?.get('ref') ?? null;
    const verifyEmailToken = params?.get('verifyEmail') ?? null;
    const resetToken = params?.get('resetPassword') ?? null;
    const comparisonToken = params?.get('comparisonShare') ?? null;
    const productSlug = params?.get('product') ?? null;
    if (inviteToken) {
      this.socialJoinToken.set(inviteToken);
      this.activeView.set('social');
    }
    if (referralCode) {
      this.authReferralCode.set(referralCode.slice(0, 24));
      this.authMode.set('register');
      this.activeView.set('account');
    }
    if (resetToken) {
      this.passwordResetToken.set(resetToken);
      this.activeView.set('account');
      this.authMode.set('login');
    }
    if (comparisonToken) {
      this.activeView.set('compare');
      this.api.comparisonShare(comparisonToken).subscribe({
        next: (shared) => {
          this.comparisonSharedProducts.set(shared.products);
          this.api.setCompareSlugs(shared.products.map((product) => product.slug));
        },
        error: () => this.comparisonError.set('This comparison link has expired or was revoked.'),
      });
    }
    if (productSlug) {
      this.activeView.set('discover');
      this.api.productBySlug(productSlug).subscribe({
        next: (product) => this.openProduct(product),
        error: () => this.productShareMessage.set('This product link is unavailable.'),
      });
    }
    if (verifyEmailToken) {
      this.activeView.set('account');
      this.emailActionBusy.set(true);
      this.api.confirmEmailVerification(verifyEmailToken).pipe(finalize(() => this.emailActionBusy.set(false))).subscribe({
        next: (response) => {
          this.authNotice.set(response.message);
          this.authMode.set('login');
          this.clearActionQuery('verifyEmail');
        },
        error: () => {
          this.authError.set('That verification link is invalid, expired, or already used. Request a new link and try again.');
          this.clearActionQuery('verifyEmail');
        },
      });
    }
    this.api.categories().subscribe({
      next: (items) => this.categories.set(items),
      error: () => this.categories.set([]),
    });
    this.api.brands('beauty-cosmetics').subscribe({
      next:items=>{
        this.beautyAvailableBrands.set(items);
        if(typeof window!=='undefined' && window.location.pathname.startsWith('/brand/')) this.syncAdminPortalRoute(true);
      },
      error:()=>this.beautyAvailableBrands.set([])
    });
    this.api.brands().subscribe({
      next: (items) => {
        this.brands.set(items);
        if (typeof window !== 'undefined' && window.location.pathname.startsWith('/brand/')) this.syncAdminPortalRoute(true);
      },
      error: () => this.brands.set([]),
    });
    this.api.storefrontCampaigns('home').subscribe({
      next: (items) => this.homepageCampaigns.set(items),
      error: () => this.homepageCampaigns.set([]),
    });
    this.api.storefrontCampaigns('beauty').subscribe({
      next: (items) => this.beautyCampaigns.set(items),
      error: () => this.beautyCampaigns.set([]),
    });
    if (typeof window !== 'undefined') {
      this.shoppingArea.set(window.localStorage.getItem('nova.shopping-area.v1') ?? '');
      try {
        const recent = JSON.parse(window.localStorage.getItem('nova.recent-searches.v1') ?? '[]');
        if (Array.isArray(recent)) this.recentSearches.set(recent.filter((item): item is string => typeof item === 'string').slice(0, 6));
      } catch { this.recentSearches.set([]); }
    }
    if (this.api.session()) {
      this.api.currentUser().subscribe({
        next: () => {
          this.api.loadCart(); this.api.loadWishlist(); this.loadBudgets(); this.loadAccountData(); this.loadRecommendations();
          if (this.activeView() === 'social') this.loadSocialGroups();
          if (this.adminPortalMode() && this.isAdmin()) this.loadAdmin();
        },
        error: () => this.api.endSession(),
      });
    }
    this.loadProducts();
  }

  ngOnDestroy(): void {
    if (this.storefrontThemeTimer !== null && typeof window !== 'undefined') {
      window.clearInterval(this.storefrontThemeTimer);
      this.storefrontThemeTimer = null;
    }
    this.pauseBeautyBrandAutoplay();
  }

  readonly productPage = signal(0);
  readonly productTotal = signal(0);
  readonly loadingMore = signal(false);
  loadProducts(): void {
    this.productPage.set(0); this.productTotal.set(0); this.loadingMore.set(false);
    const requestId = ++this.productLoadId;
    this.loading.set(true);
    this.error.set('');
    this.api.products(this.query(), this.beautyBrandPageSlug() ? '' : this.category(), this.sort(), this.brandFilter())
      .pipe(finalize(() => { if (requestId === this.productLoadId) this.loading.set(false); }))
      .subscribe({
        next: (page) => { if (requestId === this.productLoadId) {
          this.products.set(page.content); this.productTotal.set(page.totalElements);
        } },
        error: () => { if (requestId === this.productLoadId) this.error.set('NOVA API is not responding. Start PostgreSQL and the Spring Boot service, then try again.'); },
      });
  }

  loadMoreProducts(): void {
    if (this.loadingMore()) return;
    const requestId=this.productLoadId, page=this.productPage()+1;
    this.loadingMore.set(true);
    this.api.products(this.query(),this.beautyBrandPageSlug() ? '' : this.category(),this.sort(),this.brandFilter(),page).subscribe({
      next: result=>{if(requestId===this.productLoadId){
        this.products.update(items=>[...items,...result.content]); this.productPage.set(page);
        this.productTotal.set(result.totalElements); this.loadingMore.set(false);
      }},
      error:()=>{if(requestId===this.productLoadId){this.loadingMore.set(false);this.error.set('Could not load more products. Try again.');}}
    });
  }

  setView(view: ViewName): void {
    this.activeView.set(view);
    this.selectedProduct.set(null);
    if (view === 'account') {
      if (!window.location.pathname.startsWith('/account')) void this.router.navigateByUrl('/account');
    } else if (window.location.pathname.startsWith('/account')) {
      void this.router.navigateByUrl('/');
    }
    if (view === 'discover') {
      this.category.set('');
      if (typeof window !== 'undefined') {
        if (window.location.pathname.startsWith('/category/') || window.location.pathname.startsWith('/collections/') || window.location.pathname === '/beauty' || window.location.pathname.startsWith('/brand/') || window.location.pathname === '/brands') void this.router.navigateByUrl('/');
        window.scrollTo({ top: 0, behavior: 'smooth' });
      }
    }
    if (view === 'orders') this.loadOrders();
    if (view === 'saved' && this.api.session()) this.api.loadWishlist();
    if (view === 'budget') this.loadBudgets();
    if (view === 'activity') this.loadActivity();
    if (view === 'compare' && this.api.session()) this.loadComparisonShares();
    if (view === 'social') this.loadSocialGroups();
    if (view === 'admin') {
      this.authMode.set('login');
      this.loadAdmin();
    }
    if (view === 'discover' && this.api.session()) this.loadRecommendations();
    if (view === 'account' && this.api.session()) this.loadAccountData();
  }

  openAdminPortal(): void {
    this.adminPortalMode.set(true);
    this.setView('admin');
    void this.router.navigateByUrl('/admin/dashboard');
  }

  returnToStorefront(): void {
    this.adminPortalMode.set(false);
    this.setView('discover');
    void this.router.navigateByUrl('/');
  }

  scrollToAdminSection(id: string): void {
    this.activeAdminSection.set(id);
    const routeBySection: Record<string, string> = {
      'admin-overview': '/admin/dashboard',
      'admin-products': '/admin/products',
      'admin-storefront': '/admin/storefront',
      'admin-catalog-structure': '/admin/categories',
      'admin-pricing': '/admin/pricing',
      'admin-orders': '/admin/orders',
      'admin-accounts': '/admin/accounts',
      'admin-moderation': '/admin/reviews',
      'admin-review-reports': '/admin/review-reports',
      'admin-social-reports': '/admin/group-safety',
    };
    this.closeAdminNavigation();
    void this.router.navigateByUrl(routeBySection[id] ?? '/admin/dashboard');
  }

  closeAdminNavigation(): void {
    this.adminMobileNavOpen.set(false);
    this.adminProfileMenuOpen.set(false);
    this.adminAlertMenuOpen.set(false);
    this.adminSearchOpen.set(false);
  }

  toggleAdminNavigation(): void {
    if (typeof window !== 'undefined' && window.matchMedia('(max-width: 900px)').matches) {
      this.adminMobileNavOpen.update((open) => !open);
      return;
    }
    this.adminSidebarCollapsed.update((collapsed) => !collapsed);
    try { window.localStorage.setItem('nova.admin.sidebar-collapsed.v1', String(this.adminSidebarCollapsed())); } catch { /* local preference is optional */ }
  }

  toggleAdminTheme(): void {
    this.adminDarkMode.update((dark) => !dark);
    try { window.localStorage.setItem('nova.admin.theme.v1', this.adminDarkMode() ? 'dark' : 'light'); } catch { /* local preference is optional */ }
  }

  cycleStorefrontTheme(): void {
    const next = this.storefrontThemeMode() === 'auto' ? 'dark' : this.storefrontThemeMode() === 'dark' ? 'light' : 'auto';
    this.storefrontThemeMode.set(next);
    this.themeClock.set(Date.now());
    try { window.localStorage.setItem('nova.storefront.theme.v1', next); } catch { /* local preference is optional */ }
  }

  storefrontThemeLabel(): string {
    const mode = this.storefrontThemeMode();
    return mode === 'auto' ? 'Auto' : mode === 'dark' ? 'Dark' : 'Light';
  }

  storefrontThemeSwitchLabel(): string {
    const current = this.storefrontThemeMode();
    const next = current === 'auto' ? 'Dark' : current === 'dark' ? 'Light' : 'Auto';
    return `Display mode: ${this.storefrontThemeLabel()}. Switch to ${next}.`;
  }

  onAdminGlobalSearchChange(value: string): void {
    this.adminGlobalSearch.set(value);
    this.adminSearchOpen.set(true);
  }

  openAdminSearchResult(result: AdminSearchResult): void {
    if (result.kind === 'Product') this.adminProductSearch.set(result.filter);
    if (result.kind === 'Order') this.adminOrderSearch.set(result.filter);
    if (result.kind === 'Account') this.adminUserSearch.set(result.filter);
    this.scrollToAdminSection(result.section);
  }

  openAdminAlert(item: AdminAlertItem): void {
    if (item.section === 'admin-products' && item.label === 'Low stock listings') this.adminProductStatus.set('LOW_STOCK');
    this.scrollToAdminSection(item.section);
  }

  adminNavigationBadge(section: string): number {
    if (section === 'admin-products') return this.lowStockAdminCount();
    if (section === 'admin-orders') return this.openAdminOrderCount();
    if (section === 'admin-moderation') return this.pendingReviews().length;
    if (section === 'admin-review-reports') return this.pendingReviewReports().length;
    if (section === 'admin-social-reports') return this.pendingSocialReports().length;
    return 0;
  }

  private restoreAdminPreferences(): void {
    if (typeof window === 'undefined') return;
    try {
      this.adminSidebarCollapsed.set(window.localStorage.getItem('nova.admin.sidebar-collapsed.v1') === 'true');
      this.adminDarkMode.set(window.localStorage.getItem('nova.admin.theme.v1') === 'dark');
    } catch { /* browser storage may be unavailable */ }
  }

  private storefrontThemeTimer: ReturnType<typeof setInterval> | null = null;

  private restoreStorefrontTheme(): void {
    if (typeof window === 'undefined') return;
    try {
      const saved = window.localStorage.getItem('nova.storefront.theme.v1');
      if (saved === 'auto' || saved === 'dark' || saved === 'light') this.storefrontThemeMode.set(saved);
    } catch { /* browser storage may be unavailable */ }
    this.themeClock.set(Date.now());
  }

  @HostListener('document:click', ['$event'])
  closeAdminMenusOutside(event: MouseEvent): void {
    if (event.target instanceof Element && !event.target.closest('.storefront-more-control') && !event.target.closest('.mobile-more-trigger')) {
      this.storefrontMoreOpen.set(false);
    }
    if (!this.adminPortalMode() || !(event.target instanceof Element)) return;
    const target = event.target;
    if (!target.closest('.admin-global-search')) this.adminSearchOpen.set(false);
    if (!target.closest('.admin-profile-control')) this.adminProfileMenuOpen.set(false);
    if (!target.closest('.admin-alert-control')) this.adminAlertMenuOpen.set(false);
    if (this.adminMobileNavOpen() && !target.closest('.admin-sidebar') && !target.closest('.admin-menu-toggle')) this.adminMobileNavOpen.set(false);
  }

  @HostListener('document:keydown.escape')
  closeAdminMenusOnEscape(): void {
    this.storefrontMoreOpen.set(false);
    this.adminSearchOpen.set(false);
    this.adminProfileMenuOpen.set(false);
    this.adminAlertMenuOpen.set(false);
    this.adminMobileNavOpen.set(false);
  }

  private syncAdminPortalRoute(loadProducts = false): void {
    if (typeof window === 'undefined') return;
    const path = window.location.pathname.replace(/\/+$/, '') || '/';
    this.collectionPage.set(/^\/collections\/[^/]+$/.test(path));
    const isAdminRoute = path === '/admin' || path.startsWith('/admin/');
    this.adminPortalMode.set(isAdminRoute);
    if (isAdminRoute) {
      this.activeView.set('admin');
      const sectionByRoute: Record<string, string> = {
        '/admin': 'admin-overview',
        '/admin/dashboard': 'admin-overview',
        '/admin/products': 'admin-products',
        '/admin/storefront': 'admin-storefront',
        '/admin/categories': 'admin-catalog-structure',
        '/admin/pricing': 'admin-pricing',
        '/admin/orders': 'admin-orders',
        '/admin/accounts': 'admin-accounts',
        '/admin/reviews': 'admin-moderation',
        '/admin/review-reports': 'admin-review-reports',
        '/admin/group-safety': 'admin-social-reports',
      };
      this.activeAdminSection.set(sectionByRoute[path] ?? 'admin-overview');
    }
    else {
      if (this.collectionPage()) {
        this.activeView.set('discover'); this.category.set(''); this.brandFilter.set('');
        this.beautyBrandPageSlug.set(''); this.beautyBrandDirectoryOpen.set(false);
        return;
      }
      if (path === '/account' || path.startsWith('/account/')) {
        this.activeView.set('account');
        if (this.category()) this.category.set('');
        return;
      }
      const brandMatch = path.match(/^\/brand\/([^/]+)$/);
      if (brandMatch) {
        const slug = decodeURIComponent(brandMatch[1]);
        const brand = this.beautyBrands.find((item) => item.slug === slug);
        if (!brand) {
          this.activeView.set('discover'); this.category.set(''); this.beautyBrandPageSlug.set('');
          this.beautyBrandDirectoryOpen.set(false);
          this.brandFilter.set(this.brands().find(item => item.slug === slug)?.name ?? '');
          if (loadProducts) this.loadProducts();
          return;
        }
        this.activeView.set('discover');
        this.beautyBrandPageSlug.set(slug);
        this.beautyBrandDirectoryOpen.set(false);
        this.category.set('beauty-cosmetics');
        this.query.set('');
        this.brandFilter.set(brand?.brand ?? '');
        if (loadProducts) this.loadProducts();
        return;
      }
      if (path === '/brands') {
        this.activeView.set('discover');
        this.beautyBrandPageSlug.set('');
        this.beautyBrandDirectoryOpen.set(true);
        this.category.set('beauty-cosmetics');
        this.query.set('');
        this.brandFilter.set('');
        if (loadProducts) this.loadProducts();
        return;
      }
      const categoryMatch = path === '/beauty' ? [path, 'beauty-cosmetics'] : path.match(/^\/category\/([^/]+)$/);
      if (categoryMatch) {
        const slug = decodeURIComponent(categoryMatch[1]);
        this.activeView.set('discover');
        this.beautyBrandPageSlug.set('');
        this.beautyBrandDirectoryOpen.set(false);
        this.brandFilter.set('');
        if (this.category() !== slug) {
          this.category.set(slug);
          this.query.set('');
          if (loadProducts) this.loadProducts();
        }
      } else {
        this.beautyBrandPageSlug.set('');
        this.beautyBrandDirectoryOpen.set(false);
        this.brandFilter.set('');
        if (this.activeView() === 'admin') this.activeView.set('discover');
        if (this.category()) {
          this.category.set('');
          if (loadProducts && this.activeView() === 'discover') this.loadProducts();
        }
      }
    }
  }

  toggleComparedProduct(slug: string): void {
    if (this.comparisonSharedProducts()) {
      this.comparisonSharedProducts.update((items) => (items ?? []).filter((product) => product.slug !== slug));
    }
    this.api.toggleCompare(slug);
    this.comparisonVerdict.set(null);
    this.comparisonError.set('');
  }

  setComparisonPriorities(value: string): void {
    this.comparisonPriorities.set(value);
    this.comparisonVerdict.set(null);
  }

  requestComparisonVerdict(): void {
    const selected = this.visibleProducts();
    const priorities = this.comparisonPriorities().trim();
    if (selected.length < 2 || selected.length > 4 || !priorities || this.comparisonBusy()) return;
    this.comparisonBusy.set(true);
    this.comparisonError.set('');
    this.comparisonVerdict.set(null);
    this.api.comparisonVerdict(selected.map((product) => product.id), priorities)
      .pipe(finalize(() => this.comparisonBusy.set(false))).subscribe({
        next: (verdict) => this.comparisonVerdict.set(verdict),
        error: () => this.comparisonError.set('NOVA could not compare these catalogue items. Please retry.'),
      });
  }

  createComparisonShare(): void {
    const selected = this.visibleProducts();
    if (selected.length < 2 || selected.length > 4 || !this.api.session() || this.comparisonShareBusy()) return;
    this.comparisonShareBusy.set(true);
    this.comparisonError.set('');
    this.api.createComparisonShare(selected.map((product) => product.id), 30)
      .pipe(finalize(() => this.comparisonShareBusy.set(false))).subscribe({
        next: (created) => {
          this.comparisonShareId.set(created.id);
          this.comparisonShareUrl.set(`${window.location.origin}/?comparisonShare=${encodeURIComponent(created.token)}`);
          this.comparisonShareLinks.update((links) => [{ id: created.id, createdAt: new Date().toISOString(), expiresAt: created.expiresAt }, ...links]);
        },
        error: (error: HttpErrorResponse) => this.comparisonError.set(error.error?.detail ?? 'NOVA could not create a comparison link.'),
      });
  }

  revokeComparisonShare(shareId = this.comparisonShareId()): void {
    const id = shareId;
    if (!id || this.comparisonShareBusy()) return;
    this.comparisonShareBusy.set(true);
    this.api.revokeComparisonShare(id).pipe(finalize(() => this.comparisonShareBusy.set(false))).subscribe({
      next: () => {
        this.comparisonShareLinks.update((links) => links.filter((link) => link.id !== id));
        if (this.comparisonShareId() === id) { this.comparisonShareId.set(null); this.comparisonShareUrl.set(''); }
      },
      error: () => this.comparisonError.set('NOVA could not revoke this comparison link.'),
    });
  }

  copyComparisonShare(): void {
    const link = this.comparisonShareUrl();
    if (link && navigator.clipboard) navigator.clipboard.writeText(link).catch(() => undefined);
  }

  loadComparisonShares(): void {
    if (!this.api.session()) { this.comparisonShareLinks.set([]); return; }
    this.api.comparisonShares().subscribe({
      next: (links) => this.comparisonShareLinks.set(links),
      error: () => this.comparisonError.set('NOVA could not load your active comparison links.'),
    });
  }

  comparisonProductName(productId: number | null): string {
    return productId === null ? '' : this.products().find((product) => product.id === productId)?.name ?? 'Selected catalogue item';
  }

  openProduct(product: Product): void {
    this.selectedProduct.set(product);
    if (product.id > 0) {
      try {
        const key = 'nova.storefront.view-session.v1';
        let session = sessionStorage.getItem(key);
        if (!session) { session = crypto.randomUUID(); sessionStorage.setItem(key, session); }
        this.storefrontApi.view(product.id, session).subscribe({ error: () => {} });
      } catch { /* View analytics are optional when browser storage is unavailable. */ }
    }
    const accountId = this.api.session()?.user.id;
    if (accountId && product.id > 0) {
      try {
        const key = `nova.account.recently-viewed.v1.${accountId}`;
        const current = JSON.parse(localStorage.getItem(key) ?? '[]') as Product[];
        localStorage.setItem(key, JSON.stringify([product, ...current.filter((item) => item.id !== product.id)].slice(0, 12)));
      } catch { /* browsing history is optional device storage */ }
    }
    this.productShareMessage.set('');
    this.productReviews.set([]);
    this.reviewsLoading.set(true);
    this.reviewError.set('');
    this.reviewEligible.set(false);
    this.reviewSubmitted.set(false);
    this.reportOpenReviewId.set(null);
    this.reportedReviewIds.set([]);
    this.reviewRating.set(5);
    this.reviewTitle.set('');
    this.reviewBody.set('');
    this.reviewInsights.set(null);
    this.reviewInsightsLoading.set(true);
    this.priceHistory.set([]);
    this.priceAlertMessage.set('');
    this.priceAlertTarget.set(null);
    if (product.demoRecord) {
      this.reviewsLoading.set(false);
      this.reviewInsightsLoading.set(false);
      this.reviewError.set('This is a reference preview. Live reviews, stock and price history are not available.');
      return;
    }
    this.api.reviewInsights(product.id).pipe(finalize(() => this.reviewInsightsLoading.set(false))).subscribe({
      next: (insights) => this.reviewInsights.set(insights),
      error: () => this.reviewError.set('Review insights are unavailable right now.'),
    });
    this.api.priceHistory(product.id).subscribe({
      next: (history) => this.priceHistory.set(history),
      error: () => this.priceAlertMessage.set('Price observations are currently unavailable.'),
    });
    if (this.api.session()) {
      this.api.priceAlerts().subscribe({
        next: (items) => this.priceAlerts.set(items),
        error: () => this.priceAlertMessage.set('Your price alerts could not be loaded.'),
      });
    }
    this.api.productReviews(product.id).pipe(finalize(() => this.reviewsLoading.set(false))).subscribe({
      next: (page) => this.productReviews.set(page.content),
      error: () => this.reviewError.set('Customer reviews are currently unavailable.'),
    });
    if (this.api.session()) {
      this.api.orders().subscribe({
        next: (items) => this.reviewEligible.set(items.some((order) => order.status !== 'CANCELLED'
          && order.items.some((line) => line.productId === product.id))),
        error: () => this.reviewError.set('NOVA could not check purchase eligibility for a review.'),
      });
    }
  }

  toggleReviewHelpful(review: ReviewResponse): void {
    const product = this.selectedProduct();
    if (!product || !this.api.session() || this.reviewHelpfulBusy()) return;
    this.reviewHelpfulBusy.set(review.id);
    const request = review.helpfulByCurrentUser
      ? this.api.removeReviewHelpful(product.id, review.id)
      : this.api.markReviewHelpful(product.id, review.id);
    request.pipe(finalize(() => this.reviewHelpfulBusy.set(null))).subscribe({
      next: (result) => this.productReviews.update((items) => items.map((item) => item.id === review.id
        ? { ...item, helpfulCount: result.helpfulCount, helpfulByCurrentUser: result.helpfulByCurrentUser } : item)),
      error: () => this.reviewError.set('NOVA could not update this helpful vote. Sign in and retry.'),
    });
  }

  openReviewReport(reviewId: number): void {
    if (!this.api.session() || this.reportedReviewIds().includes(reviewId)) return;
    this.reportOpenReviewId.set(this.reportOpenReviewId() === reviewId ? null : reviewId);
    this.reportReason.set('NOT_RELEVANT');
    this.reportDetails.set('');
  }

  submitReviewReport(review: ReviewResponse): void {
    const product = this.selectedProduct();
    if (!product || !this.api.session() || this.reportBusy()) return;
    this.reportBusy.set(true);
    this.api.reportReview(product.id, review.id, this.reportReason(), this.reportDetails().trim())
      .pipe(finalize(() => this.reportBusy.set(false))).subscribe({
        next: () => {
          this.reportedReviewIds.update((items) => [...items, review.id]);
          this.reportOpenReviewId.set(null);
        },
        error: () => this.reviewError.set('NOVA could not submit this report. It may already be under review.'),
      });
  }

  closeProduct(): void {
    this.selectedProduct.set(null);
    if (typeof window !== 'undefined') {
      const next = new URL(window.location.href);
      if (next.searchParams.has('product')) {
        next.searchParams.delete('product');
        window.history.replaceState({}, '', next.toString());
      }
    }
  }

  async shareProductLink(product: Product): Promise<void> {
    if (typeof window === 'undefined') return;
    const url = `${window.location.origin}/?product=${encodeURIComponent(product.slug)}`;
    if (navigator.share) {
      try {
        await navigator.share({ title: product.name, text: `View ${product.name} on NOVA`, url });
        this.productShareMessage.set('Share sheet opened.');
        return;
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') return;
      }
    }
    try {
      await navigator.clipboard.writeText(url);
      this.productShareMessage.set('Product link copied.');
    } catch {
      this.productShareMessage.set(`Copy this product link: ${url}`);
    }
  }

  priceChartPoints(): string {
    const values = [...this.priceHistory()].reverse();
    if (values.length < 2) return '';
    const prices = values.map((item) => item.price);
    const min = Math.min(...prices);
    const max = Math.max(...prices);
    const spread = max - min || 1;
    return values.map((item, index) => {
      const x = 6 + (index * 228) / (values.length - 1);
      const y = 52 - ((item.price - min) / spread) * 44;
      return `${x},${y}`;
    }).join(' ');
  }

  createPriceAlert(): void {
    const product = this.selectedProduct();
    const target = this.priceAlertTarget();
    if (!product || !target || target <= 0 || this.priceAlertBusy()) return;
    this.priceAlertBusy.set(true);
    this.priceAlertMessage.set('');
    this.api.createPriceAlert(product.id, target, product.currency)
      .pipe(finalize(() => this.priceAlertBusy.set(false))).subscribe({
        next: (alert) => {
          this.priceAlerts.update((items) => [alert, ...items]);
          this.priceAlertMessage.set('Alert saved. NOVA will notify you after a new sourced price observation reaches your target.');
          this.priceAlertTarget.set(null);
        },
        error: (error: HttpErrorResponse) => this.priceAlertMessage.set(error.error?.detail ?? 'NOVA could not save this price alert.'),
      });
  }

  loadActivity(): void {
    if (!this.api.session()) return;
    this.activityLoading.set(true);
    this.activityError.set('');
    let pending = 2;
    const done = () => { pending -= 1; if (pending === 0) this.activityLoading.set(false); };
    this.api.notifications().pipe(finalize(done)).subscribe({
      next: (items) => this.notifications.set(items),
      error: () => this.activityError.set('NOVA could not load your notifications.'),
    });
    this.api.priceAlerts().pipe(finalize(done)).subscribe({
      next: (items) => this.priceAlerts.set(items),
      error: () => this.activityError.set('NOVA could not load your price alerts.'),
    });
  }

  loadSocialGroups(): void {
    if (!this.api.session()) return;
    this.socialLoading.set(true);
    this.socialError.set('');
    this.api.socialGroups().pipe(finalize(() => this.socialLoading.set(false))).subscribe({
      next: (groups) => {
        this.socialGroups.set(groups);
        if (this.socialGroup() && !groups.some((group) => group.id === this.socialGroup()?.group.id)) this.socialGroup.set(null);
      },
      error: () => this.socialError.set('NOVA could not load your private shopping groups.'),
    });
  }

  openSocialGroup(group: SocialGroup): void {
    this.socialLoading.set(true);
    this.socialError.set('');
    this.api.socialGroup(group.id).pipe(finalize(() => this.socialLoading.set(false))).subscribe({
      next: (detail) => this.socialGroup.set(detail),
      error: () => this.socialError.set('This private group could not be opened. Check membership and retry.'),
    });
  }

  reportSocialMessage(groupId: number, messageId: number): void {
    if (this.reportedSocialMessages().includes(messageId)) return;
    this.socialModerationBusy.set(true);
    this.socialError.set('');
    this.api.reportSocialMessage(groupId, messageId, 'ABUSE_OR_SPAM')
      .pipe(finalize(() => this.socialModerationBusy.set(false))).subscribe({
        next: (report) => {
          this.reportedSocialMessages.update((items) => [...items, messageId]);
          this.socialNotice.set(`Message report sent for moderator review (${report.status.toLowerCase()}).`);
        },
        error: (error: HttpErrorResponse) => this.socialError.set(error.error?.detail ?? 'NOVA could not submit that message report.'),
      });
  }

  toggleSocialBlock(userId: number): void {
    const detail = this.socialGroup();
    if (!detail || userId === this.api.session()?.user.id || this.socialModerationBusy()) return;
    this.socialModerationBusy.set(true);
    const request = detail.currentUserBlockedUserIds.includes(userId)
      ? this.api.unblockSocialUser(userId)
      : this.api.blockSocialUser(userId);
    request.pipe(finalize(() => this.socialModerationBusy.set(false))).subscribe({
      next: () => this.openSocialGroup(detail.group),
      error: () => this.socialError.set('NOVA could not update the blocked-member list.'),
    });
  }

  createSocialGroup(): void {
    const name = this.socialGroupName().trim();
    if (!name || this.socialBusy()) return;
    this.socialBusy.set(true);
    this.socialError.set('');
    this.api.createSocialGroup(name).pipe(finalize(() => this.socialBusy.set(false))).subscribe({
      next: (group) => {
        this.socialGroupName.set('');
        this.loadSocialGroups();
        this.openSocialGroup(group);
      },
      error: () => this.socialError.set('NOVA could not create that group. Use a name under 100 characters.'),
    });
  }

  createSocialInvite(): void {
    const group = this.socialGroup()?.group;
    if (!group?.currentUserOwner || this.socialBusy()) return;
    this.socialBusy.set(true);
    this.socialError.set('');
    this.api.createSocialInvite(group.id, this.socialInviteDays()).pipe(finalize(() => this.socialBusy.set(false))).subscribe({
      next: (invite) => {
        this.socialInviteUrl.set(`${window.location.origin}/?invite=${encodeURIComponent(invite.token)}`);
        this.socialInviteId.set(invite.id);
      },
      error: () => this.socialError.set('NOVA could not create an invite. Confirm you own this group and try again.'),
    });
  }

  copySocialInvite(): void {
    if (!this.socialInviteUrl()) return;
    if (!navigator.clipboard) {
      this.socialNotice.set('Select and copy the invite link manually. It can be used once before it expires.');
      return;
    }
    navigator.clipboard.writeText(this.socialInviteUrl()).then(() => this.socialNotice.set('Invite link copied. It can be used once before it expires.'))
      .catch(() => this.socialError.set('Copy failed. Select and copy the invite link manually.'));
  }

  revokeSocialInvite(): void {
    const group = this.socialGroup()?.group;
    const inviteId = this.socialInviteId();
    if (!group?.currentUserOwner || !inviteId || this.socialBusy()) return;
    this.socialBusy.set(true);
    this.api.revokeSocialInvite(group.id, inviteId).pipe(finalize(() => this.socialBusy.set(false))).subscribe({
      next: () => {
        this.socialInviteId.set(null);
        this.socialInviteUrl.set('');
        this.socialJoinToken.set('');
        this.socialNotice.set('Invite revoked.');
      },
      error: () => this.socialError.set('NOVA could not revoke this invite.'),
    });
  }

  acceptSocialInvite(): void {
    const token = this.socialJoinToken().trim();
    if (!token || !this.api.session() || this.socialBusy()) return;
    this.socialBusy.set(true);
    this.socialError.set('');
    this.api.acceptSocialInvite(token).pipe(finalize(() => this.socialBusy.set(false))).subscribe({
      next: (group) => {
        this.socialJoinToken.set('');
        this.socialInviteUrl.set('');
        this.socialInviteId.set(null);
        if (typeof window !== 'undefined') window.history.replaceState(null, '', window.location.pathname);
        this.loadSocialGroups();
        this.openSocialGroup(group);
      },
      error: () => this.socialError.set('That invite is invalid, expired, already used, or the group is full.'),
    });
  }

  postSocialMessage(): void {
    const group = this.socialGroup()?.group;
    const message = this.socialMessage().trim();
    if (!group || !message || this.socialBusy()) return;
    this.socialBusy.set(true);
    this.socialError.set('');
    this.api.sendSocialMessage(group.id, message, this.socialMessageProductId()).pipe(finalize(() => this.socialBusy.set(false))).subscribe({
      next: () => {
        this.socialMessage.set('');
        this.socialMessageProductId.set(null);
        this.openSocialGroup(group);
      },
      error: () => this.socialError.set('NOVA could not post that message. Keep it under 2,000 characters.'),
    });
  }

  shareSocialProduct(): void {
    const group = this.socialGroup()?.group;
    const productId = this.socialShareProductId();
    if (!group || !productId || this.socialBusy()) return;
    this.socialBusy.set(true);
    this.socialError.set('');
    this.api.shareSocialProduct(group.id, productId, this.socialShareNote()).pipe(finalize(() => this.socialBusy.set(false))).subscribe({
      next: () => {
        this.socialShareProductId.set(null);
        this.socialShareNote.set('');
        this.openSocialGroup(group);
      },
      error: () => this.socialError.set('NOVA could not add that item. It may already be on this group list.'),
    });
  }

  removeSocialProduct(productId: number): void {
    const group = this.socialGroup()?.group;
    if (!group || this.socialBusy()) return;
    this.socialBusy.set(true);
    this.api.removeSocialProduct(group.id, productId).pipe(finalize(() => this.socialBusy.set(false))).subscribe({
      next: () => this.openSocialGroup(group),
      error: () => this.socialError.set('NOVA could not remove that item from the group shortlist.'),
    });
  }

  leaveSocialGroup(): void {
    const group = this.socialGroup()?.group;
    if (!group || group.currentUserOwner || this.socialBusy()) return;
    this.socialBusy.set(true);
    this.api.leaveSocialGroup(group.id).pipe(finalize(() => this.socialBusy.set(false))).subscribe({
      next: () => { this.socialGroup.set(null); this.loadSocialGroups(); },
      error: () => this.socialError.set('NOVA could not remove you from this group.'),
    });
  }

  removeSocialMember(userId: number): void {
    const group = this.socialGroup()?.group;
    if (!group?.currentUserOwner || !group || userId === group.ownerUserId || this.socialBusy()) return;
    this.socialBusy.set(true);
    this.api.removeSocialMember(group.id, userId).pipe(finalize(() => this.socialBusy.set(false))).subscribe({
      next: () => this.openSocialGroup(group),
      error: () => this.socialError.set('NOVA could not remove this member.'),
    });
  }

  deleteSocialGroup(): void {
    const group = this.socialGroup()?.group;
    if (!group?.currentUserOwner || !group || this.socialBusy() || !window.confirm(`Delete “${group.name}” and its private messages?`)) return;
    this.socialBusy.set(true);
    this.api.deleteSocialGroup(group.id).pipe(finalize(() => this.socialBusy.set(false))).subscribe({
      next: () => { this.socialGroup.set(null); this.loadSocialGroups(); },
      error: () => this.socialError.set('NOVA could not delete this group.'),
    });
  }

  markNotificationRead(item: NotificationResponse): void {
    if (item.readAt) return;
    this.api.readNotification(item.id).subscribe({
      next: (updated) => this.notifications.update((items) => items.map((value) => value.id === updated.id ? updated : value)),
      error: () => this.activityError.set('NOVA could not mark this notification as read.'),
    });
  }

  markAllNotificationsRead(): void {
    this.api.readAllNotifications().subscribe({
      next: () => {
        const now = new Date().toISOString();
        this.notifications.update((items) => items.map((item) => item.readAt ? item : { ...item, readAt: now }));
      },
      error: () => this.activityError.set('NOVA could not mark notifications as read.'),
    });
  }

  togglePriceAlert(alert: PriceAlertResponse): void {
    this.api.updatePriceAlert(alert.id, !alert.active).subscribe({
      next: (updated) => this.priceAlerts.update((items) => items.map((item) => item.id === updated.id ? updated : item)),
      error: () => this.activityError.set('NOVA could not update this price alert.'),
    });
  }

  deletePriceAlert(alertId: number): void {
    this.api.deletePriceAlert(alertId).subscribe({
      next: () => this.priceAlerts.update((items) => items.filter((item) => item.id !== alertId)),
      error: () => this.activityError.set('NOVA could not delete this price alert.'),
    });
  }

  loadAccountData(): void {
    if (!this.api.session()) return;
    this.loadRewards();
    this.loadReferralSummary();
    this.api.profile().subscribe({
      next: (profile) => {
        this.accountProfile.set(profile);
        this.profileName.set(profile.displayName);
        this.profilePhone.set(profile.phone ?? '');
        this.profileLocale.set(profile.locale);
        this.profileInterests.set(profile.shoppingInterests ?? []);
      },
      error: () => this.profileMessage.set('NOVA could not load your profile settings.'),
    });
    this.api.addresses().subscribe({
      next: (items) => {
        this.addresses.set(items);
        const defaultAddress = items.find((address) => address.isDefault);
        if (defaultAddress && this.selectedAddressId() === null) this.useAddress(defaultAddress.id);
      },
      error: () => this.addressMessage.set('NOVA could not load your saved addresses.'),
    });
  }

  loadRewards(): void {
    if (!this.api.session()) { this.rewardSummary.set(null); return; }
    this.rewardsLoading.set(true);
    this.api.rewards().pipe(finalize(() => this.rewardsLoading.set(false))).subscribe({
      next: (result) => this.rewardSummary.set(result),
      error: () => this.rewardSummary.set(null),
    });
  }

  loadReferralSummary(): void {
    if (!this.api.session()) { this.referralSummary.set(null); return; }
    this.api.referralSummary().subscribe({
      next: (summary) => this.referralSummary.set(summary),
      error: () => this.referralSummary.set(null),
    });
  }

  saveProfile(): void {
    this.profileBusy.set(true);
    this.profileMessage.set('');
    this.api.updateProfile(this.profileName().trim(), this.profilePhone().trim(), this.profileLocale().trim(), this.profileInterests())
      .pipe(finalize(() => this.profileBusy.set(false))).subscribe({
        next: (profile) => {
          this.accountProfile.set(profile);
          this.api.updateSessionDisplayName(profile.displayName);
          this.profileInterests.set(profile.shoppingInterests);
          this.loadRecommendations();
          this.profileMessage.set('Profile saved.');
        },
        error: (error: HttpErrorResponse) => this.profileMessage.set(error.error?.detail ?? 'NOVA could not save your profile.'),
      });
  }

  toggleProfileInterest(slug: string): void {
    this.profileInterests.update((items) => items.includes(slug) ? items.filter((item) => item !== slug) : [...items, slug].slice(0, 6));
  }

  loadRecommendations(): void {
    if (!this.api.session()) { this.recommendations.set(null); return; }
    this.recommendationsLoading.set(true);
    this.api.recommendations().pipe(finalize(() => this.recommendationsLoading.set(false))).subscribe({
      next: (result) => this.recommendations.set(result),
      error: () => this.recommendations.set(null),
    });
  }

  saveAddress(): void {
    const address = {
      recipientName: this.addressName().trim(), line1: this.addressLine1().trim(), line2: this.addressLine2().trim(),
      city: this.addressCity().trim(), region: this.addressRegion().trim(), postalCode: this.addressPostalCode().trim(),
      country: this.addressCountry().trim().toUpperCase(), isDefault: this.addressDefault(),
    };
    this.addressBusy.set(true);
    this.addressMessage.set('');
    const editingId = this.editingAddressId();
    const request = editingId === null ? this.api.saveAddress(address) : this.api.updateAddress(editingId, address);
    request.pipe(finalize(() => this.addressBusy.set(false))).subscribe({
      next: (saved) => {
        this.addresses.update((items) => {
          const cleaned = items.map((item) => saved.isDefault ? { ...item, isDefault: false } : item);
          return editingId === null ? [saved, ...cleaned] : cleaned.map((item) => item.id === saved.id ? saved : item);
        });
        if (saved.isDefault) this.useAddress(saved.id);
        this.addressName.set(''); this.addressLine1.set(''); this.addressLine2.set('');
        this.addressCity.set(''); this.addressRegion.set(''); this.addressPostalCode.set('');
        this.addressDefault.set(false);
        this.editingAddressId.set(null);
        this.addressMessage.set(editingId === null ? 'Address saved.' : 'Address updated.');
      },
      error: (error: HttpErrorResponse) => this.addressMessage.set(error.error?.detail ?? 'NOVA could not save this address.'),
    });
  }

  deleteAddress(addressId: number): void {
    this.api.deleteAddress(addressId).subscribe({
      next: () => {
        if (this.selectedAddressId() === addressId) this.selectedAddressId.set(null);
        this.api.addresses().subscribe({ next: (items) => this.addresses.set(items) });
      },
      error: () => this.addressMessage.set('NOVA could not delete this address.'),
    });
  }

  editAddress(address: AddressResponse): void {
    this.editingAddressId.set(address.id);
    this.addressName.set(address.recipientName);
    this.addressLine1.set(address.line1);
    this.addressLine2.set(address.line2 ?? '');
    this.addressCity.set(address.city);
    this.addressRegion.set(address.region);
    this.addressPostalCode.set(address.postalCode);
    this.addressCountry.set(address.country);
    this.addressDefault.set(address.isDefault);
    this.addressMessage.set('Edit the details below, then save.');
  }

  cancelAddressEdit(): void {
    this.editingAddressId.set(null);
    this.addressName.set(''); this.addressLine1.set(''); this.addressLine2.set('');
    this.addressCity.set(''); this.addressRegion.set(''); this.addressPostalCode.set('');
    this.addressCountry.set('IN'); this.addressDefault.set(false);
    this.addressMessage.set('Address edit cancelled.');
  }

  useAddress(addressId: number | null): void {
    this.selectedAddressId.set(addressId);
    const address = this.addresses().find((item) => item.id === addressId);
    if (!address) return;
    this.recipientName.set(address.recipientName);
    this.shippingLine1.set(address.line1);
    this.shippingLine2.set(address.line2 ?? '');
    this.shippingCity.set(address.city);
    this.shippingRegion.set(address.region);
    this.shippingPostalCode.set(address.postalCode);
    this.shippingCountry.set(address.country);
  }

  isAdmin(): boolean {
    return this.api.session()?.user.roles.includes('ADMIN') ?? false;
  }

  loadAdmin(): void {
    if (!this.isAdmin()) return;
    this.adminLoading.set(true);
    this.adminError.set('');
    const failed: string[] = [];
    forkJoin({
      products: this.api.adminProducts().pipe(catchError(() => { failed.push('products'); return of(null); })),
      categories: this.api.adminCategories().pipe(catchError(() => { failed.push('categories'); return of(null); })),
      brands: this.api.adminBrands().pipe(catchError(() => { failed.push('brands'); return of(null); })),
      orders: this.api.adminOrders().pipe(catchError(() => { failed.push('orders'); return of(null); })),
      users: this.api.adminUsers().pipe(catchError(() => { failed.push('accounts'); return of(null); })),
      reviews: this.api.adminPendingReviews().pipe(catchError(() => { failed.push('reviews'); return of(null); })),
      reviewReports: this.api.adminPendingReviewReports().pipe(catchError(() => { failed.push('review reports'); return of(null); })),
      socialReports: this.api.adminPendingSocialReports().pipe(catchError(() => { failed.push('message reports'); return of(null); })),
    }).pipe(finalize(() => this.adminLoading.set(false))).subscribe({
      next: (data) => {
        if (data.products) this.adminProducts.set(data.products);
        if (data.categories) {
          this.adminCategories.set(data.categories);
          this.categories.set(data.categories.filter((item) => item.active));
        }
        if (data.brands) {
          this.adminBrands.set(data.brands);
          this.brands.set(data.brands.filter((brand) => brand.active));
        }
        if (data.orders) this.adminOrders.set(data.orders);
        if (data.users) this.adminUsers.set(data.users);
        if (data.reviews) this.pendingReviews.set(data.reviews.content);
        if (data.reviewReports) this.pendingReviewReports.set(data.reviewReports.content);
        if (data.socialReports) this.pendingSocialReports.set(data.socialReports);
        if (failed.length) this.adminError.set(`Some controls could not load: ${failed.join(', ')}. Use Refresh to try again.`);
      },
      error: () => this.adminError.set('NOVA could not load the control center. Check the API connection and refresh.'),
    });
  }

  refreshAdmin(): void {
    this.adminSuccess.set('');
    this.loadAdmin();
  }

  updateAdminProductForm(field: keyof AdminProductRequest, value: string | number): void {
    this.adminProductForm.update((form) => ({ ...form, [field]: value }));
  }

  updateAdminCategoryForm(field: keyof AdminCategoryRequest, value: string | number | null): void {
    this.adminCategoryForm.update((form) => ({ ...form, [field]: value }));
  }

  updateAdminBrandForm(field: keyof AdminBrandRequest, value: string): void {
    this.adminBrandForm.update((form) => {
      const slugify = (name: string) => name.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '')
        .replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '').slice(0, 120).replace(/-+$/g, '');
      const autoSlug = field === 'name' && this.editingAdminBrandId() === null
        && (!form.slug || form.slug === slugify(form.name));
      return { ...form, [field]: value, ...(autoSlug ? { slug: slugify(value) } : {}) };
    });
  }

  private adminRequestError(error: HttpErrorResponse, fallback: string): string {
    const detail = error.error?.detail ?? error.error?.message;
    return typeof detail === 'string' && detail.trim() && detail.length <= 240
      ? `${fallback} ${detail.trim()}`
      : fallback;
  }

  hasActiveAdminBrands(): boolean {
    return this.adminBrands().some((brand) => brand.active);
  }

  private publishCatalogueImage(type: 'CATEGORY_IMAGE' | 'BRAND_LOGO', id: number, draft: AdminProductImageDraft | null) {
    if (!draft) return of('');
    return this.api.uploadPublicMedia(type, String(id), draft.file, draft.altText,
      draft.sourceType, draft.sourceReference, draft.rightsConfirmed).pipe(
      switchMap(asset => this.api.moderateMediaAsset(asset.id, 'APPROVED').pipe(
        map(() => ''),
        catchError(() => of(`The record was saved and the image was uploaded, but approval failed. Review media asset #${asset.id}.`)),
      )),
      catchError((error: HttpErrorResponse) => of(this.adminRequestError(error,
        'The record was saved, but the image upload failed. Edit the record to retry.'))),
    );
  }

  saveAdminCategory(imageDraft: AdminProductImageDraft | null = null, onSaved: () => void = () => {}): void {
    if (this.adminBusy()) return;
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    const id = this.editingAdminCategoryId();
    const request = id === null
      ? this.api.createAdminCategory(this.adminCategoryForm())
      : this.api.updateAdminCategory(id, this.adminCategoryForm());
    request.pipe(
      switchMap(category => this.publishCatalogueImage('CATEGORY_IMAGE', category.id, imageDraft).pipe(
        map(imageError => ({ category, imageError })),
      )),
      finalize(() => this.adminBusy.set(false)),
    ).subscribe({
      next: ({ category, imageError }) => {
        this.editingAdminCategoryId.set(null);
        this.adminCategoryForm.set({ slug: '', name: '', parentId: null });
        this.adminSuccess.set(`Category “${category.name}” ${id === null ? 'added' : 'updated'}.`);
        onSaved();
        this.loadAdmin();
        this.loadProducts();
        this.adminError.set(imageError);
      },
      error: (error: HttpErrorResponse) => this.adminError.set(this.adminRequestError(error, 'NOVA could not save this category. Check its unique slug, name, and parent.')),
    });
  }

  editAdminCategory(category: Category): void {
    this.editingAdminCategoryId.set(category.id);
    this.adminCategoryForm.set({ slug: category.slug, name: category.name, parentId: category.parentId });
    this.scrollToAdminSection('admin-catalog-structure');
  }

  resetAdminCategoryForm(): void {
    this.editingAdminCategoryId.set(null);
    this.adminCategoryForm.set({ slug: '', name: '', parentId: null });
  }

  toggleAdminCategory(category: Category): void {
    if (this.adminBusy()) return;
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.setAdminCategoryActive(category.id, !category.active).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: () => {
        this.adminSuccess.set(`Category “${category.name}” is now ${category.active ? 'hidden' : 'active'}.`);
        this.loadAdmin();
      },
      error: () => this.adminError.set('NOVA could not change this category. Hide its active products and child categories first.'),
    });
  }

  saveAdminBrand(imageDraft: AdminProductImageDraft | null = null, onSaved: () => void = () => {}): void {
    if (this.adminBusy()) return;
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    const id = this.editingAdminBrandId();
    const request = id === null
      ? this.api.createAdminBrand(this.adminBrandForm())
      : this.api.updateAdminBrand(id, this.adminBrandForm());
    request.pipe(
      switchMap(brand => this.publishCatalogueImage('BRAND_LOGO', brand.id, imageDraft).pipe(
        map(imageError => ({ brand, imageError })),
      )),
      finalize(() => this.adminBusy.set(false)),
    ).subscribe({
      next: ({ brand, imageError }) => {
        this.editingAdminBrandId.set(null);
        this.adminBrandForm.set({ slug: '', name: '', websiteUrl: '' });
        this.adminSuccess.set(`Brand “${brand.name}” ${id === null ? 'added' : 'updated'}.`);
        onSaved();
        this.loadAdmin();
        this.loadProducts();
        this.adminError.set(imageError);
      },
      error: (error: HttpErrorResponse) => this.adminError.set(this.adminRequestError(error, 'NOVA could not save this brand. Check its unique name, slug, and website URL.')),
    });
  }

  editAdminBrand(brand: Brand): void {
    this.editingAdminBrandId.set(brand.id);
    this.adminBrandForm.set({ slug: brand.slug, name: brand.name, websiteUrl: brand.websiteUrl ?? '' });
    this.scrollToAdminSection('admin-catalog-structure');
  }

  resetAdminBrandForm(): void {
    this.editingAdminBrandId.set(null);
    this.adminBrandForm.set({ slug: '', name: '', websiteUrl: '' });
  }

  toggleAdminBrand(brand: Brand): void {
    if (this.adminBusy()) return;
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.setAdminBrandActive(brand.id, !brand.active).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: () => {
        this.adminSuccess.set(`Brand “${brand.name}” is now ${brand.active ? 'hidden' : 'active'}.`);
        this.loadAdmin();
        this.loadProducts();
      },
      error: () => this.adminError.set('NOVA could not change this brand. Hide its active products first.'),
    });
  }

  requestBrandDelete(brand: Brand): void {
    this.brandDeleteCandidate.set(brand);
    this.adminError.set('');
    this.adminSuccess.set('');
  }

  confirmBrandDelete(): void {
    const brand = this.brandDeleteCandidate();
    if (!brand || this.adminBusy()) return;
    this.adminBusy.set(true);
    this.api.deleteAdminBrand(brand.id).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: () => {
        this.brandDeleteCandidate.set(null);
        if (this.editingAdminBrandId() === brand.id) this.resetAdminBrandForm();
        this.adminSuccess.set(`Brand “${brand.name}” deleted.`);
        this.loadAdmin();
        this.loadProducts();
      },
      error: (error: HttpErrorResponse) => {
        this.brandDeleteCandidate.set(null);
        this.adminError.set(this.adminRequestError(error, 'This brand could not be deleted. Brands with products or media must be retained.'));
      },
    });
  }

  editAdminProduct(product: AdminProduct): void {
    this.editingAdminProductId.set(product.id);
    this.adminProductForm.set({
      slug: product.slug, name: product.name, brand: product.brand, categorySlug: product.category,
      description: product.description, featureSummary: product.featureSummary ?? '', price: product.price,
      currency: product.currency, stockQuantity: product.stockQuantity,
      imageTone: product.imageTone, priceSource: '',
    });
  }

  resetAdminProductForm(): void {
    this.editingAdminProductId.set(null);
    this.adminProductForm.set({ slug: '', name: '', brand: '', categorySlug: 'grocery-kitchen', description: '', featureSummary: '', price: 0, currency: 'INR', stockQuantity: 0, imageTone: 'indigo', priceSource: '' });
  }

  saveAdminProduct(imageDraft: AdminProductImageDraft | null = null, onSuccess: () => void = () => {}, placement?: ProductPlacement): void {
    if (this.adminBusy()) return;
    if (imageDraft && (!imageDraft.altText || imageDraft.altText.length > 180 || !imageDraft.sourceType || !imageDraft.sourceReference || imageDraft.sourceReference.length > 500 || !imageDraft.rightsConfirmed)) {
      this.adminError.set('Before saving with an image, choose its source, add provenance details, and confirm NOVA may publish it.');
      return;
    }
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    const id = this.editingAdminProductId();
    const form = { ...this.adminProductForm(), placement };
    const request = id === null
      ? this.api.createAdminProduct(form)
      : this.api.updateAdminProduct(id, form);
    request.pipe(
      switchMap((product) => {
        if (id !== null || !imageDraft) return of({ product, imageError: '' });
        return this.api.uploadAdminProductImage(product.id, imageDraft.file, imageDraft.altText, imageDraft.sourceType as AdminProductImageSourceType, imageDraft.sourceReference, imageDraft.rightsConfirmed).pipe(
          map((updated) => ({ product: updated, imageError: '' })),
          catchError((error: HttpErrorResponse) => of({ product, imageError: this.adminRequestError(error, 'The listing was saved, but its image upload failed.') })),
        );
      }),
      finalize(() => this.adminBusy.set(false)),
    ).subscribe({
      next: ({ product, imageError }) => {
        this.adminSuccess.set(`“${product.name}” saved to the catalogue.${imageError ? ' You can retry the image in its Image & rights panel.' : ''}`);
        this.adminError.set(imageError);
        onSuccess();
        this.resetAdminProductForm();
        this.loadAdmin();
        this.loadProducts();
      },
      error: (error: HttpErrorResponse) => this.adminError.set(this.adminRequestError(error, 'NOVA could not save this listing. Check the slug, brand, category, price, currency, and required fields.')),
    });
  }

  toggleAdminProduct(product: AdminProduct): void {
    if (this.adminBusy()) return;
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.setAdminProductActive(product.id, !product.active).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: (updated) => {
        this.adminProducts.update((items) => items.map((item) => item.id === updated.id ? updated : item));
        this.adminSuccess.set(`“${updated.name}” is now ${updated.active ? 'active' : 'hidden'} in the public catalogue.`);
        this.loadAdmin();
        this.loadProducts();
      },
      error: () => this.adminError.set('NOVA could not update this listing status.'),
    });
  }

  adminImageAltText(product: AdminProduct): string {
    return this.adminImageAltTexts()[product.id] ?? product.imageAltText ?? product.name;
  }

  setAdminImageAltText(productId: number, value: string): void {
    this.adminImageAltTexts.update((items) => ({ ...items, [productId]: value }));
  }

  adminImageSourceType(product: AdminProduct): UploadedImageSourceType | '' {
    return this.adminImageSourceTypes()[product.id] ?? '';
  }

  setAdminImageSourceType(productId: number, value: UploadedImageSourceType | ''): void {
    this.adminImageSourceTypes.update((items) => {
      const next = { ...items };
      if (value) next[productId] = value;
      else delete next[productId];
      return next;
    });
  }

  adminImageSourceReference(product: AdminProduct): string {
    return this.adminImageSourceReferences()[product.id] ?? product.imageSourceReference ?? '';
  }

  setAdminImageSourceReference(productId: number, value: string): void {
    this.adminImageSourceReferences.update((items) => ({ ...items, [productId]: value }));
  }

  adminImageRightsConfirmed(productId: number): boolean {
    return this.adminImageRightsAttestations()[productId] ?? false;
  }

  setAdminImageRightsConfirmed(productId: number, value: boolean): void {
    this.adminImageRightsAttestations.update((items) => ({ ...items, [productId]: value }));
  }

  uploadAdminProductImage(product: AdminProduct, event: Event): void {
    const input = event.target as HTMLInputElement;
    this.uploadAdminProductImageFile(product, input.files?.[0] ?? null, () => { input.value = ''; });
  }

  uploadAdminProductImageFile(product: AdminProduct, file: File | null, resetInput: () => void = () => {}): void {
    if (!file) return;
    if (this.imageUploadBusyId() === product.id) return;
    if (file.size > 5 * 1024 * 1024 || !['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      this.adminError.set('Choose a JPEG, PNG, or WebP image up to 5 MB.');
      resetInput();
      return;
    }
    const altText = this.adminImageAltText(product).trim();
    if (!altText || altText.length > 180) {
      this.adminError.set('Add image alt text between 1 and 180 characters.');
      resetInput();
      return;
    }
    const sourceType = this.adminImageSourceType(product);
    const sourceReference = this.adminImageSourceReference(product).trim();
    const rightsConfirmed = this.adminImageRightsConfirmed(product.id);
    if (!sourceType || !sourceReference || sourceReference.length > 500 || !rightsConfirmed) {
      this.adminError.set('Choose an image source type, add provenance details, and confirm publishing rights before upload.');
      resetInput();
      return;
    }
    this.imageUploadBusyId.set(product.id);
    this.adminError.set('');
    this.api.uploadAdminProductImage(product.id, file, altText, sourceType, sourceReference, rightsConfirmed)
      .pipe(finalize(() => { this.imageUploadBusyId.set(null); resetInput(); }))
      .subscribe({
        next: (updated) => {
          this.adminProducts.update((items) => items.map((item) => item.id === updated.id ? updated : item));
          this.products.update((items) => items.map((item) => item.id === updated.id ? {
            ...item,
            imageUrl: null,
            imageAltText: null,
            imageSourceType: 'PLACEHOLDER',
            imageSourceReference: null,
            imageVerified: false,
            imageIllustrative: false,
            imageUsageRightsConfirmed: false,
            imageUploadedAt: null,
            imageStatus: updated.imageStatus,
            imageModerationStatus: updated.imageModerationStatus,
          } : item));
          this.setAdminImageRightsConfirmed(product.id, false);
          this.adminSuccess.set(`Image uploaded for “${updated.name}” and held from public display until an administrator reviews its source and rights record.`);
        },
        error: (error: HttpErrorResponse) => {
          const detail = error.error?.detail ?? error.error?.message;
          this.adminError.set(typeof detail === 'string' ? detail : 'NOVA could not upload this image. Check image storage configuration and try again.');
        },
      });
  }

  private syncPublicProductImage(updated: AdminProduct): void {
    const visible = updated.imageStatus === 'ACTIVE' && updated.imageModerationStatus === 'APPROVED';
    this.products.update((items) => items.map((item) => item.id === updated.id ? {
      ...item,
      imageUrl: visible ? updated.imageUrl : null,
      imageAltText: visible ? updated.imageAltText : null,
      imageSourceType: visible ? updated.imageSourceType : 'PLACEHOLDER',
      imageSourceReference: visible ? updated.imageSourceReference : null,
      imageVerified: visible && updated.imageVerified,
      imageIllustrative: visible && updated.imageIllustrative,
      imageUsageRightsConfirmed: visible && updated.imageUsageRightsConfirmed,
      imageUploadedAt: visible ? updated.imageUploadedAt : null,
      imageStatus: updated.imageStatus,
    } : item));
  }

  toggleAdminProductImageVisibility(product: AdminProduct): void {
    const visible = product.imageStatus !== 'ACTIVE';
    this.adminBusy.set(true);
    this.api.setAdminProductImageVisible(product.id, visible).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: (updated) => {
        this.adminProducts.update((items) => items.map((item) => item.id === updated.id ? updated : item));
        this.syncPublicProductImage(updated);
        this.adminSuccess.set(`Image for “${updated.name}” is now ${visible ? 'visible' : 'hidden'} in the public catalogue.`);
      },
      error: (error: HttpErrorResponse) => this.adminError.set(error.error?.detail ?? 'NOVA could not update this image status.'),
    });
  }

  moderateAdminProductImage(product: AdminProduct, moderationStatus: 'APPROVED' | 'REJECTED'): void {
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.moderateAdminProductImage(product.id, moderationStatus).pipe(
      switchMap((reviewed) => moderationStatus === 'APPROVED'
        ? this.api.setAdminProductImageVisible(reviewed.id, true).pipe(
            map((updated) => ({ product: updated, published: true })),
            catchError(() => of({ product: reviewed, published: false })),
          )
        : of({ product: reviewed, published: false })),
      finalize(() => this.adminBusy.set(false)),
    ).subscribe({
      next: ({ product: updated, published }) => {
        this.adminProducts.update((items) => items.map((item) => item.id === updated.id ? updated : item));
        this.syncPublicProductImage(updated);
        if (moderationStatus === 'APPROVED' && !published) {
          this.adminError.set('Image approved, but publishing failed. Use Show image to retry.');
        } else {
          this.adminSuccess.set(`Image for “${updated.name}” was ${published ? 'approved and is visible in the catalogue' : 'rejected and remains hidden'}.`);
        }
      },
      error: (error: HttpErrorResponse) => this.adminError.set(error.error?.detail ?? 'NOVA could not review this image.'),
    });
  }

  updateAdminOrderStatus(order: AdminOrderResponse, status: 'CONFIRMED' | 'FULFILLED' | 'CANCELLED'): void {
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.updateAdminOrderStatus(order.id, status).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: (updated) => {
        this.adminOrders.update((items) => items.map((item) => item.id === updated.id ? updated : item));
        this.adminSuccess.set(`${updated.orderNumber} is now ${updated.status.toLowerCase()}. The customer inbox was updated.`);
        if (status === 'CANCELLED') this.loadProducts();
      },
      error: () => this.adminError.set('NOVA could not update this order. The requested status transition may not be allowed.'),
    });
  }

  deleteAdminProductImage(product: AdminProduct): void {
    if (!product.imageUrl || product.imageStatus !== 'HIDDEN') {
      this.adminError.set('Hide the product image before deleting it.');
      return;
    }
    this.adminBusy.set(true);
    this.adminError.set('');
    this.api.deleteAdminProductImage(product.id)
      .pipe(finalize(() => this.adminBusy.set(false))).subscribe({
        next: (updated) => {
          this.adminProducts.update((items) => items.map((item) => item.id === updated.id ? updated : item));
          this.products.update((items) => items.map((item) => item.id === updated.id ? {
            ...item,
            imageUrl: null,
            imageAltText: null,
            imageSourceType: 'PLACEHOLDER',
            imageSourceReference: null,
            imageVerified: false,
            imageIllustrative: false,
            imageUsageRightsConfirmed: false,
            imageUploadedAt: null,
            imageStatus: 'NO_IMAGE',
            imageModerationStatus: 'NOT_REVIEWED',
          } : item));
          this.setAdminImageRightsConfirmed(product.id, false);
          this.adminSuccess.set(`The hidden image for “${updated.name}” was removed. Any shared R2 object remains until no product references it.`);
        },
        error: (error: HttpErrorResponse) => this.adminError.set(error.error?.detail ?? 'NOVA could not delete this hidden image.'),
      });
  }

  adminOrderItems(order: AdminOrderResponse): string {
    return order.items.map((item) => `${item.quantity} × ${item.name}`).join(', ');
  }

  updateAdminUserStatus(user: AdminUserResponse, status: 'ACTIVE' | 'SUSPENDED'): void {
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.updateAdminUserStatus(user.id, status).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: (updated) => {
        this.adminUsers.update((items) => items.map((item) => item.id === updated.id ? updated : item));
        this.adminSuccess.set(`${updated.email} is now ${updated.status.toLowerCase()}; their current sessions were revoked.`);
      },
      error: () => this.adminError.set('NOVA could not change this account status. Check administrator safeguards and retry.'),
    });
  }

  updateAdminUserRole(user: AdminUserResponse, admin: boolean): void {
    if (this.adminBusy() || this.isCurrentUser(user)) return;
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.updateAdminUserRole(user.id, admin).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: (updated) => {
        this.adminUsers.update((items) => items.map((item) => item.id === updated.id ? updated : item));
        this.adminSuccess.set(`${updated.displayName}'s administrator role was ${admin ? 'granted' : 'removed'}; they must sign in again.`);
      },
      error: (error: HttpErrorResponse) => this.adminError.set(error.error?.detail ?? 'NOVA could not update this account role.'),
    });
  }

  isLastActiveAdmin(user: AdminUserResponse): boolean {
    return user.status === 'ACTIVE' && user.roles.includes('ADMIN')
      && this.adminUsers().filter((entry) => entry.status === 'ACTIVE' && entry.roles.includes('ADMIN')).length <= 1;
  }

  isCurrentUser(user: AdminUserResponse): boolean {
    return this.api.session()?.user.id === user.id;
  }

  moderateReviewReport(report: ReviewReportResponse, decision: 'DISMISS' | 'REMOVE_REVIEW'): void {
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.moderateReviewReport(report.id, decision).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: () => {
        this.pendingReviewReports.update((items) => items.filter((item) => item.id !== report.id));
        this.adminSuccess.set(decision === 'DISMISS' ? 'Report dismissed.' : `Review for ${report.productName} removed.`);
        if (decision === 'REMOVE_REVIEW') this.loadProducts();
      },
      error: () => this.adminError.set('NOVA could not resolve this report. Confirm your admin role and retry.'),
    });
  }

  moderateSocialReport(report: SocialMessageReportAdmin, decision: 'DISMISS' | 'REMOVE_MESSAGE'): void {
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.moderateSocialReport(report.id, decision).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: () => {
        this.pendingSocialReports.update((items) => items.filter((item) => item.id !== report.id));
        this.adminSuccess.set(decision === 'DISMISS' ? 'Group-message report dismissed.' : 'Reported group message removed.');
      },
      error: () => this.adminError.set('NOVA could not resolve this group-message report.'),
    });
  }

  moderateReview(review: ReviewResponse, decision: 'APPROVED' | 'REJECTED'): void {
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.moderateReview(review.id, decision).pipe(finalize(() => this.adminBusy.set(false))).subscribe({
      next: () => {
        this.pendingReviews.update((items) => items.filter((item) => item.id !== review.id));
        this.adminSuccess.set(`Review for ${review.productName} was ${decision.toLowerCase()}.`);
        this.loadProducts();
      },
      error: () => this.adminError.set('NOVA could not moderate this review. Confirm your admin role and retry.'),
    });
  }

  submitPriceObservation(): void {
    const product = this.products().find((item) => item.id === this.adminProductId());
    const price = this.adminPrice();
    if (!product || price === null || price < 0 || !this.adminPriceSource().trim() || this.adminBusy()) return;
    this.adminBusy.set(true);
    this.adminError.set('');
    this.adminSuccess.set('');
    this.api.recordPriceObservation(product.id, price, product.currency, this.adminPriceSource().trim())
      .pipe(finalize(() => this.adminBusy.set(false))).subscribe({
        next: (point) => {
          this.adminPrice.set(null);
          this.adminSuccess.set(`Price ${this.formatPrice(point.price, point.currency)} recorded from “${point.source}”. Matching alerts were checked.`);
          this.loadProducts();
        },
        error: () => this.adminError.set('NOVA could not record that observation. Check the product, currency, and source.'),
      });
  }

  submitReview(): void {
    const product = this.selectedProduct();
    if (!product || !this.reviewEligible() || this.reviewBusy()) return;
    this.reviewBusy.set(true);
    this.reviewError.set('');
    this.api.submitReview(product.id, this.reviewRating(), this.reviewTitle().trim(), this.reviewBody().trim())
      .pipe(finalize(() => this.reviewBusy.set(false))).subscribe({
        next: () => this.reviewSubmitted.set(true),
        error: (error: HttpErrorResponse) => {
          const detail = error.error?.detail ?? error.error?.message;
          this.reviewError.set(typeof detail === 'string' ? detail : 'NOVA could not submit the review. Check your purchase and try again.');
        },
      });
  }

  openLogin(): void {
    this.setAuthMode('login');
    this.setView('account');
  }

  shoppingAreaLabel(): string {
    if (this.shoppingArea()) return this.shoppingArea();
    const address = this.addresses().find((item) => item.isDefault) ?? this.addresses()[0];
    return address?.city || 'Choose area';
  }

  setAuthMode(mode: 'login' | 'register'): void {
    this.authMode.set(mode);
    this.authError.set('');
    this.authNotice.set('');
    this.forgotPasswordMode.set(false);
  }

  submitAuth(): void {
    this.authError.set('');
    if (this.authMode() === 'register') {
      const displayName = this.authName().trim();
      if (displayName.length < 2 || displayName.length > 120) {
        this.authError.set('Enter a name between 2 and 120 characters.');
        return;
      }
      const passwordLength = this.authPassword().length;
      if (passwordLength < 12 || passwordLength > 72) {
        this.authError.set('Password must be 12 to 72 characters.');
        return;
      }
    }
    this.authBusy.set(true);
    if (this.authMode() === 'login') {
      this.api.login(this.authEmail(), this.authPassword()).pipe(finalize(() => this.authBusy.set(false))).subscribe({
        next: (session) => this.finishSignIn(session),
        error: (error: HttpErrorResponse) => this.setAuthFailure(error),
      });
      return;
    }
    this.api.register(this.authEmail(), this.authPassword(), this.authName(), this.authReferralCode().trim())
      .pipe(finalize(() => this.authBusy.set(false))).subscribe({
        next: (response) => {
          this.authNotice.set(response.message);
          this.authPassword.set('');
          if (response.session) this.finishSignIn(response.session);
        },
        error: (error: HttpErrorResponse) => this.setAuthFailure(error),
      });
  }

  submitAdminLogin(): void {
    this.authMode.set('login');
    this.submitAuth();
  }

  requestVerificationEmail(): void {
    if (!this.authEmail().trim() || this.emailActionBusy()) return;
    this.emailActionBusy.set(true);
    this.authNotice.set('');
    this.api.requestEmailVerification(this.authEmail().trim()).pipe(finalize(() => this.emailActionBusy.set(false))).subscribe({
      next: (response) => this.authNotice.set(response.message),
      error: () => this.authNotice.set('If the account needs verification, a one-time link will be sent.'),
    });
  }

  requestPasswordReset(): void {
    if (!this.authEmail().trim() || this.emailActionBusy()) return;
    this.emailActionBusy.set(true);
    this.authNotice.set('');
    this.api.requestPasswordReset(this.authEmail().trim()).pipe(finalize(() => this.emailActionBusy.set(false))).subscribe({
      next: (response) => this.authNotice.set(response.message),
      error: () => this.authNotice.set('If the account exists, a password reset link will be sent.'),
    });
  }

  completePasswordReset(): void {
    if (!this.passwordResetToken() || this.passwordResetValue().length < 12 || this.emailActionBusy()) return;
    this.emailActionBusy.set(true);
    this.authError.set('');
    this.api.completePasswordReset(this.passwordResetToken(), this.passwordResetValue())
      .pipe(finalize(() => this.emailActionBusy.set(false))).subscribe({
        next: (response) => {
          this.authNotice.set(response.message);
          this.passwordResetToken.set('');
          this.passwordResetValue.set('');
          this.authMode.set('login');
          this.clearActionQuery('resetPassword');
        },
        error: () => this.authError.set('That reset link is invalid, expired, or already used. Request a new link and try again.'),
      });
  }

  private finishSignIn(session: import('./product.model').AuthResponse): void {
    this.authNotice.set('');
    this.api.startSession(session);
    this.loadBudgets();
    this.loadAccountData();
    this.loadRecommendations();
    if (this.adminPortalMode()) {
      this.activeView.set('admin');
      if (session.user.roles.includes('ADMIN')) {
        this.loadAdmin();
        void this.router.navigateByUrl('/admin/dashboard');
      }
    }
    if (this.socialJoinToken()) {
      this.activeView.set('social');
      this.loadSocialGroups();
    }
    this.authPassword.set('');
  }

  private setAuthFailure(error: HttpErrorResponse): void {
    const detail = error.error?.detail ?? error.error?.message;
    this.authError.set(typeof detail === 'string' ? detail : 'NOVA could not complete that request. Check the details and try again.');
  }

  private clearActionQuery(key: string): void {
    if (typeof window === 'undefined') return;
    const next = new URL(window.location.href);
    next.searchParams.delete(key);
    window.history.replaceState({}, '', next.toString());
  }

  shareReferralCode(): void {
    const code = this.api.session()?.user.referralCode;
    if (!code || typeof window === 'undefined') return;
    const url = `${window.location.origin}/?ref=${encodeURIComponent(code)}`;
    if (navigator.clipboard) navigator.clipboard.writeText(url).catch(() => undefined);
  }

  setSocialNotificationPreference(group: SocialGroupDetail, enabled: boolean): void {
    if (this.socialNotificationsBusy()) return;
    this.socialNotificationsBusy.set(true);
    this.api.setSocialNotifications(group.group.id, enabled)
      .pipe(finalize(() => this.socialNotificationsBusy.set(false))).subscribe({
        next: (response) => this.socialGroup.update((value) => value?.group.id === group.group.id
          ? { ...value, currentUserNotificationsEnabled: response.enabled } : value),
        error: () => this.socialError.set('NOVA could not update group notifications.'),
      });
  }

  logout(): void {
    this.api.endSession();
    this.authNotice.set('You have signed out securely. Sign in again whenever you are ready.');
    this.authError.set('');
    this.forgotPasswordMode.set(false);
    this.socialGroups.set([]);
    this.socialGroup.set(null);
    this.socialInviteUrl.set('');
    this.socialInviteId.set(null);
    this.socialNotice.set('');
    this.budgetPlans.set([]);
    this.priceAlerts.set([]);
    this.notifications.set([]);
    this.recommendations.set(null);
    this.rewardSummary.set(null);
    this.referralSummary.set(null);
    this.profileInterests.set([]);
    this.accountProfile.set(null);
    this.addresses.set([]);
    this.selectedAddressId.set(null);
    this.profileMessage.set('');
    this.addressMessage.set('');
    this.recipientName.set('');
    this.shippingLine1.set('');
    this.shippingLine2.set('');
    this.shippingCity.set('');
    this.shippingRegion.set('');
    this.shippingPostalCode.set('');
    this.shippingCountry.set('IN');
    this.authPassword.set('');
    this.authMode.set('login');
    if (this.adminPortalMode()) {
      this.setView('admin');
      void this.router.navigateByUrl('/admin/login');
    }
    else this.setView('account');
  }

  budgetProgress(budget: BudgetResponse): number {
    if (budget.amount <= 0) return 0;
    return Math.max(0, Math.min(100, budget.subtotal / budget.amount * 100));
  }

  loadOrders(): void {
    if (!this.api.session()) return;
    this.ordersLoading.set(true);
    this.orderError.set('');
    this.api.orders().pipe(finalize(() => this.ordersLoading.set(false))).subscribe({
      next: (items) => this.orders.set(items),
      error: () => this.orderError.set('NOVA could not load your order history. Sign in again and try once more.'),
    });
  }

  loadBudgets(): void {
    if (!this.api.session()) { this.budgetPlans.set([]); return; }
    this.budgetLoading.set(true);
    this.budgetError.set('');
    this.api.budgets().pipe(finalize(() => this.budgetLoading.set(false))).subscribe({
      next: (items) => this.budgetPlans.set(items),
      error: () => this.budgetError.set('NOVA could not load your budget plans. Sign in again and retry.'),
    });
  }

  createBudget(): void {
    const amount = this.budgetAmount();
    if (!amount || amount <= 0 || this.budgetBusy()) return;
    this.budgetBusy.set(true);
    this.budgetError.set('');
    this.api.createBudget(this.budgetName().trim(), amount, 'INR', this.budgetPriorities().trim())
      .pipe(finalize(() => this.budgetBusy.set(false))).subscribe({
        next: (budget) => this.budgetPlans.update((items) => [budget, ...items]),
        error: (error: HttpErrorResponse) => this.budgetError.set(error.error?.detail ?? 'NOVA could not create this budget.'),
      });
  }

  addBudgetItem(budget: BudgetResponse): void {
    const productId = this.budgetProductId();
    if (!productId || this.budgetBusy()) return;
    this.budgetBusy.set(true);
    this.budgetError.set('');
    this.api.addBudgetItem(budget.id, productId, this.budgetQuantity())
      .pipe(finalize(() => this.budgetBusy.set(false))).subscribe({
        next: (updated) => this.replaceBudget(updated),
        error: (error: HttpErrorResponse) => this.budgetError.set(error.error?.detail ?? 'NOVA could not add this catalogue item.'),
      });
  }

  findBudgetSuggestions(budget: BudgetResponse): void {
    if (this.budgetSuggestionsBusy() !== null) return;
    this.budgetSuggestionsBusy.set(budget.id);
    this.budgetError.set('');
    this.api.budgetSuggestions(budget.id).pipe(finalize(() => this.budgetSuggestionsBusy.set(null))).subscribe({
      next: (suggestions) => this.budgetSuggestions.update((current) => ({ ...current, [budget.id]: suggestions })),
      error: (error: HttpErrorResponse) => this.budgetError.set(error.error?.detail ?? 'NOVA could not find budget options.'),
    });
  }

  addSuggestedBudgetItem(budget: BudgetResponse, product: Product): void {
    if (this.budgetBusy()) return;
    this.budgetBusy.set(true);
    this.api.addBudgetItem(budget.id, product.id, 1).pipe(finalize(() => this.budgetBusy.set(false))).subscribe({
      next: (updated) => {
        this.replaceBudget(updated);
        this.budgetSuggestions.update((current) => {
          const copy = { ...current };
          delete copy[budget.id];
          return copy;
        });
      },
      error: (error: HttpErrorResponse) => this.budgetError.set(error.error?.detail ?? 'NOVA could not add this suggestion.'),
    });
  }

  removeBudgetItem(budgetId: number, itemId: number): void {
    this.api.removeBudgetItem(budgetId, itemId).subscribe({
      next: (updated) => this.replaceBudget(updated),
      error: () => this.budgetError.set('NOVA could not remove this planned item.'),
    });
  }

  deleteBudget(budgetId: number): void {
    this.api.deleteBudget(budgetId).subscribe({
      next: () => this.budgetPlans.update((items) => items.filter((item) => item.id !== budgetId)),
      error: () => this.budgetError.set('NOVA could not delete this budget plan.'),
    });
  }

  private replaceBudget(updated: BudgetResponse): void {
    this.budgetPlans.update((items) => items.map((item) => item.id === updated.id ? updated : item));
  }

  placeOrder(): void {
    if (!this.api.session() || this.orderBusy()) return;
    if (this.hasBeautyPreviewItems()) {
      this.orderError.set('Your bag contains preview items with no verified stock. Remove them before placing an order.');
      return;
    }
    this.orderBusy.set(true);
    this.orderError.set('');
    this.api.placeOrder({
      recipientName: this.recipientName().trim(),
      line1: this.shippingLine1().trim(),
      line2: this.shippingLine2().trim(),
      city: this.shippingCity().trim(),
      region: this.shippingRegion().trim(),
      postalCode: this.shippingPostalCode().trim(),
      country: this.shippingCountry().trim().toUpperCase(),
    }).pipe(finalize(() => this.orderBusy.set(false))).subscribe({
      next: (order) => {
        this.latestOrder.set(order);
        this.orders.update((current) => [order, ...current.filter((item) => item.id !== order.id)]);
        this.api.loadCart();
        this.activeView.set('orders');
      },
      error: (error: HttpErrorResponse) => {
        const detail = error.error?.detail ?? error.error?.message;
        this.orderError.set(typeof detail === 'string' ? detail : 'NOVA could not place this order record. Please review your bag and try again.');
      },
    });
  }

  cancelOrder(order: OrderResponse): void {
    this.api.cancelOrder(order.id).subscribe({
      next: (updated) => {
        this.orders.update((current) => current.map((item) => item.id === updated.id ? updated : item));
        if (this.latestOrder()?.id === updated.id) this.latestOrder.set(updated);
      },
      error: () => this.orderError.set('NOVA could not cancel this order. It may have already moved to another status.'),
    });
  }

  openOrderReceipt(orderId: number): void {
    if (this.receiptBusyId() !== null) return;
    this.receiptBusyId.set(orderId);
    this.orderError.set('');
    this.api.orderReceipt(orderId).pipe(finalize(() => this.receiptBusyId.set(null))).subscribe({
      next: (receipt) => this.orderReceipt.set(receipt),
      error: () => this.orderError.set('NOVA could not load this order receipt. Sign in again and retry.'),
    });
  }

  closeOrderReceipt(): void { this.orderReceipt.set(null); }

  printOrderReceipt(): void { window.print(); }

  openOrderSupport(orderId: number): void {
    this.supportOrderId.set(orderId);
    this.supportQuestion.set('');
    this.supportResponse.set(null);
    this.supportError.set('');
  }

  askOrderSupport(orderId: number): void {
    if (!this.supportQuestion().trim() || this.supportBusy()) return;
    this.supportBusy.set(true);
    this.supportError.set('');
    this.supportResponse.set(null);
    this.api.askOrderSupport(orderId, this.supportQuestion().trim())
      .pipe(finalize(() => this.supportBusy.set(false))).subscribe({
        next: (response) => this.supportResponse.set(response),
        error: (error: HttpErrorResponse) => this.supportError.set(error.error?.detail ?? 'NOVA could not answer this order question right now.'),
      });
  }

  selectCategory(slug: string): void {
    this.activeView.set('discover');
    this.beautyBrandPageSlug.set('');
    this.beautyBrandDirectoryOpen.set(false);
    this.brandFilter.set('');
    this.category.set(slug);
    this.query.set('');
    this.loadProducts();
    void this.router.navigateByUrl(slug === 'beauty-cosmetics' ? '/beauty' : `/category/${encodeURIComponent(slug)}`);
    setTimeout(() => window.scrollTo({ top: 0, behavior: 'smooth' }), 80);
  }

  openBeautyHeroCampaign(): void {
    const target = this.beautyCampaigns()[0]?.targetUrl;
    if (target?.startsWith('/')) {
      void this.router.navigateByUrl(target);
      return;
    }
    if (target?.startsWith('https://')) {
      window.open(target, '_blank', 'noopener,noreferrer');
      return;
    }
    this.openBeautyBrand(this.beautyHeroBanner.brandSlug);
  }

  orderBeautyBrand(slide: BeautyPromoSlide): void {
    this.openBeautyBrand(slide.brandSlug);
  }

  openBeautyBrand(slug: string): void {
    const brand = this.beautyBrands.find((item) => item.slug === slug);
    if (!brand) return;
    this.activeView.set('discover');
    this.category.set('beauty-cosmetics');
    this.query.set('');
    this.brandFilter.set(brand.brand);
    this.beautyBrandPageSlug.set(slug);
    this.beautyBrandDirectoryOpen.set(false);
    if (slug === 'swiss-beauty') {
      this.swissFilterSelections.set({});
      this.swissExpandedFilter.set('');
      this.swissMaxPrice.set(949);
      this.swissSearch.set('');
      this.swissSort.set('featured');
    }
    void this.router.navigateByUrl(`/brand/${encodeURIComponent(slug)}`);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  toggleSwissFilter(facet: SwissBeautyFacet, option: string): void {
    this.swissFilterSelections.update((selection) => {
      const selected = selection[facet] ?? [];
      const next = selected.includes(option) ? selected.filter((item) => item !== option) : [...selected, option];
      return { ...selection, [facet]: next };
    });
  }

  isSwissFilterSelected(facet: SwissBeautyFacet, option: string): boolean {
    return (this.swissFilterSelections()[facet] ?? []).includes(option);
  }

  resetSwissCollectionFilters(): void {
    this.swissFilterSelections.set({});
    this.swissExpandedFilter.set('');
    this.swissMaxPrice.set(949);
    this.swissSearch.set('');
    this.swissSort.set('featured');
  }

  openBeautyBrandDirectory(): void {
    this.activeView.set('discover');
    this.category.set('beauty-cosmetics');
    this.query.set('');
    this.brandFilter.set('');
    this.beautyBrandPageSlug.set('');
    this.beautyDirectorySearch.set('');
    this.beautyDirectoryCategory.set('All Brands');
    this.beautyBrandDirectoryOpen.set(true);
    void this.router.navigateByUrl('/brands');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  returnToBeauty(): void {
    this.beautyBrandPageSlug.set('');
    this.beautyBrandDirectoryOpen.set(false);
    this.brandFilter.set('');
    this.selectCategory('beauty-cosmetics');
  }

  setBeautyProductFilter(filter: string): void {
    this.beautyProductFilter.set(filter);
    this.scrollToCatalogue();
  }

  beautyReferenceImage(product: Product): string {
    const spec = BEAUTY_REFERENCE_PRODUCT_SPECS.find((item) => item.brand.test(product.brand) && item.name.test(product.name));
    return spec ? mediaAssetUrl(`/assets/beauty-reference/${spec.image}`) : '';
  }

  beautyReferenceSize(product: Product): string {
    return BEAUTY_REFERENCE_PRODUCT_SPECS.find((item) => item.slug === product.slug)?.size ?? '';
  }

  beautyReferenceOriginalPrice(product: Product): number | null {
    return BEAUTY_REFERENCE_PRODUCT_SPECS.find((item) => item.slug === product.slug)?.originalPrice ?? null;
  }

  beautyReferenceDiscount(product: Product): number {
    const original = this.beautyReferenceOriginalPrice(product);
    return original ? Math.round((1 - product.price / original) * 100) : 0;
  }

  beautyCartQuantity(productSlug: string): number {
    return this.api.cart().find((line) => line.product.slug === productSlug)?.quantity ?? 0;
  }

  hasBeautyPreviewItems(): boolean {
    return this.api.cart().some((line) => line.product.demoRecord);
  }

  setBeautySort(value: string): void {
    this.sort.set(value);
    this.loadProducts();
  }

  beautyDirectoryGroups(): { letter: string; brands: BeautyBrand[] }[] {
    const query = this.beautyDirectorySearch().trim().toLocaleLowerCase();
    const category = this.beautyDirectoryCategory();
    const makeup = new Set(['swiss-beauty', 'mars', 'sugar', 'maybelline', 'lakme', 'loreal-paris', 'matt-look', 'sheglam', 'renee', 'kay-beauty', 'insight-cosmetics', 'blue-heaven', 'ny-bae', 'faces-canada', 'colorbar', 'pac', 'huda-beauty', 'mac', 'elf', 'makeup-revolution', 'wet-n-wild', 'nyx', 'milani', 'revlon', 'fenty-beauty', 'anastasia-beverly-hills', 'avon', 'bobbi-brown']);
    const skincare = new Set(['dot-and-key', 'pilgrim', 'minimalist', 'the-derma-co', 'mamaearth', 'plum', 'foxtale', 'aqualogica', 'dr-sheths', 'deconstruct', 'conscious-chemist', 'the-ordinary', 'cetaphil', 'cerave', 'neutrogena', 'nivea', 'garnier', 'ponds', 'cosrx', 'beauty-of-joseon', 'lotus-herbals', 'biotique', 'himalaya']);
    const luxury = new Set(['huda-beauty', 'mac', 'fenty-beauty', 'loreal-professionnel', 'bare-anatomy', 'love-beauty-and-planet', 'makeup-revolution', 'wet-n-wild', 'nyx', 'milani', 'revlon', 'bella-vita', 'anastasia-beverly-hills', 'bobbi-brown']);
    const brands = this.beautyBrands.filter((brand) => {
      const matchesSearch = !query || `${brand.brand} ${brand.headline}`.toLocaleLowerCase().includes(query);
      const matchesCategory = category === 'All Brands' || (category === 'Makeup' && makeup.has(brand.slug)) || (category === 'Skincare' && skincare.has(brand.slug)) || (category === 'Luxury' && luxury.has(brand.slug));
      return matchesSearch && matchesCategory;
    }).sort((a, b) => a.brand.localeCompare(b.brand));
    const groups = new Map<string, BeautyBrand[]>();
    for (const brand of brands) {
      const letter = brand.brand.normalize('NFD').replace(/[\u0300-\u036f]/g, '').charAt(0).toUpperCase();
      groups.set(letter, [...(groups.get(letter) ?? []), brand]);
    }
    return [...groups.entries()].map(([letter, groupedBrands]) => ({ letter, brands: groupedBrands }));
  }

  beautyDirectoryHasLetter(letter: string): boolean {
    return this.beautyDirectoryGroups().some((group) => group.letter === letter);
  }

  scrollToBeautyLetter(letter: string): void {
    const section = document.getElementById(`beauty-brand-letter-${letter}`);
    section?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  scrollToBeautySection(sectionId: string): void {
    if (sectionId === 'beauty-brands') {
      this.openBeautyBrandDirectory();
      return;
    }
    document.getElementById(sectionId)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  focusBeautySearch(): void {
    this.beautySearchOpen.set(true);
    setTimeout(() => document.getElementById('beauty-product-search')?.focus(), 0);
  }

  submitBeautySearch(): void {
    this.search();
    this.scrollToCatalogue();
  }

  moveBeautyTrendingBrands(direction: number): void {
    const rail = document.getElementById('beauty-trending-rail');
    if (!rail) return;
    const card = rail.querySelector<HTMLElement>(':scope > button');
    const gap = Number.parseFloat(getComputedStyle(rail).columnGap) || 0;
    const step = card ? card.getBoundingClientRect().width + gap : rail.clientWidth * 0.82;
    if (direction > 0 && rail.scrollLeft + rail.clientWidth >= rail.scrollWidth - 6) {
      rail.scrollTo({ left: 0, behavior: 'smooth' });
      return;
    }
    rail.scrollBy({ left: direction * step, behavior: 'smooth' });
  }

  pauseBeautyBrandAutoplay(): void {
    if (this.beautyBrandTimer !== null && typeof window !== 'undefined') window.clearInterval(this.beautyBrandTimer);
    this.beautyBrandTimer = null;
  }

  resumeBeautyBrandAutoplay(): void {
    this.pauseBeautyBrandAutoplay();
    if (typeof window === 'undefined' || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    this.beautyBrandTimer = window.setInterval(() => {
      if (this.category() === 'beauty-cosmetics' && !this.beautyBrandDirectoryOpen() && !this.beautyBrandPageSlug()) this.moveBeautyTrendingBrands(1);
    }, 3_800);
  }

  scrollToCatalogue(): void {
    setTimeout(() => document.getElementById('catalogue-section')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 80);
  }

  showAllCategories(): void {
    this.setView('discover');
    this.resetCatalogFilters();
  }

  selectStorefrontNavItem(item: StorefrontNavItem): void {
    if (item.categorySlug) {
      this.selectCategory(item.categorySlug);
      return;
    }
    this.setView('discover');
    this.resetCatalogFilters();
  }

  isStorefrontNavItemActive(item: StorefrontNavItem): boolean {
    return this.activeView() === 'discover' && this.category() === (item.categorySlug ?? '');
  }

  scrollToCategories(): void {
    if (this.activeView() !== 'discover') this.setView('discover');
    setTimeout(() => document.getElementById('home-category-rail')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 50);
  }

  scrollToCategoryGroup(_slug: string): void {
    this.selectCategory(_slug);
  }

  selectedCategoryName(): string {
    return this.categoryPageCategory()?.name ?? '';
  }

  searchBrand(brand: string): void {
    const item = this.brands().find(x => x.name === brand);
    if (item) { void this.router.navigate(['/brand', item.slug]); return; }
    this.category.set('');
    this.query.set('');
    this.brandFilter.set(brand);
    this.activeView.set('discover');
    this.loadProducts();
    setTimeout(() => document.getElementById('catalogue-section')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 80);
  }

  setBrandFilter(brand: string): void {
    this.brandFilter.set(brand);
    this.loadProducts();
  }

  resetCatalogFilters(): void {
    this.category.set('');
    this.query.set('');
    this.sort.set('relevance');
    this.brandFilter.set('');
    this.maxPriceFilter.set(null);
    this.minRatingFilter.set(null);
    this.inStockOnly.set(false);
    this.loadProducts();
    if (typeof window !== 'undefined' && (window.location.pathname.startsWith('/category/') || window.location.pathname.startsWith('/brand/') || window.location.pathname === '/brands' || window.location.pathname === '/beauty')) void this.router.navigateByUrl('/');
  }

  openLocationSelector(): void {
    this.locationInput.set(this.shoppingAreaLabel() === 'Choose area' ? '' : this.shoppingAreaLabel());
    this.locationSelectorOpen.set(true);
    if (this.api.session()) this.api.addresses().subscribe({ next: (items) => this.addresses.set(items) });
  }

  saveShoppingArea(): void {
    const value = this.locationInput().trim().replace(/\s+/g, ' ');
    if (!value) return;
    this.shoppingArea.set(value);
    if (typeof window !== 'undefined') window.localStorage.setItem('nova.shopping-area.v1', value);
    this.locationSelectorOpen.set(false);
  }

  clearShoppingArea(): void {
    this.shoppingArea.set('');
    this.locationInput.set('');
    if (typeof window !== 'undefined') window.localStorage.removeItem('nova.shopping-area.v1');
  }

  chooseShoppingAddress(address: AddressResponse): void {
    const value = address.city.trim();
    this.shoppingArea.set(value);
    this.locationInput.set(value);
    if (typeof window !== 'undefined') window.localStorage.setItem('nova.shopping-area.v1', value);
    this.locationSelectorOpen.set(false);
  }

  isCategoryGroupActive(rootId: number): boolean {
    const selected = this.categories().find((item) => item.slug === this.category());
    return selected?.parentId === rootId;
  }

  private rememberSearch(value: string): void {
    const search = value.trim();
    if (!search) return;
    const searches = [search, ...this.recentSearches().filter((item) => item.toLowerCase() !== search.toLowerCase())].slice(0, 6);
    this.recentSearches.set(searches);
    if (typeof window !== 'undefined') window.localStorage.setItem('nova.recent-searches.v1', JSON.stringify(searches));
  }

  search(): void {
    const searchText = this.query().trim().toLowerCase();
    this.rememberSearch(this.query());
    const exactCategory = this.categories().find((item) => item.name.toLowerCase() === searchText || item.slug === searchText);
    if (exactCategory?.parentId) {
      this.selectCategory(exactCategory.slug);
      return;
    }
    if (exactCategory && (exactCategory.parentId ?? null) === null) {
      this.selectCategory(exactCategory.slug);
      return;
    }
    this.activeView.set('discover');
    this.loadProducts();
    if (typeof window !== 'undefined' && window.location.pathname.startsWith('/category/')) void this.router.navigateByUrl('/');
  }

  submitAdvisor(): void {
    if (!this.advisorQuery().trim()) return;
    this.advisorBusy.set(true);
    this.advisorError.set('');
    this.advisorResult.set(null);
    const preferences = this.advisorPreferences().split(',').map((value) => value.trim()).filter(Boolean).slice(0, 12);
    this.api.advise({
      query: this.advisorQuery().trim(),
      budgetAmount: this.advisorBudget() || null,
      currency: 'INR',
      preferences,
      limit: 4,
    }).pipe(finalize(() => this.advisorBusy.set(false))).subscribe({
      next: (result) => this.advisorResult.set(result),
      error: (error: HttpErrorResponse) => {
        const serviceDown = error.status === 0 || error.status === 502 || error.status === 503;
        this.advisorError.set(serviceDown
          ? 'The advisor service is offline. Start the FastAPI service on port 8000 and try again.'
          : 'NOVA could not create suggestions for this request. Please try again.');
      },
    });
  }

  productFor(slug: string): Product | undefined {
    return this.products().find((product) => product.slug === slug);
  }

  advisorProduct(slug: string): Product | undefined {
    return this.products().find((product) => product.slug === slug);
  }

  formatPrice(value: number, currency = 'INR'): string {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency, maximumFractionDigits: 0 }).format(value);
  }

  iconFor(category: string): string {
    const icons: Record<string, string> = {
      audio: '♫', workspace: '▤', home: '◍', wearables: '◌', everyday: '▰',
    };
    return icons[category] ?? '✦';
  }

  titleForView(): string {
    const titles: Record<ViewName, string> = {
      discover: 'Shop the NOVA catalogue',
      saved: 'Your saved list',
      compare: 'Compare your shortlist',
      cart: 'Your bag',
      orders: 'Your orders',
      budget: 'Plan your budget',
      social: 'Shop together',
      activity: 'Alerts & activity',
      admin: this.adminPortalMode() && !this.isAdmin() ? 'Administrator sign in' : 'Admin control center',
      advisor: 'A little help choosing',
      account: 'Your NOVA account',
    };
    return titles[this.activeView()];
  }
}
