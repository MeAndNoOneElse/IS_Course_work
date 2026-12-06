import { TestBed } from '@angular/core/testing';
import { ConfirmationService } from 'primeng/api';

import { ConfirmService } from './confirm.service';

type ConfirmationLike = {
  header?: string;
  message?: string;
  acceptLabel?: string;
  rejectLabel?: string;
  acceptButtonStyleClass?: string;
  accept?: () => void;
  reject?: () => void;
};

// Covers FR-UI-UISYS-07, PLAYBOOK §4.8 (ConfirmService), Module M1.
describe('ConfirmService', () => {
  let service: ConfirmService;
  let confirmation: {
    confirm: ReturnType<typeof vi.fn>;
    close: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    confirmation = { confirm: vi.fn(), close: vi.fn() };
    TestBed.configureTestingModule({
      providers: [ConfirmService, { provide: ConfirmationService, useValue: confirmation }],
    });
    service = TestBed.inject(ConfirmService);
  });

  it('resolves true when the user accepts', async () => {
    confirmation.confirm.mockImplementation((options: ConfirmationLike) => {
      options.accept?.();
      return confirmation;
    });

    const answer = await service.confirm({
      header: 'Удалить сотрудника?',
      message: 'Это действие нельзя отменить.',
      acceptLabel: 'Удалить',
    });

    expect(answer).toBe(true);
    const options = confirmation.confirm.mock.calls[0][0] as ConfirmationLike;
    expect(options.header).toBe('Удалить сотрудника?');
    expect(options.message).toBe('Это действие нельзя отменить.');
    expect(options.acceptLabel).toBe('Удалить');
  });

  it('resolves false when the user rejects', async () => {
    confirmation.confirm.mockImplementation((options: ConfirmationLike) => {
      options.reject?.();
      return confirmation;
    });

    const answer = await service.confirm({ header: 'Отмена', message: 'Точно?' });

    expect(answer).toBe(false);
  });

  it('marks destructive confirmations with the danger button style', async () => {
    confirmation.confirm.mockImplementation((options: ConfirmationLike) => {
      options.accept?.();
      return confirmation;
    });

    await service.confirm({
      header: 'Списать инвентарь?',
      message: 'Действие необратимо.',
      destructive: true,
    });

    const options = confirmation.confirm.mock.calls[0][0] as ConfirmationLike;
    expect(options.acceptButtonStyleClass).toContain('p-button-danger');
  });

  it('never calls window.confirm/alert/prompt', async () => {
    const windowConfirm = vi.spyOn(window, 'confirm');
    confirmation.confirm.mockImplementation((options: ConfirmationLike) => {
      options.accept?.();
      return confirmation;
    });

    await service.confirm({ header: 'Тест', message: 'Тест' });

    expect(windowConfirm).not.toHaveBeenCalled();
  });
});
