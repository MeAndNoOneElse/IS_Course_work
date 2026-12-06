import {
  Component,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RU } from '@core/i18n/ru';
import { ENUM_LABELS } from '@core/i18n/enum-labels';
import type { RepairRequest, RepairUpdateRequest } from '@models/repair.model';
import type { RepairCenter } from '@models/catalog.model';
import type { RequestStatus } from '@models/enums';

/**
 * Форма решения по заявке (U012, FR-UI-REP-02, FR-UI-REP-04).
 * Форма не вызывает API: PATCH выполняет страница через `RepairDetailStore.update`.
 */
@Component({
  selector: 'gp-repair-update-form',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './repair-update-form.html',
  styleUrl: './repair-update-form.scss',
})
export class RepairUpdateForm implements OnInit {
  readonly repair = input.required<RepairRequest>();
  readonly repairCenters = input.required<RepairCenter[]>();

  /** PATCH-запрос сформирован; страница выполняет его и обрабатывает ошибки. */
  readonly submitUpdate = output<RepairUpdateRequest>();
  readonly cancelled = output<void>();

  protected readonly ru = RU;
  protected readonly requestStatusLabels = ENUM_LABELS.requestStatus;

  private readonly fb = inject(FormBuilder);

  /** Допустимые переходы: PENDING→IN_PROGRESS, PENDING→CANCELLED, IN_PROGRESS→CANCELLED. */
  protected readonly statusOptions = signal<RequestStatus[]>([]);

  protected readonly form = this.fb.nonNullable.group({
    repairCenterId: this.fb.nonNullable.control<number | null>(null),
    price: this.fb.nonNullable.control<number>(0, [Validators.required, Validators.min(0)]),
    status: this.fb.nonNullable.control<RequestStatus | null>(null),
  });

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly isCompletedOrCancelled = computed(() => {
    const status = this.repair().status;
    return status === 'COMPLETED' || status === 'CANCELLED';
  });

  ngOnInit(): void {
    this.statusOptions.set(this.allowedStatuses(this.repair().status));
    const repair = this.repair();
    this.form.patchValue(
      {
        repairCenterId: repair.repairCenterId ?? null,
        price: repair.price,
        status: null,
      },
      { emitEvent: false },
    );
  }

  protected get changed(): boolean {
    const value = this.form.getRawValue();
    const repair = this.repair();
    return (
      (value.repairCenterId ?? null) !== (repair.repairCenterId ?? null) ||
      value.price !== repair.price ||
      (value.status ?? null) !== null
    );
  }

  protected close(): void {
    this.cancelled.emit();
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    this.errorMessage.set(null);

    if (this.isCompletedOrCancelled()) {
      this.errorMessage.set('Заявка уже закрыта');
      return;
    }
    if (!this.changed) {
      this.errorMessage.set('Измените хотя бы одно поле');
      return;
    }
    if (this.form.invalid || this.submitting()) {
      return;
    }

    const value = this.form.getRawValue();
    this.submitUpdate.emit({
      repairCenterId: value.repairCenterId ?? undefined,
      price: value.price,
      status: (value.status ?? undefined) as RequestStatus | undefined,
    });
  }

  private allowedStatuses(current: RequestStatus): RequestStatus[] {
    if (current === 'PENDING') {
      return ['IN_PROGRESS', 'CANCELLED'];
    }
    if (current === 'IN_PROGRESS') {
      return ['CANCELLED'];
    }
    return [];
  }
}
