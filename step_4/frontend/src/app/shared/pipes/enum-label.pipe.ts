import { Pipe, PipeTransform, inject } from '@angular/core';

import { FormatService } from '@core/services/format.service';
import type { EnumGroup } from '@models/enums';

@Pipe({ name: 'enumLabel', standalone: true, pure: true })
export class EnumLabelPipe implements PipeTransform {
  private readonly format = inject(FormatService);

  transform(value: string | null | undefined, group: EnumGroup): string {
    return this.format.enumLabel(group, value);
  }
}
