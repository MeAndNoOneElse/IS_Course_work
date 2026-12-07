/**
 * Ahead-only harness for M2/M3 page specs.
 *
 * These files are intentionally staged outside `src` until the module starts.
 * When a module is moved into `src`, move this helper to
 * `src/testing/ahead-page-harness.ts` and adjust the two relative imports below.
 */
import { Component, Type } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { API_BASE_URL } from '@core/config/api-base-url.token';
import {
  provideTestProviders,
  type TestProvider,
} from './test-providers';
import {
  inventoryTypeFixture,
  spotFixture,
  stockSummaryFixture,
} from './fixtures';

export const AHEAD_API = 'http://api.test/api';

@Component({ standalone: true, template: '' })
export class AheadDummyPage {}

export function provideAheadProviders(overrides: TestProvider[] = []): TestProvider[] {
  return provideTestProviders([{ provide: API_BASE_URL, useValue: AHEAD_API }, ...overrides]);
}

export function createPage<T>(
  component: Type<T>,
  overrides: TestProvider[] = [],
): ComponentFixture<T> {
  TestBed.configureTestingModule({
    imports: [component],
    providers: provideAheadProviders(overrides),
  });
  const fixture = TestBed.createComponent(component);
  fixture.detectChanges();
  return fixture;
}

export function rootText(fixture: ComponentFixture<unknown>): string {
  return (fixture.nativeElement as HTMLElement).textContent ?? '';
}

export function byControl(root: HTMLElement, controlName: string): HTMLElement | null {
  return root.querySelector<HTMLElement>(
    `[formcontrolname="${controlName}"], [ng-reflect-name="${controlName}"]`,
  );
}

export function innerInput(host: Element | null): HTMLInputElement | HTMLTextAreaElement | null {
  if (!host) {
    return null;
  }
  if (host instanceof HTMLInputElement || host instanceof HTMLTextAreaElement) {
    return host;
  }
  return host.querySelector<HTMLInputElement | HTMLTextAreaElement>('input, textarea');
}

export function setInput(
  input: HTMLInputElement | HTMLTextAreaElement | null,
  value: string,
): void {
  if (!input) {
    return;
  }
  input.value = value;
  input.dispatchEvent(new Event('input', { bubbles: true }));
  input.dispatchEvent(new Event('change', { bubbles: true }));
  input.dispatchEvent(new Event('blur', { bubbles: true }));
}

export function setField(
  root: HTMLElement,
  controlName: string,
  value: string,
): void {
  setInput(innerInput(byControl(root, controlName)), value);
}

export function findButtonByText(
  root: ParentNode,
  text: string,
): HTMLButtonElement | null {
  const buttons = Array.from(root.querySelectorAll<HTMLButtonElement>('button'));
  return (
    buttons.find((button) => (button.textContent ?? '').trim().includes(text)) ?? null
  );
}

export function bodyRoot(): HTMLElement {
  return document.body;
}

export function clickButtonByText(root: ParentNode, text: string): void {
  const button = findButtonByText(root, text);
  if (!button) {
    throw new Error(`Button "${text}" not found`);
  }
  button.click();
}

export function findRowByText(
  root: HTMLElement,
  text: string,
): HTMLElement | null {
  const rows = Array.from(root.querySelectorAll<HTMLElement>('tr, [role="row"], .gp-card'));
  return rows.find((row) => (row.textContent ?? '').includes(text)) ?? null;
}

export function choosePrimeOption(
  fixture: ComponentFixture<unknown>,
  controlName: string,
  optionText: string,
): void {
  const root = fixture.nativeElement as HTMLElement;
  const host = byControl(root, controlName);
  if (!host) {
    throw new Error(`Control "${controlName}" not found`);
  }

  if (host instanceof HTMLSelectElement) {
    const option = Array.from(host.options).find((item) =>
      (item.textContent ?? '').trim().includes(optionText),
    );
    if (option) {
      host.value = option.value;
      host.dispatchEvent(new Event('change', { bubbles: true }));
      fixture.detectChanges();
      return;
    }
  }

  host.click();
  fixture.detectChanges();

  const options = Array.from(
    document.body.querySelectorAll<HTMLElement>(
      '[role="option"], .p-select-option, .p-dropdown-item, li',
    ),
  );
  const option = options.find((item) => (item.textContent ?? '').trim().includes(optionText));
  if (!option) {
    throw new Error(`Option "${optionText}" not found`);
  }
  option.click();
  fixture.detectChanges();
}

export function flushDictionaries(
  http: HttpTestingController,
  options: {
    spots?: ReturnType<typeof spotFixture>[];
    types?: ReturnType<typeof inventoryTypeFixture>[];
    stock?: ReturnType<typeof stockSummaryFixture>[];
  } = {},
): void {
  const spots = options.spots ?? [spotFixture()];
  const types = options.types ?? [inventoryTypeFixture()];
  const stock = options.stock ?? [stockSummaryFixture()];

  http.match((request) => request.url === `${AHEAD_API}/spots`).forEach((req) => req.flush(spots));
  http
    .match((request) => request.url === `${AHEAD_API}/inventory-types`)
    .forEach((req) => req.flush(types));
  http
    .match((request) => request.url === `${AHEAD_API}/stock-summary`)
    .forEach((req) => req.flush(stock));
}
