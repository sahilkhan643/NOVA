import { ImageFallbackDirective } from './image-fallback.directive';
import { CommonModule } from '@angular/common';
import { Component, EventEmitter, OnDestroy, OnInit, Output, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { catchError, filter, finalize, forkJoin, of, Subscription } from 'rxjs';
import { AddressResponse, Brand, Category, NotificationResponse, OrderResponse, OrderSupportResponse, PriceAlertResponse, Product, ProfileResponse, RecommendationResponse, ReferralSummaryResponse, RewardsResponse } from './product.model';
import { NovaApiService } from './nova-api.service';
import { mediaAssetUrl } from './media-url';

type AccountSection = 'overview' | 'profile' | 'orders' | 'reorder' | 'wishlist' | 'recently-viewed' | 'brands' | 'wallet' | 'payments' | 'coupons' | 'rewards' | 'membership' | 'referral' | 'beauty-profile' | 'recommendations' | 'analytics' | 'savings' | 'price-alerts' | 'addresses' | 'returns' | 'notifications' | 'support' | 'security' | 'settings';
type AccountNavItem = { section: AccountSection; label: string; icon: string };
type AddressDraft = Omit<AddressResponse, 'id'>;
type BeautyPreferences = { skinType: string; skinConcerns: string; hairType: string; budgetRange: string; ingredientPreferences: string };

const EMPTY_ADDRESS: AddressDraft = {
  recipientName: '', line1: '', line2: null, city: '', region: '', postalCode: '', country: 'IN', isDefault: false,
};
const EMPTY_BEAUTY_PROFILE: BeautyPreferences = {
  skinType: '', skinConcerns: '', hairType: '', budgetRange: '', ingredientPreferences: '',
};

@Component({
  selector: 'nova-account-dashboard',
  standalone: true,
  imports: [ImageFallbackDirective, CommonModule, FormsModule, RouterLink],
  templateUrl: './account-dashboard.component.html',
  styleUrl: './account-dashboard.component.css',
})
export class AccountDashboardComponent implements OnInit, OnDestroy {
  readonly api = inject(NovaApiService);
  mediaUrl(value: string | null | undefined): string { return mediaAssetUrl(value); }
  private readonly router = inject(Router);
  private routeSubscription?: Subscription;
  private trackingTimer: number | null = null;
  @Output() readonly brandSelected = new EventEmitter<string>();
  @Output() readonly browseRequested = new EventEmitter<void>();

  readonly section = signal<AccountSection>('overview');
  readonly trackingView = signal(false);
  readonly selectedOrderId = signal<number | null>(null);
  readonly profile = signal<ProfileResponse | null>(null);
  readonly addresses = signal<AddressResponse[]>([]);
  readonly orders = signal<OrderResponse[]>([]);
  readonly rewards = signal<RewardsResponse | null>(null);
  readonly referrals = signal<ReferralSummaryResponse | null>(null);
  readonly notifications = signal<NotificationResponse[]>([]);
  readonly recommendations = signal<RecommendationResponse | null>(null);
  readonly categories = signal<Category[]>([]);
  readonly catalogueProducts = signal<Product[]>([]);
  readonly priceAlerts = signal<PriceAlertResponse[]>([]);
  readonly brands = signal<Brand[]>([]);
  readonly recentlyViewed = signal<Product[]>([]);
  readonly favoriteBrandSlugs = signal<string[]>([]);
  readonly beautyPreferences = signal<BeautyPreferences>({ ...EMPTY_BEAUTY_PROFILE });
  readonly loading = signal(true);
  readonly loadError = signal('');
  readonly notice = signal('');
  readonly profileBusy = signal(false);
  readonly profileName = signal('');
  readonly profilePhone = signal('');
  readonly profileLocale = signal('en-IN');
  readonly profileInterests = signal<string[]>([]);
  readonly addressDraft = signal<AddressDraft>({ ...EMPTY_ADDRESS });
  readonly addressBusy = signal(false);
  readonly editingAddressId = signal<number | null>(null);
  readonly orderFilter = signal<'ALL' | 'ACTIVE' | 'FULFILLED' | 'CANCELLED'>('ALL');
  readonly orderSearch = signal('');
  readonly orderFromDate = signal('');
  readonly orderToDate = signal('');
  readonly orderPage = signal(1);
  readonly cancelOrderId = signal<number | null>(null);
  readonly orderBusy = signal<number | null>(null);
  readonly orderMessage = signal('');
  readonly receiptBusy = signal<number | null>(null);
  readonly unreadBusy = signal(false);
  readonly alertBusyId = signal<number | null>(null);
  readonly alertError = signal('');
  readonly supportOrderId = signal<number | null>(null);
  readonly supportQuestion = signal('');
  readonly supportBusy = signal(false);
  readonly supportError = signal('');
  readonly supportResponse = signal<OrderSupportResponse | null>(null);
  readonly searchOrders = computed(() => {
    const q = this.orderSearch().trim().toLowerCase();
    return this.orders().filter((order) => {
      const status = this.orderFilter();
      const statusMatch = status === 'ALL' || (status === 'ACTIVE' ? ['PLACED', 'CONFIRMED'].includes(order.status) : order.status === status);
      const searchMatch = !q || order.orderNumber.toLowerCase().includes(q) || order.items.some((item) => item.name.toLowerCase().includes(q));
      const orderDate = order.createdAt.slice(0, 10);
      const dateMatch = (!this.orderFromDate() || orderDate >= this.orderFromDate()) && (!this.orderToDate() || orderDate <= this.orderToDate());
      return statusMatch && searchMatch && dateMatch;
    });
  });
  readonly visibleOrders = computed(() => this.searchOrders().slice((this.orderPage() - 1) * 6, this.orderPage() * 6));
  readonly orderPageCount = computed(() => Math.max(1, Math.ceil(this.searchOrders().length / 6)));
  readonly selectedOrder = computed(() => this.orders().find((order) => order.id === this.selectedOrderId()) ?? null);
  readonly activeOrder = computed(() => this.orders().find((order) => order.status === 'PLACED' || order.status === 'CONFIRMED') ?? null);
  readonly unreadCount = computed(() => this.notifications().filter((item) => !item.readAt).length);
  readonly totalSpent = computed(() => this.orders().filter((order) => order.status !== 'CANCELLED').reduce((sum, order) => sum + Number(order.total), 0));
  readonly averageOrderValue = computed(() => this.orders().length ? this.totalSpent() / this.orders().length : 0);
  readonly profileCompletion = computed(() => {
    const session = this.api.session();
    const profile = this.profile();
    const checks = [
      !!session?.user.displayName?.trim(),
      !!session?.user.emailVerified,
      !!profile?.phone?.trim(),
      !!profile?.shoppingInterests?.length,
      this.addresses().some((address) => address.isDefault),
    ];
    return Math.round((checks.filter(Boolean).length / checks.length) * 100);
  });
  readonly monthlySpending = computed(() => {
    const now = new Date();
    const rows = Array.from({ length: 6 }, (_, index) => {
      const date = new Date(now.getFullYear(), now.getMonth() - (5 - index), 1);
      const total = this.orders().filter((order) => {
        const orderDate = new Date(order.createdAt);
        return orderDate.getFullYear() === date.getFullYear() && orderDate.getMonth() === date.getMonth() && order.status !== 'CANCELLED';
      }).reduce((sum, order) => sum + Number(order.total), 0);
      return { label: date.toLocaleDateString('en-IN', { month: 'short' }), total };
    });
    const max = Math.max(1, ...rows.map((row) => row.total));
    return rows.map((row) => ({ ...row, height: row.total ? Math.max(10, Math.round((row.total / max) * 100)) : 4 }));
  });
  readonly recentOrders = computed(() => this.orders().slice(0, 3));
  readonly buyAgainProducts = computed(() => {
    const ids = new Set(this.orders().flatMap((order) => order.items.map((item) => item.productId).filter((id): id is number => id !== null)));
    return this.catalogueProducts().filter((product) => ids.has(product.id) && product.inStock).slice(0, 8);
  });
  readonly fullName = computed(() => this.api.session()?.user.displayName ?? 'NOVA shopper');
  readonly title = computed(() => this.sectionTitles[this.section()]);
  emailAddress(): string { return this.api.session()?.user?.email ?? ''; }
  emailVerified(): boolean { return this.api.session()?.user?.emailVerified ?? false; }
  readonly availableIntegrations: Record<string, { title: string; detail: string; needs: string }> = {
    wallet: { title: 'Wallet', detail: 'NOVA does not store or display a wallet balance in this local build.', needs: 'A wallet ledger and payment-provider integration are required before balances or top-ups can appear.' },
    payments: { title: 'Payment methods', detail: 'No payment provider is connected, and NOVA does not process payments in this demo.', needs: 'A provider tokenization integration is required. Raw card numbers, CVV and UPI PINs will never be stored here.' },
    coupons: { title: 'Coupons & offers', detail: 'There are no coupon records available for this account yet.', needs: 'A coupon campaign service and backend eligibility checks are required before offers can be applied.' },
    membership: { title: 'Membership', detail: 'No paid or loyalty membership plan is active for this account.', needs: 'Membership plans and entitlement rules must be configured before NOVA can show or sell a plan.' },
    returns: { title: 'Returns & refunds', detail: 'This local order flow does not have a returns or refund service.', needs: 'Return eligibility, refund approvals and provider settlement must be integrated before requests can be submitted.' },
    savings: { title: 'Savings dashboard', detail: 'Order records do not include verified discount or savings amounts.', needs: 'The order and promotion services must record applied discounts before savings can be calculated.' },
    settings: { title: 'Account settings', detail: 'Profile language and shopping interests are available in Profile. Display mode is controlled from the storefront header.', needs: 'Email, notification and privacy preferences need dedicated backend settings before they can sync across devices.' },
  };
  readonly sectionTitles: Record<AccountSection, string> = {
    overview: 'Account overview', profile: 'Personal profile', orders: 'My orders', reorder: 'Buy again', wishlist: 'Wishlist', 'recently-viewed': 'Recently viewed', brands: 'Favourite brands', wallet: 'My wallet', payments: 'Payment methods', coupons: 'Coupons & offers', rewards: 'Rewards & loyalty', membership: 'Membership', referral: 'Refer & earn', 'beauty-profile': 'AI beauty profile', recommendations: 'For you', analytics: 'Spending analytics', savings: 'Savings dashboard', 'price-alerts': 'Price drop alerts', addresses: 'Saved addresses', returns: 'Returns & refunds', notifications: 'Notifications', support: 'Help & support', security: 'Privacy & security', settings: 'Account settings',
  };
  readonly navGroups: Array<{ label: string; items: AccountNavItem[] }> = [
    { label: 'Shopping', items: [
      { section: 'overview', label: 'Account overview', icon: '⌂' }, { section: 'orders', label: 'My orders', icon: '▤' }, { section: 'reorder', label: 'Buy again', icon: '↻' }, { section: 'wishlist', label: 'Wishlist', icon: '♡' }, { section: 'recently-viewed', label: 'Recently viewed', icon: '◷' }, { section: 'brands', label: 'Favourite brands', icon: '✦' },
    ] },
    { label: 'Payments & benefits', items: [
      { section: 'wallet', label: 'My wallet', icon: '◉' }, { section: 'payments', label: 'Payment methods', icon: '▰' }, { section: 'coupons', label: 'Coupons & offers', icon: '％' }, { section: 'rewards', label: 'Rewards & loyalty', icon: '★' }, { section: 'membership', label: 'Membership', icon: '♢' }, { section: 'referral', label: 'Refer & earn', icon: '↗' },
    ] },
    { label: 'Personalisation', items: [
      { section: 'beauty-profile', label: 'AI beauty profile', icon: '✧' }, { section: 'recommendations', label: 'Recommendations', icon: '✦' }, { section: 'analytics', label: 'Spending analytics', icon: '▥' }, { section: 'savings', label: 'Savings dashboard', icon: '₹' }, { section: 'price-alerts', label: 'Price drop alerts', icon: '⌁' },
    ] },
    { label: 'Account management', items: [
      { section: 'addresses', label: 'Saved addresses', icon: '⌖' }, { section: 'returns', label: 'Returns & refunds', icon: '↩' }, { section: 'notifications', label: 'Notifications', icon: '♧' }, { section: 'support', label: 'Help & support', icon: '?' }, { section: 'security', label: 'Privacy & security', icon: '▣' }, { section: 'settings', label: 'Account settings', icon: '⚙' },
    ] },
  ];

  readonly profileNavItem: AccountNavItem = { section: 'profile', label: 'Personal profile', icon: '◎' };

  ngOnInit(): void {
    this.syncSectionFromRoute();
    this.routeSubscription = this.router.events.pipe(filter((event) => event instanceof NavigationEnd)).subscribe(() => this.syncSectionFromRoute());
    this.loadAccountData();
  }

  ngOnDestroy(): void {
    this.routeSubscription?.unsubscribe();
    if (this.trackingTimer !== null) window.clearInterval(this.trackingTimer);
  }

  private syncSectionFromRoute(): void {
    const path = this.router.url.split('?')[0].replace(/\/+$/, '') || '/account';
    const parts = path.split('/').filter(Boolean);
    const section = (parts[1] || 'overview') as AccountSection | 'track';
    this.trackingView.set(section === 'track');
    const resolved = section === 'track' ? 'orders' : (this.sectionTitles[section as AccountSection] ? section as AccountSection : 'overview');
    this.section.set(resolved);
    const idIndex = 2;
    const id = parts.length > idIndex ? Number(parts[idIndex]) : null;
    this.selectedOrderId.set(id && Number.isFinite(id) ? id : null);
    this.syncTrackingPolling();
  }

  private syncTrackingPolling(): void {
    if (typeof window === 'undefined') return;
    if (this.trackingView() && this.selectedOrderId() !== null) {
      if (this.trackingTimer === null) this.trackingTimer = window.setInterval(() => this.refreshTrackedOrder(), 15_000);
    } else if (this.trackingTimer !== null) {
      window.clearInterval(this.trackingTimer);
      this.trackingTimer = null;
    }
  }

  private refreshTrackedOrder(): void {
    if (!this.trackingView() || this.selectedOrderId() === null) return;
    this.api.orders().subscribe({
      next: (orders) => this.orders.set(orders),
      error: () => this.notice.set('Order updates could not be refreshed. The last recorded status is still shown.'),
    });
  }

  private loadAccountData(): void {
    const userId = this.api.session()?.user.id;
    if (!userId) return;
    this.loading.set(true);
    this.loadError.set('');
    this.api.loadWishlist();
    this.loadLocalAccountPreferences(userId);
    forkJoin({
      profile: this.api.profile().pipe(catchError(() => of(null))),
      addresses: this.api.addresses().pipe(catchError(() => of([] as AddressResponse[]))),
      orders: this.api.orders().pipe(catchError(() => of([] as OrderResponse[]))),
      rewards: this.api.rewards().pipe(catchError(() => of(null))),
      referrals: this.api.referralSummary().pipe(catchError(() => of(null))),
      notifications: this.api.notifications().pipe(catchError(() => of([] as NotificationResponse[]))),
      recommendations: this.api.recommendations().pipe(catchError(() => of(null))),
      categories: this.api.categories().pipe(catchError(() => of([] as Category[]))),
      catalogue: this.api.products().pipe(catchError(() => of(null))),
      priceAlerts: this.api.priceAlerts().pipe(catchError(() => of([] as PriceAlertResponse[]))),
      brands: this.api.brands().pipe(catchError(() => of([] as Brand[]))),
    }).pipe(finalize(() => this.loading.set(false))).subscribe((data) => {
      this.profile.set(data.profile);
      this.addresses.set(data.addresses);
      this.orders.set(data.orders);
      this.rewards.set(data.rewards);
      this.referrals.set(data.referrals);
      this.notifications.set(data.notifications);
      this.recommendations.set(data.recommendations);
      this.categories.set(data.categories);
      this.catalogueProducts.set(data.catalogue?.content ?? []);
      this.priceAlerts.set(data.priceAlerts);
      this.brands.set(data.brands);
      if (data.profile) {
        this.profileName.set(data.profile.displayName);
        this.profilePhone.set(data.profile.phone ?? '');
        this.profileLocale.set(data.profile.locale);
        this.profileInterests.set(data.profile.shoppingInterests ?? []);
      }
      if (this.supportOrderId() === null && data.orders.length) this.supportOrderId.set(data.orders[0].id);
    });
  }

  private loadLocalAccountPreferences(userId: number): void {
    try {
      const favorites = JSON.parse(localStorage.getItem(`nova.account.favorite-brands.v1.${userId}`) ?? '[]');
      this.favoriteBrandSlugs.set(Array.isArray(favorites) ? favorites.filter((value): value is string => typeof value === 'string') : []);
      const viewed = JSON.parse(localStorage.getItem(`nova.account.recently-viewed.v1.${userId}`) ?? '[]');
      this.recentlyViewed.set(Array.isArray(viewed) ? viewed.filter((value): value is Product => !!value && typeof value.slug === 'string').slice(0, 12) : []);
      const beauty = JSON.parse(localStorage.getItem(`nova.account.beauty-profile.v1.${userId}`) ?? 'null');
      if (beauty && typeof beauty === 'object') this.beautyPreferences.set({ ...EMPTY_BEAUTY_PROFILE, ...beauty });
    } catch {
      this.favoriteBrandSlugs.set([]);
      this.recentlyViewed.set([]);
      this.beautyPreferences.set({ ...EMPTY_BEAUTY_PROFILE });
    }
  }

  isActive(item: AccountNavItem): boolean { return this.section() === item.section; }
  routeFor(section: AccountSection): string { return section === 'overview' ? '/account' : `/account/${section}`; }
  itemCount(section: AccountSection): number | null {
    if (section === 'orders') return this.orders().length || null;
    if (section === 'wishlist') return this.api.wishlistProducts().length || null;
    if (section === 'notifications') return this.unreadCount() || null;
    return null;
  }

  goHome(): void { void this.router.navigateByUrl('/'); }
  goToOrders(): void { void this.router.navigateByUrl('/account/orders'); }
  setOrderPage(page: number): void { this.orderPage.set(Math.max(1, Math.min(this.orderPageCount(), page))); }
  goToProfile(): void { void this.router.navigateByUrl('/account/profile'); }
  firstName(): string { return this.fullName().trim().split(/\s+/)[0] || 'shopper'; }
  latestOrderNote(order: OrderResponse): string { return order.statusHistory.at(-1)?.note ?? 'Your order was placed.'; }
  orderItemSummary(order: OrderResponse): string { return order.items.slice(0, 2).map((item) => item.name).join(', '); }
  logout(): void { this.api.endSession(); void this.router.navigateByUrl('/account'); }
  formatMoney(amount: number, currency = 'INR'): string {
    try { return new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(amount); }
    catch { return `₹${Math.round(amount).toLocaleString('en-IN')}`; }
  }
  formatDate(value: string): string { return new Date(value).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' }); }
  statusLabel(status: string): string { return ({ PLACED: 'Placed', CONFIRMED: 'Confirmed', FULFILLED: 'Delivered', CANCELLED: 'Cancelled' } as Record<string, string>)[status] ?? status.replaceAll('_', ' ').toLowerCase(); }
  statusClass(status: string): string { return status.toLowerCase().replaceAll('_', '-'); }
  canCancel(order: OrderResponse): boolean { return order.status === 'PLACED' || order.status === 'CONFIRMED'; }
  orderTotal(): number { return this.orders().filter((order) => order.status !== 'CANCELLED').length; }

  saveProfile(): void {
    if (this.profileBusy()) return;
    this.profileBusy.set(true);
    this.notice.set('');
    this.api.updateProfile(this.profileName().trim(), this.profilePhone().trim(), this.profileLocale().trim(), this.profileInterests())
      .pipe(finalize(() => this.profileBusy.set(false))).subscribe({
        next: (profile) => {
          this.profile.set(profile);
          this.profileName.set(profile.displayName);
          this.api.updateSessionDisplayName(profile.displayName);
          this.notice.set('Your profile has been saved.');
        },
        error: (error) => this.notice.set(error?.error?.detail ?? 'NOVA could not save your profile. Please check the fields and try again.'),
      });
  }

  toggleInterest(slug: string): void {
    this.profileInterests.update((items) => items.includes(slug) ? items.filter((item) => item !== slug) : items.length < 6 ? [...items, slug] : items);
  }

  editAddress(address: AddressResponse): void {
    this.editingAddressId.set(address.id);
    this.addressDraft.set({ recipientName: address.recipientName, line1: address.line1, line2: address.line2, city: address.city, region: address.region, postalCode: address.postalCode, country: address.country, isDefault: address.isDefault });
    this.notice.set('');
  }

  resetAddressForm(): void { this.editingAddressId.set(null); this.addressDraft.set({ ...EMPTY_ADDRESS }); }

  updateAddressField(key: keyof AddressDraft, value: string): void {
    this.addressDraft.update((current) => ({ ...current, [key]: value }));
  }

  updateAddressDefault(value: boolean): void {
    this.addressDraft.update((current) => ({ ...current, isDefault: value }));
  }

  saveAddress(): void {
    if (this.addressBusy()) return;
    const draft = this.addressDraft();
    if ([draft.recipientName, draft.line1, draft.city, draft.region, draft.postalCode, draft.country].some((value) => !value?.trim())) {
      this.notice.set('Complete the required address fields before saving.');
      return;
    }
    const payload: AddressDraft = { ...draft, recipientName: draft.recipientName.trim(), line1: draft.line1.trim(), line2: draft.line2?.trim() || null, city: draft.city.trim(), region: draft.region.trim(), postalCode: draft.postalCode.trim(), country: draft.country.trim().toUpperCase() };
    this.addressBusy.set(true);
    this.notice.set('');
    const request = this.editingAddressId() === null ? this.api.saveAddress(payload) : this.api.updateAddress(this.editingAddressId()!, payload);
    request.pipe(finalize(() => this.addressBusy.set(false))).subscribe({
      next: (saved) => {
        this.addresses.update((items) => this.editingAddressId() === null ? [saved, ...items] : items.map((item) => item.id === saved.id ? saved : payload.isDefault ? { ...item, isDefault: false } : item));
        this.resetAddressForm();
        this.notice.set('Address saved.');
      },
      error: (error) => this.notice.set(error?.error?.detail ?? 'NOVA could not save this address.'),
    });
  }

  async deleteAddress(address: AddressResponse): Promise<void> {
    if (!window.confirm(`Delete the saved address for ${address.recipientName}?`)) return;
    this.api.deleteAddress(address.id).subscribe({
      next: () => { this.addresses.update((items) => items.filter((item) => item.id !== address.id)); this.notice.set('Address deleted.'); },
      error: () => this.notice.set('NOVA could not delete this address.'),
    });
  }

  openOrder(order: OrderResponse, tracking = false): void {
    void this.router.navigateByUrl(tracking ? `/account/track/${order.id}` : `/account/orders/${order.id}`);
  }

  cancelOrder(order: OrderResponse): void {
    if (this.orderBusy() !== null) return;
    if (!window.confirm(`Cancel order ${order.orderNumber}?`)) return;
    this.orderBusy.set(order.id);
    this.orderMessage.set('');
    this.api.cancelOrder(order.id).pipe(finalize(() => this.orderBusy.set(null))).subscribe({
      next: (updated) => {
        this.orders.update((items) => items.map((item) => item.id === updated.id ? updated : item));
        this.cancelOrderId.set(null);
        this.orderMessage.set(`Order ${updated.orderNumber} was cancelled.`);
      },
      error: (error) => { this.cancelOrderId.set(null); this.orderMessage.set(error?.error?.detail ?? 'This order can no longer be cancelled.'); },
    });
  }

  downloadReceipt(order: OrderResponse): void {
    this.receiptBusy.set(order.id);
    this.api.orderReceipt(order.id).pipe(finalize(() => this.receiptBusy.set(null))).subscribe({
      next: (receipt) => {
        const blob = new Blob([JSON.stringify(receipt, null, 2)], { type: 'application/json' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `nova-receipt-${receipt.orderNumber}.json`;
        link.click();
        URL.revokeObjectURL(url);
        this.orderMessage.set('Order receipt downloaded.');
      },
      error: () => this.orderMessage.set('NOVA could not load the order receipt.'),
    });
  }

  addToBag(product: Product): void { this.api.addToCart(product); this.notice.set(`${product.name} added to your bag.`); }
  removeFromWishlist(product: Product): void { this.api.toggleSaved(product); }
  browseProducts(): void { this.browseRequested.emit(); }

  reorder(order: OrderResponse): void {
    const available = order.items.map((item) => this.catalogueProducts().find((product) => product.id === item.productId && product.inStock)).filter((product): product is Product => !!product);
    if (!available.length) { this.orderMessage.set('None of these order items are currently listed as available.'); return; }
    available.forEach((product) => this.api.addToCart(product));
    this.orderMessage.set(`${available.length} available item${available.length === 1 ? '' : 's'} added to your bag. Review quantities before checkout.`);
  }

  markAllNotificationsRead(): void {
    if (!this.unreadCount() || this.unreadBusy()) return;
    this.unreadBusy.set(true);
    this.api.readAllNotifications().pipe(finalize(() => this.unreadBusy.set(false))).subscribe({
      next: () => this.notifications.update((items) => items.map((item) => item.readAt ? item : { ...item, readAt: new Date().toISOString() })),
      error: () => this.notice.set('NOVA could not update notifications.'),
    });
  }

  markNotificationRead(item: NotificationResponse): void {
    if (item.readAt) return;
    this.api.readNotification(item.id).subscribe({
      next: (updated) => this.notifications.update((items) => items.map((entry) => entry.id === updated.id ? updated : entry)),
      error: () => this.notice.set('NOVA could not update this notification.'),
    });
  }

  togglePriceAlert(alert: PriceAlertResponse): void {
    if (this.alertBusyId() !== null) return;
    this.alertBusyId.set(alert.id);
    this.alertError.set('');
    this.api.updatePriceAlert(alert.id, !alert.active).pipe(finalize(() => this.alertBusyId.set(null))).subscribe({
      next: (updated) => this.priceAlerts.update((items) => items.map((item) => item.id === updated.id ? updated : item)),
      error: () => this.alertError.set('NOVA could not update this price alert.'),
    });
  }

  deletePriceAlert(alert: PriceAlertResponse): void {
    if (!window.confirm(`Remove the price alert for ${alert.product.name}?`)) return;
    this.api.deletePriceAlert(alert.id).subscribe({
      next: () => this.priceAlerts.update((items) => items.filter((item) => item.id !== alert.id)),
      error: () => this.alertError.set('NOVA could not remove this price alert.'),
    });
  }

  askOrderSupport(): void {
    const orderId = this.supportOrderId();
    const question = this.supportQuestion().trim();
    if (!orderId || question.length < 5 || this.supportBusy()) return;
    this.supportBusy.set(true);
    this.supportError.set('');
    this.supportResponse.set(null);
    this.api.askOrderSupport(orderId, question).pipe(finalize(() => this.supportBusy.set(false))).subscribe({
      next: (response) => this.supportResponse.set(response),
      error: (error) => this.supportError.set(error?.error?.detail ?? 'NOVA could not answer this order question right now.'),
    });
  }

  toggleFavoriteBrand(brand: Brand): void {
    const userId = this.api.session()?.user.id;
    if (!userId) return;
    const next = this.favoriteBrandSlugs().includes(brand.slug) ? this.favoriteBrandSlugs().filter((slug) => slug !== brand.slug) : [...this.favoriteBrandSlugs(), brand.slug];
    this.favoriteBrandSlugs.set(next);
    try { localStorage.setItem(`nova.account.favorite-brands.v1.${userId}`, JSON.stringify(next)); } catch { /* device storage is optional */ }
  }

  openBrand(brand: Brand): void { this.brandSelected.emit(brand.name); }

  clearRecentlyViewed(): void {
    const userId = this.api.session()?.user.id;
    this.recentlyViewed.set([]);
    if (userId) { try { localStorage.removeItem(`nova.account.recently-viewed.v1.${userId}`); } catch { /* device storage is optional */ } }
  }

  saveBeautyPreferences(): void {
    const userId = this.api.session()?.user.id;
    if (!userId) return;
    try {
      localStorage.setItem(`nova.account.beauty-profile.v1.${userId}`, JSON.stringify(this.beautyPreferences()));
      this.notice.set('Beauty preferences saved on this device. They are not a medical profile.');
    } catch { this.notice.set('This browser could not save your beauty preferences.'); }
  }

  updateBeautyPreference(key: keyof BeautyPreferences, value: string): void { this.beautyPreferences.update((current) => ({ ...current, [key]: value })); }
  clearBeautyPreferences(): void {
    const userId = this.api.session()?.user.id;
    this.beautyPreferences.set({ ...EMPTY_BEAUTY_PROFILE });
    if (userId) { try { localStorage.removeItem(`nova.account.beauty-profile.v1.${userId}`); } catch { /* device storage is optional */ } }
    this.notice.set('Beauty preferences cleared from this device.');
  }

  copyReferralLink(): void {
    const code = this.referrals()?.referralCode;
    if (!code || !navigator.clipboard) { this.notice.set('Copy is not available in this browser.'); return; }
    void navigator.clipboard.writeText(`${window.location.origin}/?ref=${encodeURIComponent(code)}`)
      .then(() => this.notice.set('Referral link copied.'))
      .catch(() => this.notice.set('NOVA could not copy the referral link.'));
  }

  integrationDetails(): { title: string; detail: string; needs: string } {
    return this.availableIntegrations[this.section()] ?? {
      title: this.sectionTitles[this.section()],
      detail: 'This feature is not connected to a customer-data service in the local NOVA build.',
      needs: 'A secure backend endpoint and its business rules are required before NOVA can save or show these records.',
    };
  }

}
