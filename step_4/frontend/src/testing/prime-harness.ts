/**
 * Small PrimeNG overlay helpers. PrimeNG appends overlays (dialogs, drawers,
 * toasts) to `document.body`, so specs should query the body for them.
 */
export function queryDialog(): HTMLElement | null {
  return document.body.querySelector<HTMLElement>('.p-dialog');
}

export function queryToastMessages(): string[] {
  return Array.from(document.body.querySelectorAll<HTMLElement>('.p-toast-message-text')).map(
    (element) => element.textContent?.trim() ?? '',
  );
}

export function clickByText(root: HTMLElement, text: string): void {
  const candidates = Array.from(root.querySelectorAll<HTMLElement>('button, a, [role="button"]'));
  const target = candidates.find((element) => (element.textContent ?? '').trim().includes(text));
  if (!target) {
    throw new Error(`Element with text "${text}" not found`);
  }
  target.click();
}

export function setInputValue(input: HTMLInputElement | HTMLTextAreaElement, value: string): void {
  input.value = value;
  input.dispatchEvent(new Event('input', { bubbles: true }));
  input.dispatchEvent(new Event('change', { bubbles: true }));
}

export function selectOption(select: HTMLElement, label: string): void {
  const options = Array.from(select.querySelectorAll<HTMLElement>('[role="option"], option'));
  const target = options.find((option) => (option.textContent ?? '').trim() === label);
  if (!target) {
    throw new Error(`Option "${label}" not found`);
  }
  target.click();
}
