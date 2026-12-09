import { ComponentFixture, TestBed } from '@angular/core/testing';

import { RecommendationCard } from './recommendation-card';
import { provideAheadProviders, rootText } from '../../../../../_shared6/ahead67-harness';
import { repairRecommendationFixture } from '../../../../../_shared6/ahead67-fixtures';

describe('RecommendationCard', () => {
  let fixture: ComponentFixture<RecommendationCard>;

  function create(recommendation = repairRecommendationFixture()): void {
    TestBed.configureTestingModule({
      imports: [RecommendationCard],
      providers: provideAheadProviders([]),
    });
    fixture = TestBed.createComponent(RecommendationCard);
    fixture.componentRef.setInput('recommendation', recommendation);
    fixture.detectChanges();
  }

  it('renders Russian action, costs, and null durability as "—"', () => {
    create(repairRecommendationFixture({ recommendedAction: 'REPAIR', remainingDurabilityDays: null }));
    const text = rootText(fixture);
    expect(text).toContain('Ремонт');
    expect(text).toContain('—');
  });

  it('emits repair/writeOff/purchase from the action buttons', () => {
    create(repairRecommendationFixture({ recommendedAction: 'WRITE_OFF' }));
    const repair = vi.fn();
    const writeOff = vi.fn();
    const purchase = vi.fn();
    fixture.componentInstance.repair.subscribe(repair);
    fixture.componentInstance.writeOff.subscribe(writeOff);
    fixture.componentInstance.purchase.subscribe(purchase);

    for (const label of ['Оформить ремонт', 'Списать', 'Закупить']) {
      const button = Array.from(
        (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button'),
      ).find((item) => (item.textContent ?? '').includes(label));
      button?.click();
    }

    expect(repair).toHaveBeenCalled();
    expect(writeOff).toHaveBeenCalled();
    expect(purchase).toHaveBeenCalled();
  });
});
