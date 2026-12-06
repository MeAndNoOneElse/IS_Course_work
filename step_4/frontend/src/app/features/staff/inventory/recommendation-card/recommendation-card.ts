import { Component, input, output } from '@angular/core';

import { ENUM_LABELS } from '@core/i18n/enum-labels';
import type { RepairRecommendation } from '@models/repair.model';
import { MoneyPipe } from '@shared/pipes/money.pipe';

/** Карточка рекомендации (U011, FR-UI-INV-06). Только отображение; действия ведёт страница. */
@Component({
  selector: 'gp-recommendation-card',
  standalone: true,
  imports: [MoneyPipe],
  templateUrl: './recommendation-card.html',
  styleUrl: './recommendation-card.scss',
})
export class RecommendationCard {
  readonly recommendation = input.required<RepairRecommendation>();

  readonly repair = output<void>();
  readonly writeOff = output<void>();
  readonly purchase = output<void>();

  protected readonly actionLabels = ENUM_LABELS.repairAction;
}
