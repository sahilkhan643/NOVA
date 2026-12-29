import { CommonModule } from '@angular/common';
import { Component, computed, ElementRef, inject, signal, ViewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AppComponent } from './app.component';
import { AdminUserResponse } from './product.model';

@Component({
  selector: 'nova-accounts-admin-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './accounts-page.component.html',
  styleUrl: './accounts-page.component.css',
})
export class AdminAccountsPageComponent {
  readonly admin = inject(AppComponent);
  private readonly selectedId = signal<number | null>(null);
  readonly selectedUser = computed(() => this.admin.adminUsers().find(user => user.id === this.selectedId()) ?? null);
  @ViewChild('accountDialog') private accountDialog!: ElementRef<HTMLDialogElement>;

  openAccount(user: AdminUserResponse): void {
    this.selectedId.set(user.id);
    this.admin.adminError.set('');
    this.accountDialog.nativeElement.showModal();
  }

  closeAccount(): void {
    this.accountDialog.nativeElement.close();
  }

  onDialogClose(): void {
    this.selectedId.set(null);
  }

  onDialogClick(event: MouseEvent): void {
    if (event.target === this.accountDialog.nativeElement) this.closeAccount();
  }

  initials(user: AdminUserResponse): string {
    return (user.displayName.trim().split(/\s+/).slice(0, 2).map(part => part[0]).join('') || user.email[0]).toUpperCase();
  }
}
