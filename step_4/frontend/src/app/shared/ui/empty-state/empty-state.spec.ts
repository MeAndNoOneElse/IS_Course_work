import { ComponentFixture, TestBed } from '@angular/core/testing';

import { EmptyState } from './empty-state';

// Covers FR-UI-UISYS-05, PLAYBOOK §5.4 (EmptyState), Module M1.
describe('EmptyState', () => {
  let fixture: ComponentFixture<EmptyState>;

  function create(): void {
    fixture = TestBed.createComponent(EmptyState);
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [EmptyState] });
  });

  it('renders title, description, and the CTA label', () => {
    create();
    fixture.componentRef.setInput('title', 'Пока нет броней');
    fixture.componentRef.setInput('description', 'Найдите инвентарь и забронируйте его');
    fixture.componentRef.setInput('actionLabel', 'Найти инвентарь');
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Пока нет броней');
    expect(text).toContain('Найдите инвентарь и забронируйте его');
    expect(text).toContain('Найти инвентарь');
  });

  it('uses the default inbox icon', () => {
    create();
    fixture.componentRef.setInput('title', 'Пусто');
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('.pi-inbox')).not.toBeNull();
  });

  it('emits action when the CTA is clicked', () => {
    create();
    fixture.componentRef.setInput('title', 'Пусто');
    fixture.componentRef.setInput('actionLabel', 'Создать');
    fixture.detectChanges();

    const handler = vi.fn();
    fixture.componentInstance.action.subscribe(handler);

    const button = (fixture.nativeElement as HTMLElement).querySelector('button');
    expect(button).not.toBeNull();
    button?.click();

    expect(handler).toHaveBeenCalledTimes(1);
  });

  it('does not render a CTA when actionLabel is null', () => {
    create();
    fixture.componentRef.setInput('title', 'Пусто');
    fixture.componentRef.setInput('actionLabel', null);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('button')).toBeNull();
  });
});
