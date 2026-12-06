import { Pipe, PipeTransform, inject } from '@angular/core';

import { FormatService } from '@core/services/format.service';

@Pipe({ name: 'ruDate', standalone: true, pure: true })
export class RuDatePipe implements PipeTransform {
  private readonly format = inject(FormatService);

  transform(value: string | null | undefined, mode: 'date' | 'datetime' = 'date'): string {
    return mode === 'datetime' ? this.format.dateTime(value) : this.format.date(value);
  }
}
