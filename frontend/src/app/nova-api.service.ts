import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, signal } from '@angular/core';
import { Observable, finalize, of, switchMap, tap } from 'rxjs';
import { ActionMessageResponse, AddressResponse, AdminBrandRequest, AdminCategoryRequest, AdminDashboardSummary, AdminOrderResponse, AdminProduct, AdminProductRequest, AdminUserResponse, AdvisorResponse, AuthResponse, BeautyImportApprovalRequest, BeautyImportBatch, BeautyImportBatchRequest, BeautyImportItem, Brand, BudgetResponse, BudgetSuggestionResponse, Category, ComparisonShareCreatedResponse, ComparisonShareLinkSummary, ComparisonSharedResponse, ComparisonVerdictResponse, MediaAsset, NotificationResponse, OrderReceiptResponse, OrderResponse, OrderSupportResponse, PageResponse, PriceAlertResponse, PriceHistoryResponse, PrivateDocument, Product, ProfileResponse, R2StorageUsage, RecommendationResponse, RegistrationResponse, ReferralSummaryResponse, RewardsResponse, ReviewHelpfulResponse, ReviewInsightsResponse, ReviewReportResponse, ReviewResponse, SearchSuggestion, SocialGroup, SocialGroupDetail, SocialInvite, SocialMessageReportAdmin, SocialMessageReportReceipt, StorefrontCampaign, UserResponse } from './product.model';

declare const NOVA_API_ROOT: string | undefined;
export const API_ROOT = typeof NOVA_API_ROOT === 'string' ? NOVA_API_ROOT : 'http://localhost:8081/api/v1';
const CART_KEY = 'nova.demo.cart.v1';
const SAVED_KEY = 'nova.demo.saved.v1';
const COMPARE_KEY = 'nova.demo.compare.v1';
const SESSION_KEY = 'nova.session.v1';

export interface CartLine {
  itemId?: number;
  product: Product;
  quantity: number;
}

interface CartApiResponse {
  items: Array<{ itemId: number; product: Product; quantity: number; lineTotal: number }>;
  subtotal: number;
  currency: string;
}

interface ShippingAddress {
  recipientName: string;
  line1: string;
  line2: string;
  city: string;
  region: string;
  postalCode: string;
  country: string;
}

@Injectable({ providedIn: 'root' })
export class NovaApiService {
  readonly cart = signal<CartLine[]>(this.read<CartLine[]>(CART_KEY, []));
  readonly saved = signal<string[]>(this.read<string[]>(SAVED_KEY, []));
  readonly compare = signal<string[]>(this.read<string[]>(COMPARE_KEY, []));
  readonly session = signal<AuthResponse | null>(this.read<AuthResponse | null>(SESSION_KEY, null));
  readonly cartMessage = signal('');
  readonly cartErrorSlug = signal('');
  readonly cartBusySlugs = signal<string[]>([]);
  readonly wishlistMessage = signal('');
  readonly wishlistProducts = signal<Product[]>([]);
  private refreshTimer: ReturnType<typeof setTimeout> | null = null;

  constructor(private readonly http: HttpClient) {
    this.scheduleRefresh(this.session());
  }

  products(q = '', category = '', sort = 'relevance', brand = '', page = 0): Observable<PageResponse<Product>> {
    let params = new HttpParams().set('sort', sort).set('size', '48').set('page', page);
    if (q.trim()) params = params.set('q', q.trim());
    if (category) params = params.set('category', category);
    if (brand.trim()) params = params.set('brand', brand.trim());
    return this.http.get<PageResponse<Product>>(`${API_ROOT}/products`, { params });
  }

  productBySlug(slug: string): Observable<Product> {
    return this.http.get<Product>(`${API_ROOT}/products/${encodeURIComponent(slug)}`);
  }

  categories(): Observable<Category[]> {
    return this.http.get<Category[]>(`${API_ROOT}/categories`);
  }

  brands(category = ''): Observable<Brand[]> {
    return this.http.get<Brand[]>(`${API_ROOT}/brands`, {params: category ? new HttpParams().set('category',category) : new HttpParams()});
  }

  searchSuggestions(q: string): Observable<SearchSuggestion[]> {
    return this.http.get<SearchSuggestion[]>(`${API_ROOT}/products/suggestions`, { params: { q } });
  }

  storefrontCampaigns(placement: 'home' | 'beauty'): Observable<StorefrontCampaign[]> {
    return this.http.get<StorefrontCampaign[]>(`${API_ROOT}/storefront/campaigns`, { params: { placement } });
  }

  adminDashboardSummary(): Observable<AdminDashboardSummary> {
    return this.http.get<AdminDashboardSummary>(`${API_ROOT}/admin/dashboard/summary`, { headers: this.authHeaders() });
  }

  beautyImportBatches(): Observable<BeautyImportBatch[]> {
    return this.http.get<BeautyImportBatch[]>(`${API_ROOT}/admin/beauty-import/batches`, { headers: this.authHeaders() });
  }

  stageBeautyImport(request: BeautyImportBatchRequest): Observable<BeautyImportBatch> {
    return this.http.post<BeautyImportBatch>(`${API_ROOT}/admin/beauty-import/batches`, request, { headers: this.authHeaders() });
  }

