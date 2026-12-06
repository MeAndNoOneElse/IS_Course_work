import { Pipe, PipeTransform } from '@angular/core';

const CATEGORY_LABELS: Record<string, string> = {
  rent_income: 'Доход от аренды',
  purchases: 'Закупки',
  repairs: 'Ремонт',
};

/** Русские подписи категорий финансовых отчётов. */
@Pipe({ name: 'categoryLabel', standalone: true, pure: true })
export class CategoryLabelPipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    if (!value) {
      return '—';
    }
    return CATEGORY_LABELS[value] ?? value;
  }
}
