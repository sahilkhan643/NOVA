import type { ProductPlacement } from './storefront.model';
export interface Product {
  id: number;
  slug: string;
  name: string;
  brand: string;
  category: string;
  description: string;
  featureSummary: string | null;
  price: number;
  currency: string;
  inStock: boolean;
  ratingAverage: number | null;
  reviewCount: number | null;
  demoRecord: boolean;
  imageTone: string;
  active: boolean;
  imageUrl: string | null;
  imageAltText: string | null;
  imageSourceType: 'PLACEHOLDER' | 'VERIFIED_PRODUCT' | 'SELLER_PROVIDED' | 'LICENSED_ILLUSTRATIVE' | 'AI_ILLUSTRATIVE' | 'UNVERIFIED';
  imageSourceReference: string | null;
  imageVerified: boolean;
  imageIllustrative: boolean;
  imageUsageRightsConfirmed: boolean;
  imageUploadedAt: string | null;
  imageStatus: 'NO_IMAGE' | 'ACTIVE' | 'HIDDEN';
  imageModerationStatus?: 'NOT_REVIEWED' | 'PENDING' | 'APPROVED' | 'REJECTED';
}

export interface AdminProductRequest {
  slug: string;
  name: string;
  brand: string;
  categorySlug: string;
  description: string;
  featureSummary: string;
  price: number;
  currency: string;
  stockQuantity: number;
  imageTone: string;
  priceSource: string;
  placement?: ProductPlacement;
}

export type AdminProductImageSourceType = Exclude<Product['imageSourceType'], 'PLACEHOLDER'>;

export interface AdminProductImageDraft {
  file: File;
  altText: string;
  sourceType: AdminProductImageSourceType | '';
  sourceReference: string;
  rightsConfirmed: boolean;
}

export interface AdminProduct extends Product {
  stockQuantity: number;
  imageModerationStatus: 'NOT_REVIEWED' | 'PENDING' | 'APPROVED' | 'REJECTED';
}

export interface Category {
  id: number;
  slug: string;
  name: string;
  parentId: number | null;
  active: boolean;
  imageUrl?: string | null;
}

export interface Brand {
  id: number;
  slug: string;
  name: string;
  websiteUrl: string | null;
  active: boolean;
  imageUrl?: string | null;
}

export interface SearchSuggestion {
  kind: 'BRAND' | 'PRODUCT';
  label: string;
  slug: string;
  id: number;
}

export interface StorefrontCampaign {
  id: number;
  placement: string;
  imageUrl: string;
  altText: string;
  title: string | null;
  targetUrl: string | null;
  sortOrder: number;
}

export interface MediaAsset {
  id: number;
  assetType: string;
  ownerKey: string;
  url: string | null;
  altText: string | null;
  title: string | null;
  targetUrl: string | null;
  sourceType: string | null;
  sourceReference: string | null;
  moderationStatus: string;
  createdAt: string;
}

export interface R2StorageUsage {
  bucket: string;
  objectCount: number;
  totalBytes: number;
  warningThresholdBytes: number;
  uploadLimitBytes: number;
  warningThresholdReached: boolean;
  classAOperationsSinceRestart: number;
  classBOperationsSinceRestart: number;
  checkedAt: string;
}

export interface PrivateDocument {
  id: number;
  title: string;
  contentType: string;
  byteSize: number;
  createdAt: string;
}

export interface AdminDashboardSummary {
  activeProducts: number;
  totalProducts: number;
  activeCustomers: number;
  totalCustomers: number;
  placedOrders: number;
  pendingReviews: number;
  pendingMedia: number;
}

export interface BeautyImportProposal {
  slug: string;
  name: string;
  brand: string;
  categorySlug: string;
  description: string;
  featureSummary?: string | null;
  externalProductUrl?: string | null;
  externalImageUrl?: string | null;
  proposedPrice?: number | null;
  proposedCurrency?: string | null;
  proposedStockQuantity?: number | null;
}

export interface BeautyImportBatchRequest {
  sourceReference: string;
  products: BeautyImportProposal[];
}

export interface BeautyImportApprovalRequest {
  confirmedPrice: number;
  currency: string;
  confirmedStockQuantity: number;
  priceSourceReference: string;
  stockSourceReference: string;
  priceConfirmed: boolean;
  stockConfirmed: boolean;
}

