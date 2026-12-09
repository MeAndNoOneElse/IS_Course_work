import { ComponentFixture, TestBed } from '@angular/core/testing';
import type { ChartData } from 'chart.js';

import { ChartCard } from './chart-card';

// Covers FR-UI-UISYS-10, PLAYBOOK §5.4 (ChartCard), Module M1.
describe('ChartCard', () => {
  let fixture: ComponentFixture<ChartCard>;

  const chartData = {
    labels: ['Янв', 'Фев'],
    datasets: [{ label: 'Доход', data: [1500, 2000] }],
  } as unknown as ChartData<'bar'>;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [ChartCard] });
    fixture = TestBed.createComponent(ChartCard);
  });

  it('renders a p-chart with the provided data', () => {
    fixture.componentRef.setInput('title', 'Доходы');
    fixture.componentRef.setInput('type', 'bar');
    fixture.componentRef.setInput('data', chartData);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('p-chart')).not.toBeNull();
    expect((fixture.nativeElement as HTMLElement).querySelector('canvas')).not.toBeNull();
  });

  it('always renders a text table duplicate under the chart', () => {
    fixture.componentRef.setInput('title', 'Доходы');
    fixture.componentRef.setInput('type', 'bar');
    fixture.componentRef.setInput('data', chartData);
    fixture.componentRef.setInput('columns', [
      { field: 'month', header: 'Месяц' },
      { field: 'amount', header: 'Сумма' },
    ]);
    fixture.componentRef.setInput('rows', [{ month: 'Янв', amount: 1500 }]);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Месяц');
    expect(text).toContain('Сумма');
    expect(text).toContain('Янв');
    expect(text).toContain('1500');
  });

  it('renders without crashing when rows are empty', () => {
    fixture.componentRef.setInput('title', 'Пусто');
    fixture.componentRef.setInput('type', 'line');
    fixture.componentRef.setInput('data', { labels: [], datasets: [] } as unknown as ChartData<'line'>);
    fixture.componentRef.setInput('columns', []);
    fixture.componentRef.setInput('rows', []);
    fixture.detectChanges();

    expect(fixture.nativeElement).toBeTruthy();
  });
});
