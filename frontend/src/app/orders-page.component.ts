import { CommonModule } from '@angular/common';
import { Component, computed, inject, signal, ViewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AppComponent } from './app.component';
import { AdminRecordDialogComponent } from './admin-record-dialog.component';
import { AdminOrderResponse } from './product.model';

@Component({
  selector: 'nova-orders-admin-page',
  standalone: true,
  imports: [CommonModule, FormsModule, AdminRecordDialogComponent],
  templateUrl: './orders-page.component.html',
  styleUrl: './admin-record-cards.css',
})
export class AdminOrdersPageComponent {
  readonly admin = inject(AppComponent);
  private readonly selectedId = signal<number | null>(null);
  readonly selectedOrder = computed(() => this.admin.adminOrders().find(order => order.id === this.selectedId()) ?? null);
  @ViewChild(AdminRecordDialogComponent) private dialog!: AdminRecordDialogComponent;

  openOrder(order: AdminOrderResponse): void {
    this.selectedId.set(order.id);
    this.admin.adminError.set('');
    this.admin.adminSuccess.set('');
    this.dialog.open();
  }

  onDialogClosed(): void {
    this.selectedId.set(null);
  }
}