  beautyImportItems(batchId: number): Observable<BeautyImportItem[]> {
    return this.http.get<BeautyImportItem[]>(`${API_ROOT}/admin/beauty-import/batches/${batchId}/items`, { headers: this.authHeaders() });
  }

  approveBeautyImportItem(batchId: number, itemId: number, request: BeautyImportApprovalRequest): Observable<BeautyImportItem> {
    return this.http.post<BeautyImportItem>(`${API_ROOT}/admin/beauty-import/batches/${batchId}/items/${itemId}/approve`, request,
      { headers: this.authHeaders() });
  }

  rejectBeautyImportItem(batchId: number, itemId: number): Observable<BeautyImportItem> {
    return this.http.post<BeautyImportItem>(`${API_ROOT}/admin/beauty-import/batches/${batchId}/items/${itemId}/reject`, {},
      { headers: this.authHeaders() });
  }

  pendingMediaAssets(): Observable<MediaAsset[]> {
    return this.http.get<MediaAsset[]>(`${API_ROOT}/admin/media/pending`, { headers: this.authHeaders() });
  }

  r2StorageUsage(): Observable<R2StorageUsage> {
    return this.http.get<R2StorageUsage>(`${API_ROOT}/admin/media/storage-usage`, { headers: this.authHeaders() });
  }

  moderateMediaAsset(id: number, status: 'APPROVED' | 'REJECTED' | 'HIDDEN'): Observable<MediaAsset> {
    return this.http.patch<MediaAsset>(`${API_ROOT}/admin/media/${id}/status`, { status }, { headers: this.authHeaders() });
  }

  uploadPublicMedia(assetType: 'CATEGORY_IMAGE' | 'BRAND_LOGO' | 'BEAUTY_BANNER' | 'HOMEPAGE_PROMOTION', ownerKey: string,
                    file: File, altText: string, sourceType: string, sourceReference: string,
                    rightsConfirmed: boolean, title = '', targetUrl = ''): Observable<MediaAsset> {
    const body = new FormData();
    body.append('file', file);
    body.append('altText', altText);
    body.append('sourceType', sourceType);
    body.append('sourceReference', sourceReference);
    body.append('rightsConfirmed', String(rightsConfirmed));
    if (title) body.append('title', title);
    if (targetUrl) body.append('targetUrl', targetUrl);
    return this.http.post<MediaAsset>(`${API_ROOT}/admin/media/${assetType}/${encodeURIComponent(ownerKey)}`, body,
      { headers: this.authHeaders() });
  }

  uploadReviewImage(productId: number, reviewId: number, file: File, altText: string,
                    sourceReference: string, rightsConfirmed: boolean): Observable<MediaAsset> {
    const body = new FormData();
    body.append('file', file);
    body.append('altText', altText);
    body.append('sourceReference', sourceReference);
    body.append('rightsConfirmed', String(rightsConfirmed));
    return this.http.post<MediaAsset>(`${API_ROOT}/products/${productId}/reviews/${reviewId}/images`, body,
      { headers: this.authHeaders() });
  }

  privateDocuments(): Observable<PrivateDocument[]> {
    return this.http.get<PrivateDocument[]>(`${API_ROOT}/users/me/documents`, { headers: this.authHeaders() });
  }

  uploadPrivateDocument(file: File, title: string): Observable<PrivateDocument> {
    const body = new FormData();
    body.append('file', file);
    body.append('title', title);
    return this.http.post<PrivateDocument>(`${API_ROOT}/users/me/documents`, body, { headers: this.authHeaders() });
  }

  privateDocumentDownload(id: number): Observable<{ url: string; expiresAt: string }> {
    return this.http.get<{ url: string; expiresAt: string }>(`${API_ROOT}/users/me/documents/${id}/download`, { headers: this.authHeaders() });
  }

