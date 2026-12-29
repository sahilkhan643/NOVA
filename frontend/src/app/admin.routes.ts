import { CanActivateFn, Router, Routes } from '@angular/router';
import { inject } from '@angular/core';
import { NovaApiService } from './nova-api.service';

const requireAdmin: CanActivateFn = () => {
  const session = inject(NovaApiService).session();
  return session?.user.roles.includes('ADMIN') ?? inject(Router).parseUrl('/admin/login');
};

const sendSignedInAdminsToDashboard: CanActivateFn = () => {
  const session = inject(NovaApiService).session();
  return session?.user.roles.includes('ADMIN') ? inject(Router).parseUrl('/admin/dashboard') : true;
};

export const adminRoutes: Routes = [
  { path: '', pathMatch: 'full', children: [] },
  { path: 'beauty', pathMatch: 'full', children: [] },
  { path: 'category/:slug', pathMatch: 'full', children: [] },
  { path: 'brand/:slug', pathMatch: 'full', children: [] },
  { path: 'brands', pathMatch: 'full', children: [] },
  { path: 'collections/:slug', loadComponent: () => import('./collection-page.component').then(m => m.CollectionPageComponent) },
  {
    path: 'account',
    children: [
      { path: '', pathMatch: 'full', children: [] },
      { path: 'profile', children: [] },
      { path: 'orders', children: [] },
      { path: 'orders/:orderId', children: [] },
      { path: 'track/:orderId', children: [] },
      { path: 'reorder', children: [] },
      { path: 'wishlist', children: [] },
      { path: 'recently-viewed', children: [] },
      { path: 'brands', children: [] },
      { path: 'wallet', children: [] },
      { path: 'payments', children: [] },
      { path: 'coupons', children: [] },
      { path: 'rewards', children: [] },
      { path: 'membership', children: [] },
      { path: 'referral', children: [] },
      { path: 'beauty-profile', children: [] },
      { path: 'recommendations', children: [] },
      { path: 'analytics', children: [] },
      { path: 'savings', children: [] },
      { path: 'price-alerts', children: [] },
      { path: 'addresses', children: [] },
      { path: 'returns', children: [] },
      { path: 'notifications', children: [] },
      { path: 'support', children: [] },
      { path: 'security', children: [] },
      { path: 'settings', children: [] },
      { path: '**', redirectTo: '' },
    ],
  },
  {
    path: 'admin',
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      { path: 'login', canActivate: [sendSignedInAdminsToDashboard], children: [] },
      { path: 'dashboard', loadComponent: () => import('./dashboard-page.component').then(m => m.AdminDashboardPageComponent), canActivate: [requireAdmin] },
      { path: 'products', loadComponent: () => import('./products-page.component').then(m => m.AdminProductsPageComponent), canActivate: [requireAdmin] },
      { path: 'storefront', loadComponent: () => import('./storefront-management.component').then(m => m.StorefrontManagementComponent), canActivate: [requireAdmin] },
      { path: 'categories', loadComponent: () => import('./catalogue-page.component').then(m => m.AdminCataloguePageComponent), canActivate: [requireAdmin] },
      { path: 'pricing', loadComponent: () => import('./pricing-page.component').then(m => m.AdminPricingPageComponent), canActivate: [requireAdmin] },
      { path: 'orders', loadComponent: () => import('./orders-page.component').then(m => m.AdminOrdersPageComponent), canActivate: [requireAdmin] },
      { path: 'accounts', loadComponent: () => import('./accounts-page.component').then(m => m.AdminAccountsPageComponent), canActivate: [requireAdmin] },
      { path: 'reviews', loadComponent: () => import('./reviews-page.component').then(m => m.AdminReviewsPageComponent), canActivate: [requireAdmin] },
      { path: 'review-reports', loadComponent: () => import('./reviews-page.component').then(m => m.AdminReviewsPageComponent), canActivate: [requireAdmin] },
      { path: 'group-safety', loadComponent: () => import('./reviews-page.component').then(m => m.AdminReviewsPageComponent), canActivate: [requireAdmin] },
      { path: '**', redirectTo: 'dashboard' },
    ],
  },
  { path: '**', redirectTo: '' },
];
