import {
  Component,
  effect,
  input,
  output,
} from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
} from '@angular/forms';

import { DateUtil } from '@core/util/date.util';
import type { InventoryType, Spot } from '@models/catalog.model';

import type { SearchQuery } from '../search.store';

type SearchField = 'spotId' | 'typeId' | 'size' | 'start' | 'end';
type SearchFormGroup = FormGroup<{
  spotId: FormControl<number | null>;
  typeId: FormControl<number | null>;
  size: FormControl<number | null>;
  start: FormControl<string>;
  end: FormControl<string>;
}>;

const EMPTY_MESSAGE = 'Обязательное поле';
const END_AFTER_START_MESSAGE = 'Время окончания должно быть позже начала';
const START_IN_PAST_MESSAGE = 'Время начала не может быть в прошлом';

function startNotPast(control: AbstractControl): ValidationErrors | null {
  const value: unknown = control.value;
  if (typeof value !== 'string' || value.length === 0) {
    return null;
  }
  const date = DateUtil.parseApiDateTime(value);
  if (!date) {
    return { invalidDate: true };
  }
  return date.getTime() < Date.now() ? { startInPast: true } : null;
}

function endAfterStart(group: AbstractControl): ValidationErrors | null {
  const startValue: unknown = group.get('start')?.value;
  const endValue: unknown = group.get('end')?.value;
  if (typeof startValue !== 'string' || typeof endValue !== 'string') {
    return null;
  }
  if (startValue.length === 0 || endValue.length === 0) {
    return null;
  }
  const start = DateUtil.parseApiDateTime(startValue);
  const end = DateUtil.parseApiDateTime(endValue);
  if (!start || !end) {
    return null;
  }
  return end.getTime() > start.getTime() ? null : { endBeforeStart: true };
}

function toInputValue(value: string | null): string {
  return value ? value.slice(0, 16) : '';
}

function toNumber(value: number | null): number | null {
  return typeof value === 'number' && Number.isFinite(value) ? value : null;
}

/**
 * fixes #11: все поля поиска необязательны; fixes #12: размер — числовое поле.
 * Дата-подсказка размеров остаётся (datalist из `GET /spots/{id}/sizes`).
 */
@Component({
  selector: 'gp-search-form',
  standalone: true,
  imports: [ReactiveFormsModule],
  templateUrl: './search-form.html',
  styleUrl: './search-form.scss',
})
export class SearchForm {
  readonly spots = input.required<Spot[]>();
  readonly types = input.required<InventoryType[]>();
  readonly sizes = input.required<number[]>();
  readonly loadingDictionaries = input(false);
  readonly loadingSizes = input(false);
  readonly query = input.required<SearchQuery>();

  // eslint-disable-next-line @angular-eslint/no-output-native -- PLAYBOOK §8 M3 contract name
  readonly search = output<SearchQuery>();
  // eslint-disable-next-line @angular-eslint/no-output-native -- PLAYBOOK §8 M3 contract name
  readonly reset = output<void>();
  readonly spotChange = output<number | null>();
  readonly typeChange = output<number | null>();
  /** fixes #2: динамический поиск — emitting при любом изменении полей. */
  readonly queryChange = output<SearchQuery>();

  protected readonly form: SearchFormGroup = new FormGroup(
    {
      spotId: new FormControl<number | null>(null),
      typeId: new FormControl<number | null>(null),
      size: new FormControl<number | null>(null),
      start: new FormControl('', {
        nonNullable: true,
        validators: [startNotPast],
      }),
      end: new FormControl('', { nonNullable: true }),
    },
    { validators: [endAfterStart] },
  );

  protected readonly emptyMessage = EMPTY_MESSAGE;
  protected readonly endAfterStartMessage = END_AFTER_START_MESSAGE;
  protected readonly startInPastMessage = START_IN_PAST_MESSAGE;

  private previousQuery: SearchQuery | null = null;

  constructor() {
    effect(() => {
      const query = this.query();
      const previous = this.previousQuery;

      if (!previous || previous.spotId !== query.spotId) {
        this.form.controls.spotId.setValue(toNumber(query.spotId), { emitEvent: false });
      }
      if (!previous || previous.typeId !== query.typeId) {
        this.form.controls.typeId.setValue(toNumber(query.typeId), { emitEvent: false });
      }
      if (!previous || previous.size !== query.size) {
        this.form.controls.size.setValue(toNumber(query.size), { emitEvent: false });
      }
      if (!previous || previous.start !== query.start) {
        this.form.controls.start.setValue(toInputValue(query.start), { emitEvent: false });
      }
      if (!previous || previous.end !== query.end) {
        this.form.controls.end.setValue(toInputValue(query.end), { emitEvent: false });
      }

      this.previousQuery = {
        spotId: toNumber(query.spotId),
        typeId: toNumber(query.typeId),
        size: toNumber(query.size),
        start: query.start,
        end: query.end,
      };
    });

    this.form.controls.spotId.valueChanges.subscribe((value) => {
      this.spotChange.emit(value);
    });

    this.form.controls.typeId.valueChanges.subscribe((value) => {
      this.form.controls.size.setValue(null, { emitEvent: false });
      this.typeChange.emit(value);
    });

    // fixes #2: динамический поиск — emitting queryChange при любом изменении полей.
    this.form.valueChanges.subscribe(() => {
      const value = this.form.getRawValue();
      const query: SearchQuery = {
        spotId: toNumber(value.spotId),
        typeId: toNumber(value.typeId),
        size: toNumber(value.size),
        start: DateUtil.toApiDateTime(value.start),
        end: DateUtil.toApiDateTime(value.end),
      };
      this.queryChange.emit(query);
    });
  }

  protected isInvalid(field: SearchField): boolean {
    const control = this.form.controls[field];
    return control.invalid && control.touched;
  }

  protected fieldError(field: SearchField): string | null {
    const control = this.form.controls[field];
    if (!control.invalid || !control.touched) {
      return null;
    }
    if (control.hasError('required')) {
      return EMPTY_MESSAGE;
    }
    if (field === 'start' && control.hasError('startInPast')) {
      return START_IN_PAST_MESSAGE;
    }
    return null;
  }

  protected showEndAfterStart(): boolean {
    const { start, end } = this.form.controls;
    return this.form.hasError('endBeforeStart') && (start.touched || end.touched);
  }

  protected get selectedTypeId(): number | null {
    return this.form.controls.typeId.value;
  }

  protected isSearchDisabled(): boolean {
    if (this.loadingDictionaries()) {
      return true;
    }
    if (this.loadingSizes()) {
      return true;
    }
    return false;
  }

  protected submit(): void {
    this.form.markAllAsTouched();

    if (this.form.invalid) {
      return;
    }

    const value = this.form.getRawValue();
    const query: SearchQuery = {
      spotId: toNumber(value.spotId),
      typeId: toNumber(value.typeId),
      size: toNumber(value.size),
      start: DateUtil.toApiDateTime(value.start),
      end: DateUtil.toApiDateTime(value.end),
    };
    this.search.emit(query);
  }

  protected resetForm(): void {
    this.reset.emit();
  }
}
