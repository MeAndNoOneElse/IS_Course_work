import { Component, computed, inject, input, output } from '@angular/core';

import { ErrorMapper } from '@core/errors/error-mapper';
import type { ApiProblem } from '@models/api.model';

@Component({
  selector: 'gp-error-panel',
  standalone: true,
  templateUrl: './error-panel.html',
  styleUrl: './error-panel.scss',
})
export class ErrorPanel {
  readonly problem = input.required<ApiProblem>();
  readonly retry = output<void>();
  readonly backLabel = input<string | null>(null);
  readonly back = output<void>();

  private readonly mapper = inject(ErrorMapper);

  protected readonly presentation = computed(() => this.mapper.present(this.problem()));
}
