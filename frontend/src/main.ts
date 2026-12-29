import 'zone.js';
import { bootstrapApplication } from '@angular/platform-browser';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { AppComponent } from './app/app.component';
import { adminRoutes } from './app/admin.routes';

bootstrapApplication(AppComponent, {
  providers: [provideHttpClient(), provideRouter(adminRoutes)],
}).catch((error: unknown) => console.error(error));
