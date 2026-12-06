import { Injectable, inject } from '@angular/core';
import { MessageService } from 'primeng/api';

const DEFAULT_LIFE_MS = 5000;

@Injectable({ providedIn: 'root' })
export class ToastService {
  private readonly messages = inject(MessageService);

  success(summary: string, detail?: string): void {
    this.push('success', summary, detail);
  }

  info(summary: string, detail?: string): void {
    this.push('info', summary, detail);
  }

  warn(summary: string, detail?: string): void {
    this.push('warn', summary, detail);
  }

  error(summary: string, detail?: string, code?: string): void {
    this.push('error', summary, detail, code);
  }

  private push(
    severity: 'success' | 'info' | 'warn' | 'error',
    summary: string,
    detail?: string,
    code?: string,
  ): void {
    this.messages.add({
      severity,
      summary,
      detail,
      life: DEFAULT_LIFE_MS,
      closable: true,
      data: code ? { code } : undefined,
    });
  }
}
