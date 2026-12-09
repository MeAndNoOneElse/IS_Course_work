import { Pipe, PipeTransform, inject } from '@angular/core';

import { FormatService } from '@core/services/format.service';

@Pipe({ name: 'duration', standalone: true, pure: true })
export class DurationPipe implements PipeTransform {
  private readonly format = inject(FormatService);

  transform(value: number | null | undefined, unit: 'hours' | 'days' = 'hours'): string {
    return unit === 'days' ? this.format.days(value) : this.format.duration(value);
  }
}
