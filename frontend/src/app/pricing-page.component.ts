import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AppComponent } from './app.component';

@Component({
  selector: 'nova-pricing-admin-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './pricing-page.component.html',
})
export class AdminPricingPageComponent {
  readonly admin = inject(AppComponent);
}