export interface BeautyImportBatch {
  id: number;
  sourceReference: string;
  status: 'PENDING' | 'COMPLETED' | 'CANCELLED';
  createdBy: number | null;
  createdAt: string;
  completedAt: string | null;
  pendingItems: number;
  importedItems: number;
  rejectedItems: number;
}

export interface BeautyImportItem extends BeautyImportProposal {
  id: number;
  batchId: number;
  verifiedPrice: number | null;
  verifiedCurrency: string | null;
  verifiedStockQuantity: number | null;
  priceSourceReference: string | null;
  stockSourceReference: string | null;
  status: 'PENDING' | 'IMPORTED' | 'REJECTED';
  importedProductId: number | null;
  reviewedAt: string | null;
}

export interface AdminCategoryRequest {
  slug: string;
  name: string;
  parentId: number | null;
}

export interface AdminBrandRequest {
  slug: string;
  name: string;
  websiteUrl: string;
}

export interface SocialGroup {
  id: number;
  name: string;
  ownerUserId: number;
  currentUserOwner: boolean;
  memberCount: number;
  createdAt: string;
}

export interface SocialGroupMember {
  userId: number;
  displayName: string;
  role: 'OWNER' | 'MEMBER';
  joinedAt: string;
}

export interface SocialSharedProduct {
  id: number;
  product: Product;
  sharedByUserId: number;
  sharedByName: string;
  note: string | null;
  createdAt: string;
}

export interface SocialGroupMessage {
  id: number;
  senderUserId: number;
  senderName: string;
  message: string;
  product: Product | null;
  createdAt: string;
}

export interface SocialGroupDetail {
  group: SocialGroup;
  members: SocialGroupMember[];
  products: SocialSharedProduct[];
  messages: SocialGroupMessage[];
  currentUserNotificationsEnabled: boolean;
  currentUserBlockedUserIds: number[];
}

export interface SocialMessageReportReceipt {
  id: number;
  status: string;
  createdAt: string;
}

export interface SocialMessageReportAdmin {
  id: number;
  groupId: number;
  groupName: string;
  messageId: number;
  senderName: string;
  message: string;
  reporterName: string;
  reason: string;
  details: string | null;
  createdAt: string;
}

export interface SocialInvite {
  id: number;
  token: string;
  expiresAt: string;
}

export interface UserResponse {
  id: number;
  email: string;
  displayName: string;
  roles: string[];
  emailVerified: boolean;
  referralCode: string;
}

export interface RegistrationResponse {
  session: AuthResponse | null;
  emailVerificationRequired: boolean;
  message: string;
}

export interface ActionMessageResponse {
  message: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  accessTokenExpiresAt: string;
  refreshToken: string;
  refreshExpiresIn: number;
  user: UserResponse;
}

export interface OrderResponse {
  id: number;
  orderNumber: string;
  status: string;
  currency: string;
  subtotal: number;
  total: number;
  createdAt: string;
  items: Array<{ productId: number | null; name: string; quantity: number; unitPrice: number; lineTotal: number }>;
  statusHistory: Array<{ status: string; note: string; createdAt: string }>;
}

export interface OrderReceiptResponse {
  orderId: number;
  orderNumber: string;
  status: string;
  createdAt: string;
  currency: string;
  subtotal: number;
  total: number;
  shippingAddress: {
    recipientName: string;
    line1: string;
    line2: string | null;
    city: string;
    region: string;
    postalCode: string;
    country: string;
  };
  items: Array<{ name: string; quantity: number; unitPrice: number; lineTotal: number }>;
  paymentDisclosure: string;
  excludedCharges: string;
}

export interface AdminOrderResponse {
  id: number;
  orderNumber: string;
  status: string;
  customerName: string;
  customerEmail: string;
  currency: string;
  total: number;
  createdAt: string;
  items: Array<{ productId: number | null; name: string; quantity: number; unitPrice: number; lineTotal: number }>;
}

export interface AdminUserResponse {
  id: number;
  email: string;
  displayName: string;
  status: 'ACTIVE' | 'SUSPENDED' | 'DEACTIVATED';
  roles: string[];
  emailVerified: boolean;
  referralCode: string;
  phone: string | null;
  locale: string;
  shoppingInterests: string[];
  profileUpdatedAt: string | null;
  createdAt: string;
  lastLoginAt: string | null;
  lastLogoutAt: string | null;
}

