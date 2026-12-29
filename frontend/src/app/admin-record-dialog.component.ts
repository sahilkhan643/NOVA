import { Component, ElementRef, EventEmitter, Input, Output, ViewChild } from '@angular/core';

@Component({
  selector: 'nova-admin-record-dialog',
  standalone: true,
  template: `
    <dialog #dialog [attr.aria-label]="title" (close)="closed.emit()" (click)="onBackdropClick($event)">
      <div class="content">
        <header>
          <h2>{{ title }}</h2>
          <button type="button" aria-label="Close details" autofocus (click)="close()">×</button>
        </header>
        <ng-content />
      </div>
    </dialog>
  `,
  styleUrl: './admin-record-dialog.component.css',
})
export class AdminRecordDialogComponent {
  @Input() title = 'Details';
  @Output() closed = new EventEmitter<void>();
  @ViewChild('dialog') private dialog!: ElementRef<HTMLDialogElement>;

  open(): void {
    if (!this.dialog.nativeElement.open) this.dialog.nativeElement.showModal();
  }

  close(): void {
    this.dialog.nativeElement.close();
  }

  onBackdropClick(event: MouseEvent): void {
    if (event.target === this.dialog.nativeElement) this.close();
  }
}
