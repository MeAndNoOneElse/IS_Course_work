import { Injectable, inject } from '@angular/core';
import { ConfirmationService } from 'primeng/api';

export interface ConfirmOptions {
  header: string;
  message: string;
  acceptLabel?: string;
  rejectLabel?: string;
  destructive?: boolean;
}

@Injectable({ providedIn: 'root' })
export class ConfirmService {
  private readonly confirmation = inject(ConfirmationService);

  confirm(options: ConfirmOptions): Promise<boolean> {
    return new Promise<boolean>((resolve) => {
      this.confirmation.confirm({
        header: options.header,
        message: options.message,
        acceptLabel: options.acceptLabel ?? 'Да',
        rejectLabel: options.rejectLabel ?? 'Нет',
        acceptButtonStyleClass: options.destructive ? 'p-button-danger' : undefined,
        accept: () => resolve(true),
        reject: () => resolve(false),
      });
    });
  }
}