export interface ReviewResponse {
  id: number;
  productId: number;
  productName: string;
  authorName: string;
  rating: number;
  title: string;
  body: string;
  verifiedPurchase: boolean;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
  createdAt: string;
  helpfulCount: number;
  helpfulByCurrentUser: boolean;
  ownReview: boolean;
  images: string[];
}

export interface ReviewHelpfulResponse {
  helpfulCount: number;
  helpfulByCurrentUser: boolean;
}

export interface ReviewReportResponse {
  id: number;
  reviewId: number;
  productName: string;
  reviewTitle: string;
  reviewStatus: 'PENDING' | 'APPROVED' | 'REJECTED';
  reporterName: string;
  reason: string;
  details: string | null;
  status: 'PENDING' | 'DISMISSED' | 'REVIEW_REMOVED';
  createdAt: string;
}

export interface BudgetResponse {
  id: number;
  name: string;
  amount: number;
  currency: string;
  priorities: string | null;
  subtotal: number;
  remaining: number;
  overBudget: boolean;
  excludedCosts: string;
  items: Array<{
    itemId: number;
    product: Product;
    quantity: number;
    currentUnitPrice: number;
    lineTotal: number;
  }>;
}

export interface BudgetSuggestionResponse {
  availableAmount: number;
  currency: string;
  summary: string;
  modelVersion: string;
  options: Array<{ product: Product; unitPrice: number; reason: string; evidence: string }>;
  limitations: string[];
}

export interface ComparisonVerdictResponse {
  summary: string;
  recommendedProductId: number | null;
  reason: string;
  modelVersion: string;
  limitations: string[];
}

export interface ComparisonShareCreatedResponse {
  id: number;
  token: string;
  expiresAt: string;
}

export interface ComparisonSharedResponse {
  products: Product[];
  expiresAt: string;
}

export interface ComparisonShareLinkSummary {
  id: number;
  createdAt: string;
  expiresAt: string;
}

export interface PriceHistoryResponse {
  id: number;
  price: number;
  currency: string;
  source: string;
  observedAt: string;
}

export interface PriceAlertResponse {
  id: number;
  product: Product;
  targetPrice: number;
  currency: string;
  active: boolean;
  triggeredAt: string | null;
  createdAt: string;
}

export interface NotificationResponse {
  id: number;
  type: string;
  title: string;
  body: string;
  readAt: string | null;
  createdAt: string;
}

export interface ProfileResponse {
  id: number;
  email: string;
  displayName: string;
  phone: string | null;
  locale: string;
  shoppingInterests: string[];
}

export interface RecommendationResponse {
  products: Product[];
  personalized: boolean;
  interestCategories: string[];
  reason: string;
}

export interface RewardsResponse {
  balance: number;
  fulfilledOrders: number;
  achievements: string[];
  entries: Array<{ id: number; orderNumber: string; eventType: string; pointsDelta: number; createdAt: string }>;
  disclosure: string;
}

export interface ReferralSummaryResponse {
  referralCode: string;
  totalReferrals: number;
  qualifiedReferrals: number;
  pendingReferrals: number;
  disclosure: string;
}

export interface AddressResponse {
  id: number;
  recipientName: string;
  line1: string;
  line2: string | null;
  city: string;
  region: string;
  postalCode: string;
  country: string;
  isDefault: boolean;
}

export interface ReviewInsightsResponse {
  summary: string;
  sampleSize: number;
  ratingAverage: number | null;
  positiveReviews: number;
  mixedReviews: number;
  negativeReviews: number;
  aspects: Array<{ aspect: string; reviewCount: number; positiveCount: number; negativeCount: number; reviewIds: number[] }>;
  modelVersion: string;
  limitations: string[];
}

export interface OrderSupportResponse {
  answer: string;
  needsHumanSupport: boolean;
  evidence: string[];
  limitations: string[];
  modelVersion: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AdvisorResponse {
  summary: string;
  modelVersion: string;
  recommendations: Array<{
    productId: number;
    slug: string;
    rank: number;
    reason: string;
    pros: string[];
    cons: string[];
    evidence: string[];
    confidence: 'LOW' | 'MEDIUM';
  }>;
  limitations: string[];
}
