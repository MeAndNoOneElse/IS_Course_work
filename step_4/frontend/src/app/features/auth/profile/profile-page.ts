import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { Router } from '@angular/router';

import { AuthService } from '@core/auth/auth.service';
import { SessionService } from '@core/auth/session.service';
import { parseProblemBody } from '@core/http/problem-parser';
import { RU } from '@core/i18n/ru';
import { ConfirmService } from '@core/services/confirm.service';
import { ToastService } from '@core/services/toast.service';
import type { ApiProblem } from '@models/api.model';
import type { User } from '@models/auth.model';
import { EnumLabelPipe } from '@shared/pipes/enum-label.pipe';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';
import { LoadingSkeleton } from '@shared/ui/loading-skeleton/loading-skeleton';
import { PageHeader } from '@shared/ui/page-header/page-header';

function isApiProblem(value: unknown): value is ApiProblem {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const record = value as Partial<ApiProblem>;
  return (
    typeof record.status === 'number' &&
    typeof record.code === 'string' &&
    Array.isArray(record.errors)
  );
}

function toProblem(error: unknown): ApiProblem {
  if (error instanceof HttpErrorResponse) {
    return parseProblemBody(error.error, error.status);
  }
  if (isApiProblem(error)) {
    return error;
  }
  return {
    status: 0,
    code: 'UNKNOWN',
    detail: 'Не удалось выполнить операцию. Попробуйте позже.',
    errors: [],
    network: false,
  };
}

@Component({
  selector: 'gp-profile-page',
  standalone: true,
  imports: [EnumLabelPipe, ErrorPanel, LoadingSkeleton, PageHeader],
  templateUrl: './profile-page.html',
  styleUrl: './profile-page.scss',
})
export class ProfilePage implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly confirm = inject(ConfirmService);
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  protected readonly ru = RU;
  protected readonly user = signal<User | null>(null);
  protected readonly loading = signal(true);
  protected readonly loggingOut = signal(false);
  protected readonly networkProblem = signal<ApiProblem | null>(null);

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.networkProblem.set(null);
    this.auth.me().subscribe({
      next: (user) => {
        this.session.setUser(user);
        this.user.set(user);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.handleLoadError(error);
      },
    });
  }

  protected async logout(): Promise<void> {
    if (this.loggingOut()) {
      return;
    }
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
    this.loggingOut.set(true);
    this.auth.logout().subscribe({
      complete: () => {
        this.loggingOut.set(false);
        this.toast.success(RU.messages.logoutSuccess);
        void this.router.navigateByUrl('/');
      },
    });
  }

  private handleLoadError(error: unknown): void {
    const problem = toProblem(error);
    if (problem.status === 401) {
      this.auth.clearSession();
      void this.router.navigate(['/login'], {
        queryParams: { returnUrl: this.router.url },
      });
      return;
    }
    this.networkProblem.set(problem);
  }
}
