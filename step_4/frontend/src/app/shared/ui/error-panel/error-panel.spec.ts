import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ErrorMapper } from '@core/errors/error-mapper';
import { ErrorPanel } from './error-panel';
import { problem403Fixture, problemNetworkFixture } from '../../../../testing/fixtures';

// Covers FR-UI-UISYS-08, PLAYBOOK §5.4 (ErrorPanel), Module M1.
describe('ErrorPanel', () => {
  let fixture: ComponentFixture<ErrorPanel>;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [ErrorPanel], providers: [ErrorMapper] });
    fixture = TestBed.createComponent(ErrorPanel);
  });

  it('renders the mapped message, detail, and technical code', () => {
    fixture.componentRef.setInput('problem', problem403Fixture());
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Недостаточно прав');
    expect(text).toContain('FORBIDDEN');
  });

  it('renders the network message', () => {
    fixture.componentRef.setInput('problem', problemNetworkFixture());
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Нет связи с сервером');
  });

  it('emits retry when "Повторить" is clicked', () => {
    fixture.componentRef.setInput('problem', problem403Fixture());
    fixture.detectChanges();

    const handler = vi.fn();
    fixture.componentInstance.retry.subscribe(handler);

    const buttons = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll('button'),
    ) as HTMLButtonElement[];
    const retry = buttons.find((button) => (button.textContent ?? '').includes('Повторить'));
    expect(retry).toBeDefined();
    retry?.click();

    expect(handler).toHaveBeenCalledTimes(1);
  });

  it('emits back when a back label is provided and clicked', () => {
    fixture.componentRef.setInput('problem', problem403Fixture());
    fixture.componentRef.setInput('backLabel', 'Назад');
    fixture.detectChanges();

    const handler = vi.fn();
    fixture.componentInstance.back.subscribe(handler);

    const buttons = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll('button'),
    ) as HTMLButtonElement[];
    const back = buttons.find((button) => (button.textContent ?? '').includes('Назад'));
    expect(back).toBeDefined();
    back?.click();

    expect(handler).toHaveBeenCalledTimes(1);
  });
});
