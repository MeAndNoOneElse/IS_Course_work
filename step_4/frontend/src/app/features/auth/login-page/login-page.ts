import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { AuthService } from '@core/auth/auth.service';
import { sanitizeReturnUrl } from '@core/auth/return-url';
import { ErrorMapper } from '@core/errors/error-mapper';
import { parseProblemBody } from '@core/http/problem-parser';
import { RU } from '@core/i18n/ru';
import { ToastService } from '@core/services/toast.service';
import type { ApiProblem } from '@models/api.model';
import type { User } from '@models/auth.model';
import type { Role } from '@models/enums';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';

type CredentialField = 'email' | 'password';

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

function isReturnUrlAllowed(path: string, role: Role): boolean {
  if (path.startsWith('/app')) {
    return role === 'EMPLOYEE' || role === 'MANAGER';
  }
  if (path.startsWith('/my/')) {
    return role === 'CLIENT';
  }
  return true;
}

@Component({
  selector: 'gp-login-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, ErrorPanel],
  templateUrl: './login-page.html',
  styleUrl: './login-page.scss',
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly toast = inject(ToastService);
  private readonly mapper = inject(ErrorMapper);

  protected readonly ru = RU;
  protected readonly submitting = signal(false);
  protected readonly networkProblem = signal<ApiProblem | null>(null);
  protected readonly credentialMessage = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});

  protected readonly form = new FormGroup({
    email: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.email],
    }),
    password: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.minLength(8)],
    }),
  });

  protected submit(): void {
    if (this.submitting()) {
      return;
    }
    this.networkProblem.set(null);
    this.credentialMessage.set(null);
    this.fieldErrors.set({});
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }

    const { email, password } = this.form.getRawValue();
    this.submitting.set(true);
    this.auth.login({ email, password }).subscribe({
      next: (user) => this.onLoginSuccess(user),
      error: (error: unknown) => this.onLoginError(error),
    });
  }

  protected isInvalid(field: CredentialField): boolean {
    const control = this.form.controls[field];
    return control.invalid && control.touched;
  }

  protected fieldError(field: string): string | null {
    return this.fieldErrors()[field] ?? null;
  }

  private onLoginSuccess(user: User): void {
    this.submitting.set(false);
    this.toast.success(RU.messages.loginSuccess);
    const fallback = this.auth.homeFor(user.role);
    const requested = sanitizeReturnUrl(
      this.route.snapshot.queryParamMap.get('returnUrl'),
      fallback,
    );
    const target = isReturnUrlAllowed(requested, user.role) ? requested : fallback;
    void this.router.navigateByUrl(target);
  }

  private onLoginError(error: unknown): void {
    this.submitting.set(false);
    const problem = toProblem(error);

    if (problem.status === 401) {
      this.form.controls.password.setValue('');
      this.credentialMessage.set(
        this.mapper.present(problem).message || 'Неверный email или пароль',
      );
      return;
    }

    if (problem.status === 400) {
      this.fieldErrors.set(this.mapper.fieldErrors(problem));
      if (Object.keys(this.fieldErrors()).length === 0) {
        this.credentialMessage.set(this.mapper.present(problem).message);
      }
      return;
    }

    this.networkProblem.set(problem);
  }
}
