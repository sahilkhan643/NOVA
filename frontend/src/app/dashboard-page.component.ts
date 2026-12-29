import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AppComponent } from './app.component';
import { NovaApiService } from './nova-api.service';
import { R2StorageUsage } from './product.model';

@Component({
  selector: 'nova-dashboard-admin-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './dashboard-page.component.html',
  styleUrl: './dashboard-page.component.css',
})
export class AdminDashboardPageComponent {
  readonly admin = inject(AppComponent);
  private readonly api = inject(NovaApiService);
  readonly r2Usage = signal<R2StorageUsage | null>(null);
  readonly r2UsageLoading = signal(false);
  readonly r2UsageUnavailable = signal(false);

  constructor() { this.refreshR2Usage(); }

  refreshR2Usage(): void {
    this.r2UsageLoading.set(true);
    this.r2UsageUnavailable.set(false);
    this.api.r2StorageUsage().subscribe({
      next: usage => { this.r2Usage.set(usage); this.r2UsageLoading.set(false); },
      error: () => { this.r2Usage.set(null); this.r2UsageUnavailable.set(true); this.r2UsageLoading.set(false); },
    });
  }

  usagePercent(usage: R2StorageUsage): number {
    return usage.uploadLimitBytes > 0
      ? Math.min(100, (usage.totalBytes / usage.uploadLimitBytes) * 100)
      : 0;
  }
}
