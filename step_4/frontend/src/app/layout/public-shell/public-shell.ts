import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { DrawerModule } from 'primeng/drawer';

import { AuthService } from '@core/auth/auth.service';
import { SessionService } from '@core/auth/session.service';
import { RU } from '@core/i18n/ru';
import { BrandLogo } from '@shared/ui/brand-logo/brand-logo';

@Component({
  selector: 'gp-public-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, DrawerModule, BrandLogo],
  templateUrl: './public-shell.html',
  styleUrl: './public-shell.scss',
})
export class PublicShell {
  protected readonly session = inject(SessionService);
  protected readonly auth = inject(AuthService);
  protected readonly ru = RU;
  protected readonly drawerOpen = signal(false);

  private readonly router = inject(Router);

  protected logout(): void {
    this.auth.logout().subscribe({
      complete: () => {
        void this.router.navigateByUrl('/');
      },
    });
  }

  protected closeDrawer(): void {
    this.drawerOpen.set(false);
  }
}
