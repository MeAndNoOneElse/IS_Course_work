import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { AuthService } from '@core/auth/auth.service';
import { ErrorMapper } from '@core/errors/error-mapper';
import { parseProblemBody } from '@core/http/problem-parser';
import { RU } from '@core/i18n/ru';
import { ToastService } from '@core/services/toast.service';
import type { ApiProblem } from '@models/api.model';
import { ErrorPanel } from '@shared/ui/error-panel/error-panel';

type RegisterField = 'name' | 'email' | 'password' | 'passwordConfirm';

const MAX_PASSWORD_BYTES = 72;

function passwordBytes(value: string): number {
  if (typeof TextEncoder === 'undefined') {
    return value.length;
  }
  return new TextEncoder().encode(value).length;
}

function maxBytesValidator(control: AbstractControl): ValidationErrors | null {
  const value = typeof control.value === 'string' ? control.value : '';
  return passwordBytes(value) > MAX_PASSWORD_BYTES ? { maxBytes: true } : null;
}

function passwordsMatch(group: AbstractControl): ValidationErrors | null {
  const password = group.get('password')?.value;
  const confirm = group.get('passwordConfirm')?.value;
  return password === confirm ? null : { passwordMismatch: true };
}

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
  selector: 'gp-register-page',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, ErrorPanel],
  templateUrl: './register-page.html',
  styleUrl: './register-page.scss',
})
export class RegisterPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly mapper = inject(ErrorMapper);

  protected readonly ru = RU;
  protected readonly submitting = signal(false);
  protected readonly networkProblem = signal<ApiProblem | null>(null);
  protected readonly formMessage = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});

  protected readonly form = new FormGroup(
    {
      name: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.maxLength(150)],
      }),
      email: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.email],
      }),
      password: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required, Validators.minLength(8), maxBytesValidator],
      }),
      passwordConfirm: new FormControl('', {
        nonNullable: true,
        validators: [Validators.required],
      }),
    },
    { validators: passwordsMatch },
  );

  protected submit(): void {
    if (this.submitting()) {
      return;
    }
    this.networkProblem.set(null);
    this.formMessage.set(null);
    this.fieldErrors.set({});
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }

    const { name, email, password } = this.form.getRawValue();
    this.submitting.set(true);
    this.auth.registerClient({ name, email, password }).subscribe({
      next: () => this.onRegisterSuccess(),
      error: (error: unknown) => this.onRegisterError(error),
    });
  }

  protected isInvalid(field: RegisterField): boolean {
    const control = this.form.controls[field];
    return control.invalid && (control.touched || this.form.touched);
  }

  protected passwordsMismatch(): boolean {
    return this.form.hasError('passwordMismatch') && this.form.controls.passwordConfirm.touched;
  }

  protected fieldError(field: string): string | null {
    return this.fieldErrors()[field] ?? null;
  }

  private onRegisterSuccess(): void {
    this.submitting.set(false);
    this.toast.success(RU.messages.registerSuccess);
    void this.router.navigateByUrl('/search');
  }

  private onRegisterError(error: unknown): void {
    this.submitting.set(false);
    const problem = toProblem(error);
    const presentation = this.mapper.present(problem);

    if (problem.code === 'EMAIL_TAKEN') {
      this.fieldErrors.set({ email: presentation.message });
      return;
    }

    if (problem.status === 400) {
      this.fieldErrors.set(presentation.fieldErrors);
      if (Object.keys(presentation.fieldErrors).length === 0) {
        this.formMessage.set(presentation.message);
      }
      return;
    }

    if (problem.status === 409) {
      this.formMessage.set(presentation.message);
      return;
    }

    this.networkProblem.set(problem);
  }
}
