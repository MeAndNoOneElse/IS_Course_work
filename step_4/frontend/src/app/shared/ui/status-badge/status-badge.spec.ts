import { ComponentFixture, TestBed } from '@angular/core/testing';

import type { EnumGroup } from '@models/enums';
import { StatusBadge } from './status-badge';

type Case = [group: EnumGroup, value: string, label: string];

const cases: Case[] = [
  ['inventoryState', 'AVAILABLE', 'В наличии'],
  ['inventoryState', 'BOOKED', 'Забронировано'],
  ['inventoryState', 'RENTED', 'В аренде'],
  ['inventoryState', 'NEEDS_REPAIR', 'Требует ремонта'],
  ['inventoryState', 'IN_REPAIR', 'В ремонте'],
  ['inventoryState', 'IN_TRANSFER', 'В перевозке'],
  ['inventoryState', 'WRITTEN_OFF', 'Списано'],
  ['inventoryCondition', 'GOOD', 'Хорошее'],
  ['inventoryCondition', 'WORN', 'Изношено'],
  ['inventoryCondition', 'DAMAGED', 'Повреждено'],
  ['rentState', 'ACTIVE', 'Активна'],
  ['rentState', 'COMPLETED', 'Завершена'],
  ['rentState', 'OVERDUE', 'Просрочена'],
  ['bookingStatus', 'UPCOMING', 'Предстоит'],
  ['bookingStatus', 'ACTIVE', 'Активна'],
  ['bookingStatus', 'FINISHED', 'Завершена'],
  ['requestStatus', 'PENDING', 'Ожидает'],
  ['requestStatus', 'IN_PROGRESS', 'В работе'],
  ['requestStatus', 'COMPLETED', 'Завершено'],
  ['requestStatus', 'CANCELLED', 'Отменено'],
  ['transferStatus', 'CREATED', 'Создана'],
  ['transferStatus', 'IN_TRANSIT', 'В пути'],
  ['transferStatus', 'DELIVERED', 'Доставлено'],
  ['transferStatus', 'CANCELLED', 'Отменено'],
  ['writeOffReason', 'OVER_WORN', 'Износ'],
  ['writeOffReason', 'BROKEN_BEYOND_REPAIR', 'Не подлежит ремонту'],
  ['writeOffReason', 'LOST', 'Утрата'],
  ['writeOffReason', 'EXPIRED', 'Истёк срок эксплуатации'],
  ['repairAction', 'REPAIR', 'Ремонт'],
  ['repairAction', 'WRITE_OFF', 'Списание'],
  ['repairAction', 'DEFER', 'Не требуется'],
  ['demandLevel', 'LOW', 'Низкий'],
  ['demandLevel', 'MEDIUM', 'Средний'],
  ['demandLevel', 'HIGH', 'Высокий'],
  ['demandLevel', 'PEAK', 'Пиковый'],
  ['employeePosition', 'MANAGER', 'Менеджер'],
  ['employeePosition', 'CASHIER', 'Кассир'],
  ['employeePosition', 'TECHNICIAN', 'Техник'],
  ['role', 'CLIENT', 'Клиент'],
  ['role', 'EMPLOYEE', 'Сотрудник'],
  ['role', 'MANAGER', 'Менеджер'],
  ['userType', 'CLIENT', 'Клиент'],
  ['userType', 'EMPLOYEE', 'Сотрудник'],
  ['reportType', 'FINANCIAL', 'Финансовый'],
  ['reportType', 'INVENTORY', 'По инвентарю'],
  ['exportFormat', 'CSV', 'CSV'],
  ['exportFormat', 'XLSX', 'XLSX'],
  ['historyType', 'PURCHASE', 'Закупка'],
  ['historyType', 'RENT', 'Аренда'],
  ['historyType', 'REPAIR', 'Ремонт'],
  ['historyType', 'WRITE_OFF', 'Списание'],
];

// Covers FR-UI-UISYS-09, PLAYBOOK §4.8.1, Module M1.
describe('StatusBadge', () => {
  function create(): ComponentFixture<StatusBadge> {
    return TestBed.createComponent(StatusBadge);
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [StatusBadge] });
  });

  it.each(cases)('renders %s.%s as "%s"', (group, value, label) => {
    const fixture = create();
    fixture.componentRef.setInput('group', group);
    fixture.componentRef.setInput('value', value);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent?.trim() ?? '';
    expect(text).toContain(label);
    expect(text.length).toBeGreaterThan(0);
  });

  it('renders null as an em dash', () => {
    const fixture = create();
    fixture.componentRef.setInput('group', 'inventoryState');
    fixture.componentRef.setInput('value', null);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent?.trim()).toBe('—');
  });

  it('renders unknown values as "Неизвестно" without throwing', () => {
    const fixture = create();
    fixture.componentRef.setInput('group', 'inventoryState');
    fixture.componentRef.setInput('value', 'SOMETHING_ELSE');
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Неизвестно');
  });

  it('always exposes the status as text, not only as a colour', () => {
    const fixture = create();
    fixture.componentRef.setInput('group', 'inventoryState');
    fixture.componentRef.setInput('value', 'NEEDS_REPAIR');
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent?.trim() ?? '';
    expect(text).toBe('Требует ремонта');
  });
});