  deletePrivateDocument(id: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/users/me/documents/${id}`, { headers: this.authHeaders() });
  }

  socialGroups(): Observable<SocialGroup[]> {
    return this.http.get<SocialGroup[]>(`${API_ROOT}/social/groups`, { headers: this.authHeaders() });
  }

  createSocialGroup(name: string): Observable<SocialGroup> {
    return this.http.post<SocialGroup>(`${API_ROOT}/social/groups`, { name }, { headers: this.authHeaders() });
  }

  socialGroup(id: number): Observable<SocialGroupDetail> {
    return this.http.get<SocialGroupDetail>(`${API_ROOT}/social/groups/${id}`, { headers: this.authHeaders() });
  }

  setSocialNotifications(groupId: number, enabled: boolean): Observable<{ enabled: boolean }> {
    return this.http.patch<{ enabled: boolean }>(`${API_ROOT}/social/groups/${groupId}/notifications`, { enabled }, {
      headers: this.authHeaders(),
    });
  }

  createSocialInvite(groupId: number, expiresInDays: number): Observable<SocialInvite> {
    return this.http.post<SocialInvite>(`${API_ROOT}/social/groups/${groupId}/invites`, { expiresInDays }, { headers: this.authHeaders() });
  }

  revokeSocialInvite(groupId: number, inviteId: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/social/groups/${groupId}/invites/${inviteId}`, { headers: this.authHeaders() });
  }

  acceptSocialInvite(token: string): Observable<SocialGroup> {
    return this.http.post<SocialGroup>(`${API_ROOT}/social/invites/${encodeURIComponent(token)}/accept`, {}, { headers: this.authHeaders() });
  }

  sendSocialMessage(groupId: number, message: string, productId: number | null): Observable<unknown> {
    return this.http.post(`${API_ROOT}/social/groups/${groupId}/messages`, { message, productId }, { headers: this.authHeaders() });
  }

  reportSocialMessage(groupId: number, messageId: number, reason: string, details = ''): Observable<SocialMessageReportReceipt> {
    return this.http.post<SocialMessageReportReceipt>(`${API_ROOT}/social/groups/${groupId}/messages/${messageId}/reports`,
      { reason, details }, { headers: this.authHeaders() });
  }

  blockSocialUser(userId: number): Observable<number[]> {
    return this.http.post<number[]>(`${API_ROOT}/social/blocks/${userId}`, {}, { headers: this.authHeaders() });
  }

  unblockSocialUser(userId: number): Observable<number[]> {
    return this.http.delete<number[]>(`${API_ROOT}/social/blocks/${userId}`, { headers: this.authHeaders() });
  }

  shareSocialProduct(groupId: number, productId: number, note: string): Observable<unknown> {
    return this.http.post(`${API_ROOT}/social/groups/${groupId}/products`, { productId, note }, { headers: this.authHeaders() });
  }

  removeSocialProduct(groupId: number, productId: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/social/groups/${groupId}/products/${productId}`, { headers: this.authHeaders() });
  }

  leaveSocialGroup(groupId: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/social/groups/${groupId}/members/me`, { headers: this.authHeaders() });
  }

  removeSocialMember(groupId: number, userId: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/social/groups/${groupId}/members/${userId}`, { headers: this.authHeaders() });
  }

  deleteSocialGroup(groupId: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/social/groups/${groupId}`, { headers: this.authHeaders() });
  }

  adminCategories(): Observable<Category[]> {
    return this.http.get<Category[]>(`${API_ROOT}/admin/categories`, { headers: this.authHeaders() });
  }

  createAdminCategory(request: AdminCategoryRequest): Observable<Category> {
    return this.http.post<Category>(`${API_ROOT}/admin/categories`, request, { headers: this.authHeaders() });
  }

  updateAdminCategory(id: number, request: AdminCategoryRequest): Observable<Category> {
    return this.http.patch<Category>(`${API_ROOT}/admin/categories/${id}`, request, { headers: this.authHeaders() });
  }

  setAdminCategoryActive(id: number, active: boolean): Observable<Category> {
    return this.http.patch<Category>(`${API_ROOT}/admin/categories/${id}/status`, { active }, { headers: this.authHeaders() });
  }

  adminBrands(): Observable<Brand[]> {
    return this.http.get<Brand[]>(`${API_ROOT}/admin/brands`, { headers: this.authHeaders() });
  }

  createAdminBrand(request: AdminBrandRequest): Observable<Brand> {
    return this.http.post<Brand>(`${API_ROOT}/admin/brands`, request, { headers: this.authHeaders() });
  }

  updateAdminBrand(id: number, request: AdminBrandRequest): Observable<Brand> {
    return this.http.patch<Brand>(`${API_ROOT}/admin/brands/${id}`, request, { headers: this.authHeaders() });
  }

  setAdminBrandActive(id: number, active: boolean): Observable<Brand> {
    return this.http.patch<Brand>(`${API_ROOT}/admin/brands/${id}/status`, { active }, { headers: this.authHeaders() });
  }

  deleteAdminBrand(id: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/admin/brands/${id}`, { headers: this.authHeaders() });
  }

  productReviews(productId: number): Observable<PageResponse<ReviewResponse>> {
    return this.http.get<PageResponse<ReviewResponse>>(`${API_ROOT}/products/${productId}/reviews`);
  }

  reviewInsights(productId: number): Observable<ReviewInsightsResponse> {
    return this.http.get<ReviewInsightsResponse>(`${API_ROOT}/products/${productId}/review-insights`);
  }

  submitReview(productId: number, rating: number, title: string, body: string): Observable<ReviewResponse> {
    return this.http.post<ReviewResponse>(`${API_ROOT}/products/${productId}/reviews`, { rating, title, body }, {
      headers: this.authHeaders(),
    });
  }

  markReviewHelpful(productId: number, reviewId: number): Observable<ReviewHelpfulResponse> {
    return this.http.post<ReviewHelpfulResponse>(`${API_ROOT}/products/${productId}/reviews/${reviewId}/helpful`, {}, {
      headers: this.authHeaders(),
    });
  }

  removeReviewHelpful(productId: number, reviewId: number): Observable<ReviewHelpfulResponse> {
    return this.http.delete<ReviewHelpfulResponse>(`${API_ROOT}/products/${productId}/reviews/${reviewId}/helpful`, {
      headers: this.authHeaders(),
    });
  }

  reportReview(productId: number, reviewId: number, reason: string, details: string): Observable<ReviewReportResponse> {
    return this.http.post<ReviewReportResponse>(`${API_ROOT}/products/${productId}/reviews/${reviewId}/reports`, { reason, details }, {
      headers: this.authHeaders(),
    });
  }

  advise(request: {
    query: string;
    budgetAmount: number | null;
    currency: string;
    preferences: string[];
    limit: number;
  }): Observable<AdvisorResponse> {
    return this.http.post<AdvisorResponse>(`${API_ROOT}/ai/advisor/recommendations`, request);
  }

  login(email: string, password: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${API_ROOT}/auth/login`, { email, password });
  }

  register(email: string, password: string, displayName: string, referralCode = ''): Observable<RegistrationResponse> {
    return this.http.post<RegistrationResponse>(`${API_ROOT}/auth/register`, { email, password, displayName, referralCode: referralCode || null });
  }

  requestEmailVerification(email: string): Observable<ActionMessageResponse> {
    return this.http.post<ActionMessageResponse>(`${API_ROOT}/auth/email-verification/request`, { email });
  }

  confirmEmailVerification(token: string): Observable<ActionMessageResponse> {
    return this.http.post<ActionMessageResponse>(`${API_ROOT}/auth/email-verification/confirm`, { token });
  }

  requestPasswordReset(email: string): Observable<ActionMessageResponse> {
    return this.http.post<ActionMessageResponse>(`${API_ROOT}/auth/password-reset/request`, { email });
  }

  completePasswordReset(token: string, newPassword: string): Observable<ActionMessageResponse> {
    return this.http.post<ActionMessageResponse>(`${API_ROOT}/auth/password-reset/confirm`, { token, newPassword });
  }

  currentUser(): Observable<UserResponse> {
    const current = this.session();
    const accessTokenIsFresh = !!current?.accessTokenExpiresAt
      && Date.parse(current.accessTokenExpiresAt) > Date.now() + 30_000;
    const session$ = current?.refreshToken && !accessTokenIsFresh
      ? this.http.post<AuthResponse>(`${API_ROOT}/auth/refresh`, { refreshToken: current.refreshToken }).pipe(
          tap((updated) => {
            this.session.set(updated);
            this.write(SESSION_KEY, updated);
            this.scheduleRefresh(updated);
          }),
        )
      : of(current);
    return session$.pipe(switchMap((active) => this.http.get<UserResponse>(`${API_ROOT}/users/me`, {
      headers: new HttpHeaders({ Authorization: `Bearer ${active?.accessToken ?? ''}` }),
    })));
  }

  profile(): Observable<ProfileResponse> {
    return this.http.get<ProfileResponse>(`${API_ROOT}/users/me/profile`, { headers: this.authHeaders() });
  }

  updateProfile(displayName: string, phone: string, locale: string, shoppingInterests: string[]): Observable<ProfileResponse> {
    return this.http.patch<ProfileResponse>(`${API_ROOT}/users/me/profile`, { displayName, phone, locale, shoppingInterests }, {
      headers: this.authHeaders(),
    });
  }

  recommendations(): Observable<RecommendationResponse> {
    return this.http.get<RecommendationResponse>(`${API_ROOT}/recommendations/for-you`, { headers: this.authHeaders() });
  }

  rewards(): Observable<RewardsResponse> {
    return this.http.get<RewardsResponse>(`${API_ROOT}/rewards`, { headers: this.authHeaders() });
  }

  referralSummary(): Observable<ReferralSummaryResponse> {
    return this.http.get<ReferralSummaryResponse>(`${API_ROOT}/referrals/me`, { headers: this.authHeaders() });
  }

  addresses(): Observable<AddressResponse[]> {
    return this.http.get<AddressResponse[]>(`${API_ROOT}/users/me/addresses`, { headers: this.authHeaders() });
  }

  saveAddress(address: Omit<AddressResponse, 'id'>): Observable<AddressResponse> {
    return this.http.post<AddressResponse>(`${API_ROOT}/users/me/addresses`, address, { headers: this.authHeaders() });
  }

  updateAddress(id: number, address: Omit<AddressResponse, 'id'>): Observable<AddressResponse> {
    return this.http.patch<AddressResponse>(`${API_ROOT}/users/me/addresses/${id}`, address, { headers: this.authHeaders() });
  }

  deleteAddress(id: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/users/me/addresses/${id}`, { headers: this.authHeaders() });
  }

  updateSessionDisplayName(displayName: string): void {
    const current = this.session();
    if (!current) return;
    const updated = { ...current, user: { ...current.user, displayName } };
    this.session.set(updated);
    this.write(SESSION_KEY, updated);
  }

  startSession(session: AuthResponse): void {
    this.session.set(session);
    this.write(SESSION_KEY, session);
    this.setSaved([]);
    this.wishlistProducts.set([]);
    this.loadCart();
    this.loadWishlist();
    this.scheduleRefresh(session);
  }

  endSession(): void {
    const currentSession = this.session();
    const refreshToken = currentSession?.refreshToken;
    if (refreshToken) {
      const headers = currentSession?.accessTokenExpiresAt && Date.parse(currentSession.accessTokenExpiresAt) > Date.now()
        ? new HttpHeaders({ Authorization: `Bearer ${currentSession.accessToken}` })
        : undefined;
      this.http.post<void>(`${API_ROOT}/auth/logout`, { refreshToken }, { headers }).subscribe({ error: () => {} });
    }
    if (this.refreshTimer) clearTimeout(this.refreshTimer);
    this.refreshTimer = null;
    this.session.set(null);
    this.cartMessage.set('');
    this.setCart([]);
    this.wishlistMessage.set('');
    this.setSaved([]);
    this.wishlistProducts.set([]);
    try { sessionStorage.removeItem(SESSION_KEY); } catch { /* Browser storage can be unavailable. */ }
  }

  private scheduleRefresh(session: AuthResponse | null): void {
    if (this.refreshTimer) clearTimeout(this.refreshTimer);
    this.refreshTimer = null;
    if (!session?.refreshToken || !session.accessTokenExpiresAt) return;
    const delay = Math.max(5_000, Date.parse(session.accessTokenExpiresAt) - Date.now() - 60_000);
    this.refreshTimer = setTimeout(() => {
      this.http.post<AuthResponse>(`${API_ROOT}/auth/refresh`, { refreshToken: session.refreshToken }).subscribe({
        next: (updated) => this.startSession(updated),
        error: () => this.endSession(),
      });
    }, delay);
  }

  loadWishlist(): void {
    if (!this.session()) return;
    this.http.get<Product[]>(`${API_ROOT}/wishlist`, { headers: this.authHeaders() }).subscribe({
      next: (items) => {
        this.wishlistProducts.set(items);
        this.setSaved(items.map((item) => item.slug));
        this.wishlistMessage.set('');
      },
      error: () => this.wishlistMessage.set('Your saved list could not be loaded. Sign in again to refresh it.'),
    });
  }

  refreshCartFromServer(): void {
    if (!this.session()) return;
    this.http.get<CartApiResponse>(`${API_ROOT}/cart`, { headers: this.authHeaders() }).subscribe({
      next: response => this.applyCartResponse(response),
      error: () => this.cartMessage.set('Your cart could not be refreshed.')
    });
  }

  loadCart(): void {
    if (!this.session()) return;
    const guestLines = this.cart().filter((line) => line.itemId === undefined && !line.product.demoRecord);
    this.http.get<CartApiResponse>(`${API_ROOT}/cart`, { headers: this.authHeaders() }).subscribe({
      next: (response) => {
        if (guestLines.length) this.syncGuestLines(guestLines, 0);
        else this.applyCartResponse(response);
      },
      error: () => this.cartMessage.set('Your account bag could not be loaded. Sign in again to refresh it.'),
    });
  }

  addToCart(product: Product): void {
    if (this.cartBusySlugs().length || (!product.inStock && !product.demoRecord)) return;
    this.cartErrorSlug.set('');
    if (product.demoRecord) {
      const lines = [...this.cart()];
      const existing = lines.find((line) => line.product.slug === product.slug);
      if (existing) existing.quantity += 1;
      else lines.push({ product, quantity: 1 });
      this.setCart(lines);
      this.cartMessage.set('');
      return;
    }
    if (this.session()) {
      this.runCartRequest(product.slug, this.http.post<CartApiResponse>(`${API_ROOT}/cart/items`, { productId: product.id, quantity: 1 }, {
        headers: this.authHeaders(),
      }), 'NOVA could not add that quantity to your account bag. Check availability and try again.');
      return;
    }
    const lines = [...this.cart()];
    const existing = lines.find((line) => line.product.slug === product.slug);
    if (existing) existing.quantity += 1;
    else lines.push({ product, quantity: 1 });
    this.setCart(lines);
  }

  changeQuantity(slug: string, delta: number): void {
    if (this.cartBusySlugs().length) return;
    const current = this.cart().find((line) => line.product.slug === slug);
    if (!current) return;
    if (this.session() && current.itemId !== undefined) {
      const quantity = current.quantity + delta;
      const request = quantity < 1
        ? this.http.delete<CartApiResponse>(`${API_ROOT}/cart/items/${current.itemId}`, { headers: this.authHeaders() })
        : this.http.patch<CartApiResponse>(`${API_ROOT}/cart/items/${current.itemId}`, { quantity }, { headers: this.authHeaders() });
      this.runCartRequest(slug, request, 'NOVA could not update that quantity. Check availability and try again.');
      return;
    }
    this.setCart(this.cart()
      .map((line) => line.product.slug === slug ? { ...line, quantity: line.quantity + delta } : line)
      .filter((line) => line.quantity > 0));
  }

  removeFromCart(slug: string): void {
    if (this.cartBusySlugs().length) return;
    const current = this.cart().find((line) => line.product.slug === slug);
    if (this.session() && current?.itemId !== undefined) {
      this.runCartRequest(slug, this.http.delete<CartApiResponse>(`${API_ROOT}/cart/items/${current.itemId}`, { headers: this.authHeaders() }),
        'NOVA could not remove that item.');
      return;
    }
    this.setCart(this.cart().filter((line) => line.product.slug !== slug));
  }

  private runCartRequest(slug: string, request: Observable<CartApiResponse>, errorMessage: string): void {
    this.cartBusySlugs.update((items) => [...items, slug]);
    this.cartErrorSlug.set('');
    this.cartMessage.set('');
    request.pipe(finalize(() => this.cartBusySlugs.update((items) => items.filter((item) => item !== slug)))).subscribe({
      next: (response) => { this.cartErrorSlug.set(''); this.cartMessage.set(''); this.applyCartResponse(response); },
      error: () => { this.cartErrorSlug.set(slug); this.cartMessage.set(errorMessage); },
    });
  }

  placeOrder(address: ShippingAddress): Observable<OrderResponse> {
    const key = globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`;
    return this.http.post<OrderResponse>(`${API_ROOT}/orders`, { shippingAddress: address }, {
      headers: this.authHeaders({ 'Idempotency-Key': key }),
    });
  }

  orders(): Observable<OrderResponse[]> {
    return this.http.get<OrderResponse[]>(`${API_ROOT}/orders`, { headers: this.authHeaders() });
  }

  orderReceipt(orderId: number): Observable<OrderReceiptResponse> {
    return this.http.get<OrderReceiptResponse>(`${API_ROOT}/orders/${orderId}/receipt`, { headers: this.authHeaders() });
  }

  cancelOrder(orderId: number): Observable<OrderResponse> {
    return this.http.post<OrderResponse>(`${API_ROOT}/orders/${orderId}/cancel`, {}, { headers: this.authHeaders() });
  }

  askOrderSupport(orderId: number, question: string): Observable<OrderSupportResponse> {
    return this.http.post<OrderSupportResponse>(`${API_ROOT}/orders/${orderId}/support`, { question }, {
      headers: this.authHeaders(),
    });
  }

  comparisonVerdict(productIds: number[], priorities: string): Observable<ComparisonVerdictResponse> {
    return this.http.post<ComparisonVerdictResponse>(`${API_ROOT}/comparison/verdict`, { productIds, priorities });
  }

  createComparisonShare(productIds: number[], expiresInDays = 30): Observable<ComparisonShareCreatedResponse> {
    return this.http.post<ComparisonShareCreatedResponse>(`${API_ROOT}/comparison/shares`, { productIds, expiresInDays }, {
      headers: this.authHeaders(),
    });
  }

  comparisonShares(): Observable<ComparisonShareLinkSummary[]> {
    return this.http.get<ComparisonShareLinkSummary[]>(`${API_ROOT}/comparison/shares`, { headers: this.authHeaders() });
  }

  comparisonShare(token: string): Observable<ComparisonSharedResponse> {
    return this.http.get<ComparisonSharedResponse>(`${API_ROOT}/comparison/shares/${encodeURIComponent(token)}`);
  }

  revokeComparisonShare(id: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/comparison/shares/${id}`, { headers: this.authHeaders() });
  }

  setCompareSlugs(slugs: string[]): void {
    this.setCompare([...new Set(slugs)].slice(0, 4));
  }

  budgets(): Observable<BudgetResponse[]> {
    return this.http.get<BudgetResponse[]>(`${API_ROOT}/budgets`, { headers: this.authHeaders() });
  }

  budgetSuggestions(id: number): Observable<BudgetSuggestionResponse> {
    return this.http.get<BudgetSuggestionResponse>(`${API_ROOT}/budgets/${id}/suggestions`, { headers: this.authHeaders() });
  }

  createBudget(name: string, amount: number, currency: string, priorities: string): Observable<BudgetResponse> {
    return this.http.post<BudgetResponse>(`${API_ROOT}/budgets`, { name, amount, currency, priorities }, {
      headers: this.authHeaders(),
    });
  }

  updateBudget(id: number, name: string, amount: number, priorities: string): Observable<BudgetResponse> {
    return this.http.patch<BudgetResponse>(`${API_ROOT}/budgets/${id}`, { name, amount, priorities }, {
      headers: this.authHeaders(),
    });
  }

  deleteBudget(id: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/budgets/${id}`, { headers: this.authHeaders() });
  }

  addBudgetItem(budgetId: number, productId: number, quantity: number): Observable<BudgetResponse> {
    return this.http.post<BudgetResponse>(`${API_ROOT}/budgets/${budgetId}/items`, { productId, quantity }, {
      headers: this.authHeaders(),
    });
  }

  removeBudgetItem(budgetId: number, itemId: number): Observable<BudgetResponse> {
    return this.http.delete<BudgetResponse>(`${API_ROOT}/budgets/${budgetId}/items/${itemId}`, {
      headers: this.authHeaders(),
    });
  }

  priceHistory(productId: number): Observable<PriceHistoryResponse[]> {
    return this.http.get<PriceHistoryResponse[]>(`${API_ROOT}/products/${productId}/price-history`);
  }

  priceAlerts(): Observable<PriceAlertResponse[]> {
    return this.http.get<PriceAlertResponse[]>(`${API_ROOT}/price-alerts`, { headers: this.authHeaders() });
  }

  createPriceAlert(productId: number, targetPrice: number, currency: string): Observable<PriceAlertResponse> {
    return this.http.post<PriceAlertResponse>(`${API_ROOT}/price-alerts`, { productId, targetPrice, currency }, {
      headers: this.authHeaders(),
    });
  }

  updatePriceAlert(id: number, active: boolean): Observable<PriceAlertResponse> {
    return this.http.patch<PriceAlertResponse>(`${API_ROOT}/price-alerts/${id}`, { active }, {
      headers: this.authHeaders(),
    });
  }

  deletePriceAlert(id: number): Observable<void> {
    return this.http.delete<void>(`${API_ROOT}/price-alerts/${id}`, { headers: this.authHeaders() });
  }

  notifications(): Observable<NotificationResponse[]> {
    return this.http.get<NotificationResponse[]>(`${API_ROOT}/notifications`, { headers: this.authHeaders() });
  }

  readNotification(id: number): Observable<NotificationResponse> {
    return this.http.patch<NotificationResponse>(`${API_ROOT}/notifications/${id}/read`, {}, {
      headers: this.authHeaders(),
    });
  }

  readAllNotifications(): Observable<{ updated: number }> {
    return this.http.patch<{ updated: number }>(`${API_ROOT}/notifications/read-all`, {}, {
      headers: this.authHeaders(),
    });
  }

  adminPendingReviews(): Observable<PageResponse<ReviewResponse>> {
    return this.http.get<PageResponse<ReviewResponse>>(`${API_ROOT}/admin/reviews/pending`, {
      headers: this.authHeaders(),
    });
  }

  adminProducts(): Observable<AdminProduct[]> {
    return this.http.get<AdminProduct[]>(`${API_ROOT}/admin/products`, { headers: this.authHeaders() });
  }

  adminOrders(): Observable<AdminOrderResponse[]> {
    return this.http.get<AdminOrderResponse[]>(`${API_ROOT}/admin/orders`, { headers: this.authHeaders() });
  }

  adminUsers(): Observable<AdminUserResponse[]> {
    return this.http.get<AdminUserResponse[]>(`${API_ROOT}/admin/users`, { headers: this.authHeaders() });
  }

  updateAdminUserStatus(id: number, status: 'ACTIVE' | 'SUSPENDED'): Observable<AdminUserResponse> {
    return this.http.patch<AdminUserResponse>(`${API_ROOT}/admin/users/${id}/status`, { status }, {
      headers: this.authHeaders(),
    });
  }

  updateAdminUserRole(id: number, admin: boolean): Observable<AdminUserResponse> {
    return this.http.patch<AdminUserResponse>(`${API_ROOT}/admin/users/${id}/role`, { admin }, {
      headers: this.authHeaders(),
    });
  }

  updateAdminOrderStatus(id: number, status: 'CONFIRMED' | 'FULFILLED' | 'CANCELLED'): Observable<AdminOrderResponse> {
    return this.http.patch<AdminOrderResponse>(`${API_ROOT}/admin/orders/${id}/status`, { status }, {
      headers: this.authHeaders(),
    });
  }

  createAdminProduct(request: AdminProductRequest): Observable<AdminProduct> {
    return this.http.post<AdminProduct>(`${API_ROOT}/admin/products`, request, { headers: this.authHeaders() });
  }

  updateAdminProduct(id: number, request: AdminProductRequest): Observable<AdminProduct> {
    return this.http.patch<AdminProduct>(`${API_ROOT}/admin/products/${id}`, request, { headers: this.authHeaders() });
  }

  setAdminProductActive(id: number, active: boolean): Observable<AdminProduct> {
    return this.http.patch<AdminProduct>(`${API_ROOT}/admin/products/${id}/status`, { active }, { headers: this.authHeaders() });
  }

  uploadAdminProductImage(id: number, file: File, altText: string,
                          sourceType: Exclude<Product['imageSourceType'], 'PLACEHOLDER'>,
                          sourceReference: string, rightsConfirmed: boolean): Observable<AdminProduct> {
    const form = new FormData();
    form.append('file', file);
    form.append('altText', altText);
    form.append('sourceType', sourceType);
    form.append('sourceReference', sourceReference);
    form.append('rightsConfirmed', String(rightsConfirmed));
    return this.http.post<AdminProduct>(`${API_ROOT}/admin/products/${id}/image`, form, { headers: this.authHeaders() });
  }

  setAdminProductImageVisible(id: number, visible: boolean): Observable<AdminProduct> {
    return this.http.patch<AdminProduct>(`${API_ROOT}/admin/products/${id}/image/status`, { visible }, {
      headers: this.authHeaders(),
    });
  }

  moderateAdminProductImage(id: number, moderationStatus: 'APPROVED' | 'REJECTED'): Observable<AdminProduct> {
    return this.http.patch<AdminProduct>(`${API_ROOT}/admin/products/${id}/image/moderation`, { moderationStatus }, {
      headers: this.authHeaders(),
    });
  }

  deleteAdminProductImage(id: number): Observable<AdminProduct> {
    return this.http.delete<AdminProduct>(`${API_ROOT}/admin/products/${id}/image`, {
      headers: this.authHeaders(),
    });
  }

  moderateReview(id: number, decision: 'APPROVED' | 'REJECTED'): Observable<ReviewResponse> {
    return this.http.post<ReviewResponse>(`${API_ROOT}/admin/reviews/${id}/${decision}`, {}, {
      headers: this.authHeaders(),
    });
  }

  adminPendingReviewReports(): Observable<PageResponse<ReviewReportResponse>> {
    return this.http.get<PageResponse<ReviewReportResponse>>(`${API_ROOT}/admin/review-reports/pending`, {
      headers: this.authHeaders(),
    });
  }

  adminPendingSocialReports(): Observable<SocialMessageReportAdmin[]> {
    return this.http.get<SocialMessageReportAdmin[]>(`${API_ROOT}/admin/social/message-reports`, { headers: this.authHeaders() });
  }

  moderateSocialReport(id: number, decision: 'DISMISS' | 'REMOVE_MESSAGE'): Observable<SocialMessageReportAdmin> {
    return this.http.post<SocialMessageReportAdmin>(`${API_ROOT}/admin/social/message-reports/${id}/${decision}`, {}, {
      headers: this.authHeaders(),
    });
  }

  moderateReviewReport(id: number, decision: 'DISMISS' | 'REMOVE_REVIEW'): Observable<ReviewReportResponse> {
    return this.http.post<ReviewReportResponse>(`${API_ROOT}/admin/review-reports/${id}/${decision}`, {}, {
      headers: this.authHeaders(),
    });
  }

  recordPriceObservation(productId: number, price: number, currency: string, source: string): Observable<PriceHistoryResponse> {
    return this.http.post<PriceHistoryResponse>(`${API_ROOT}/admin/products/${productId}/price-observations`, {
      price, currency, source,
    }, { headers: this.authHeaders() });
  }

  private syncGuestLines(lines: CartLine[], index: number): void {
    const line = lines[index];
    if (!line) return;
    this.http.post<CartApiResponse>(`${API_ROOT}/cart/items`, {
      productId: line.product.id,
      quantity: Math.min(line.quantity, 50),
    }, { headers: this.authHeaders() }).subscribe({
      next: (response) => {
        if (index + 1 < lines.length) this.syncGuestLines(lines, index + 1);
        else { this.cartMessage.set(''); this.applyCartResponse(response); }
      },
      error: () => this.cartMessage.set('Some guest bag items could not be moved to your account bag. Check availability and try again.'),
    });
  }

  private applyCartResponse(response: CartApiResponse): void {
    const previewLines = this.cart().filter((line) => line.product.demoRecord);
    this.setCart([
      ...response.items.map((item) => ({ itemId: item.itemId, product: item.product, quantity: item.quantity })),
      ...previewLines,
    ]);
  }

  private authHeaders(extra: Record<string, string> = {}): HttpHeaders {
    const token = this.session()?.accessToken ?? '';
    return new HttpHeaders({ Authorization: `Bearer ${token}`, ...extra });
  }

  toggleSaved(product: Product): void {
    const slug = product.slug;
    if (product.demoRecord) {
      this.setSaved(this.saved().includes(slug)
        ? this.saved().filter((value) => value !== slug)
        : [...this.saved(), slug]);
      return;
    }
    if (this.session()) {
      const request = this.saved().includes(slug)
        ? this.http.delete<void>(`${API_ROOT}/wishlist/${product.id}`, { headers: this.authHeaders() })
        : this.http.put<void>(`${API_ROOT}/wishlist/${product.id}`, {}, { headers: this.authHeaders() });
      request.subscribe({
        next: () => this.loadWishlist(),
        error: () => this.wishlistMessage.set('NOVA could not update your saved list.'),
      });
      return;
    }
    this.setSaved(this.saved().includes(slug)
      ? this.saved().filter((value) => value !== slug)
      : [...this.saved(), slug]);
  }

  toggleCompare(slug: string): void {
    const current = this.compare();
    if (current.includes(slug)) this.setCompare(current.filter((value) => value !== slug));
    else if (current.length < 4) this.setCompare([...current, slug]);
  }

  private setCart(value: CartLine[]): void {
    this.cart.set(value);
    this.write(CART_KEY, value);
  }

  private setSaved(value: string[]): void {
    this.saved.set(value);
    this.write(SAVED_KEY, value);
  }

  private setCompare(value: string[]): void {
    this.compare.set(value);
    this.write(COMPARE_KEY, value);
  }

  private read<T>(key: string, fallback: T): T {
    try {
      const raw = key === SESSION_KEY ? sessionStorage.getItem(key) : localStorage.getItem(key);
      return raw ? JSON.parse(raw) as T : fallback;
    } catch {
      return fallback;
    }
  }

  private write(key: string, value: unknown): void {
    try {
      const storage = key === SESSION_KEY ? sessionStorage : localStorage;
      storage.setItem(key, JSON.stringify(value));
    } catch {
      // Keep the current in-memory session usable if browser storage is unavailable.
    }
  }
}
