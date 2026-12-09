import { NgClass } from '@angular/common';
import { Component, computed, inject, input } from '@angular/core';

import { ENUM_SEVERITY, type BadgeSeverity } from '@core/i18n/enum-labels';
import { FormatService } from '@core/services/format.service';
import type { EnumGroup } from '@models/enums';

@Component({
  selector: 'gp-status-badge',
  standalone: true,
  imports: [NgClass],
  templateUrl: './status-badge.html',
  styleUrl: './status-badge.scss',
})
export class StatusBadge {
  readonly value = input.required<string | null | undefined>();
  readonly group = input.required<EnumGroup>();

  private readonly format = inject(FormatService);

  protected readonly label = computed(() => this.format.enumLabel(this.group(), this.value()));
  protected readonly severity = computed<BadgeSeverity>(() => {
    const value = this.value();
    if (!value) {
      return 'muted';
    }
    return ENUM_SEVERITY[this.group()][value] ?? 'muted';
  });
  protected readonly severityClass = computed(() => `gp-badge--${this.severity()}`);
}
