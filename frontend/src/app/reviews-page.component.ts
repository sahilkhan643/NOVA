import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { AppComponent } from './app.component';

@Component({
  selector: 'nova-reviews-admin-page',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './reviews-page.component.html',
})
export class AdminReviewsPageComponent {
  readonly admin = inject(AppComponent);
}
