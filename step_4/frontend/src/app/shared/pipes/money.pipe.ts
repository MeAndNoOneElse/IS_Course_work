import { Pipe, PipeTransform, inject } from '@angular/core';

import { FormatService } from '@core/services/format.service';

@Pipe({ name: 'money', standalone: true, pure: true })
export class MoneyPipe implements PipeTransform {
  private readonly format = inject(FormatService);

  transform(value: number | null | undefined): string {
    return this.format.money(value);
  }
}
