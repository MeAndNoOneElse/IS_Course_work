import { Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { DrawerModule } from 'primeng/drawer';

import { AuthService } from '@core/auth/auth.service';
import { SessionService } from '@core/auth/session.service';
import { RU } from '@core/i18n/ru';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { BrandLogo } from '@shared/ui/brand-logo/brand-logo';

import { NotificationBell } from './notification-bell/notification-bell';

interface StaffNavItem {
  label: string;
  link: string;
}

@Component({
  selector: 'gp-staff-shell',
  standalone: true,
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    DrawerModule,
    BrandLogo,
    NotificationBell,
  ],
  templateUrl: './staff-shell.html',
  styleUrl: './staff-shell.scss',
})
export class StaffShell {
  protected readonly session = inject(SessionService);
  protected readonly polling = inject(NotificationPollingService);
  protected readonly ru = RU;
  protected readonly drawerOpen = signal(false);

  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly navItems = computed<StaffNavItem[]>(() => {
    const items: StaffNavItem[] = [
      { label: RU.nav.overview, link: '/app' },
      { label: RU.nav.bookings, link: '/app/bookings' },
      { label: RU.nav.rents, link: '/app/rents' },
      { label: RU.nav.inventory, link: '/app/inventory' },
      { label: RU.nav.repairs, link: '/app/repairs' },
      { label: RU.nav.transfers, link: '/app/transfers' },
      { label: RU.nav.notifications, link: '/app/notifications' },
    ];
    if (this.session.isManager()) {
      items.push(
        { label: RU.nav.analytics, link: '/app/analytics' },
        { label: RU.nav.directories, link: '/app/admin/employees' },
      );
    }
    return items;
  });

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
