import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { DrawerModule } from 'primeng/drawer';

import { AuthService } from '@core/auth/auth.service';
import { SessionService } from '@core/auth/session.service';
import { RU } from '@core/i18n/ru';
import { ConfirmService } from '@core/services/confirm.service';
import { ToastService } from '@core/services/toast.service';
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
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  protected async logout(): Promise<void> {
    this.drawerOpen.set(false);
    // fixes #8: подтверждение выхода из аккаунта.
    const confirmed = await this.confirm.confirm({
      header: 'Выход из аккаунта',
      message: 'Выйти из аккаунта?',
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
    });
  }

  protected closeDrawer(): void {
    this.drawerOpen.set(false);
  }
}
