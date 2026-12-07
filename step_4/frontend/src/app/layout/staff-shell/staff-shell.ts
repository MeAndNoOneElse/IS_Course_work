import {
  Component,
  DestroyRef,
  OnDestroy,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { DrawerModule } from 'primeng/drawer';
import { filter } from 'rxjs';

import { AuthService } from '@core/auth/auth.service';
import { SessionService } from '@core/auth/session.service';
import { RU } from '@core/i18n/ru';
import { NotificationPollingService } from '@core/services/notification-polling.service';
import { ConfirmService } from '@core/services/confirm.service';
import { ToastService } from '@core/services/toast.service';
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
export class StaffShell implements OnInit, OnDestroy {
  protected readonly session = inject(SessionService);
  protected readonly polling = inject(NotificationPollingService);
  protected readonly ru = RU;
  protected readonly drawerOpen = signal(false);

  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  private readonly currentUrl = signal(this.router.url);

  constructor() {
    this.router.events
      .pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
        takeUntilDestroyed(inject(DestroyRef)),
      )
      .subscribe((event) => this.currentUrl.set(event.urlAfterRedirects));
  }

  ngOnInit(): void {
    // FR-UI-SHELL-03: запуск опроса только для служебной части.
    if (this.session.isStaff()) {
      this.polling.start();
    }
  }

  ngOnDestroy(): void {
    this.polling.stop();
  }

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

  protected readonly sectionLabel = computed(() => {
    const url = this.currentUrl().split(/[?#]/)[0];
    const match = [...this.navItems()]
      .filter((item) => url === item.link || url.startsWith(`${item.link}/`))
      .sort((left, right) => right.link.length - left.link.length)[0];
    return match?.label ?? '';
  });

  protected async logout(): Promise<void> {
    this.drawerOpen.set(false);
    // fixes #8: подтверждение выхода из аккаунта.
    const confirmed = await this.confirm.confirm({
      header: 'Выход из аккаунта',
      message: 'Выйти из аккаунта? Несохранённые фильтры и несессия будут завершены.',
      acceptLabel: 'Выйти',
      rejectLabel: RU.common.cancel,
    });
    if (!confirmed) {
      return;
    }
    this.auth.logout().subscribe({
      complete: () => {
        this.toast.success(RU.messages.logoutSuccess);
        void this.router.navigateByUrl('/');
      },
      error: () => {
        this.toast.success(RU.messages.logoutSuccess);
        void this.router.navigateByUrl('/');
      },
    });
  }

  // fixes #3: колокольчик ведёт в раздел уведомлений.
  protected openNotifications(): void {
    this.drawerOpen.set(false);
    void this.router.navigateByUrl('/app/notifications');
  }

  protected closeDrawer(): void {
    this.drawerOpen.set(false);
  }
}
