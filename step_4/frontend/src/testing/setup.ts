/**
 * Global Vitest/jsdom setup for the Angular unit-test builder.
 *
 * Registered through `angular.json` -> `test.options.setupFiles`.
 * This file must stay independent of `src/app/**` so the workspace remains
 * testable while feature modules are being implemented.
 */
import { afterEach, vi } from 'vitest';

const DETERMINISTIC_UUID = '00000000-0000-4000-8000-000000000000';

function createMediaQueryList(query: string): MediaQueryList {
  return {
    matches: false,
    media: query,
    onchange: null,
    addListener: vi.fn(),
    removeListener: vi.fn(),
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
    dispatchEvent: vi.fn(() => false),
  } as unknown as MediaQueryList;
}

class ResizeObserverMock {
  observe(): void {}
  unobserve(): void {}
  disconnect(): void {}
}

class IntersectionObserverMock {
  readonly root = null;
  readonly rootMargin = '0px';
  readonly thresholds: readonly number[] = [0];

  observe(): void {}
  unobserve(): void {}
  disconnect(): void {}
  takeRecords(): IntersectionObserverEntry[] {
    return [];
  }
}

function create2dContext(canvas: HTMLCanvasElement): CanvasRenderingContext2D {
  const noop = (): void => {};
  const gradient = { addColorStop: noop } as unknown as CanvasGradient;

  const context: Record<string, unknown> = {
    canvas,

    // State / paths
    save: noop,
    restore: noop,
    beginPath: noop,
    closePath: noop,
    moveTo: noop,
    lineTo: noop,
    bezierCurveTo: noop,
    quadraticCurveTo: noop,
    arc: noop,
    arcTo: noop,
    ellipse: noop,
    rect: noop,
    roundRect: noop,
    fill: noop,
    stroke: noop,
    clip: noop,
    fillRect: noop,
    strokeRect: noop,
    clearRect: noop,
    fillText: noop,
    strokeText: noop,
    translate: noop,
    rotate: noop,
    scale: noop,
    transform: noop,
    setTransform: noop,
    resetTransform: noop,
    setLineDash: noop,
    getLineDash: () => [] as number[],
    drawImage: noop,

    createLinearGradient: () => gradient,
    createRadialGradient: () => gradient,
    createConicGradient: () => gradient,
    createPattern: () => null,

    measureText: () => ({
      width: 10,
      actualBoundingBoxAscent: 10,
      actualBoundingBoxDescent: 2,
      actualBoundingBoxLeft: 0,
      actualBoundingBoxRight: 10,
    }),
    getImageData: () => ({
      data: new Uint8ClampedArray(4),
      width: 1,
      height: 1,
    }),
    putImageData: noop,
    getTransform: () => ({ a: 1, b: 0, c: 0, d: 1, e: 0, f: 0 }),
    isPointInPath: () => false,
    isPointInStroke: () => false,

    // Common style properties written by Chart.js
    font: '12px sans-serif',
    fillStyle: '#000000',
    strokeStyle: '#000000',
    lineWidth: 1,
    globalAlpha: 1,
    textAlign: 'left',
    textBaseline: 'alphabetic',
    lineCap: 'butt',
    lineJoin: 'miter',
    shadowBlur: 0,
    shadowColor: 'transparent',
    shadowOffsetX: 0,
    shadowOffsetY: 0,
  };

  return context as unknown as CanvasRenderingContext2D;
}

// --- Media queries (PrimeNG/CDK responsive behaviour) -----------------------
Object.defineProperty(window, 'matchMedia', {
  configurable: true,
  writable: true,
  value: vi.fn((query: string) => createMediaQueryList(query)),
});

// --- Layout / canvas browser APIs ------------------------------------------
Object.defineProperty(HTMLCanvasElement.prototype, 'getContext', {
  configurable: true,
  writable: true,
  value: function (this: HTMLCanvasElement, contextId: string): RenderingContext | null {
    return contextId === '2d' ? create2dContext(this) : null;
  },
});

Object.defineProperty(HTMLCanvasElement.prototype, 'toDataURL', {
  configurable: true,
  writable: true,
  value: () => 'data:image/png;base64,',
});

Object.defineProperty(URL, 'createObjectURL', {
  configurable: true,
  writable: true,
  value: vi.fn(() => 'blob:gp-test-object-url'),
});

Object.defineProperty(URL, 'revokeObjectURL', {
  configurable: true,
  writable: true,
  value: vi.fn(),
});

Object.defineProperty(window, 'scrollTo', {
  configurable: true,
  writable: true,
  value: vi.fn(),
});

(globalThis as unknown as { ResizeObserver: typeof ResizeObserver }).ResizeObserver =
  ResizeObserverMock as unknown as typeof ResizeObserver;

(globalThis as unknown as { IntersectionObserver: typeof IntersectionObserver }).IntersectionObserver =
  IntersectionObserverMock as unknown as typeof IntersectionObserver;

// --- Deterministic crypto ---------------------------------------------------
try {
  Object.defineProperty(globalThis.crypto, 'randomUUID', {
    configurable: true,
    value: () => DETERMINISTIC_UUID,
  });
} catch {
  // Some runtimes expose a non-configurable randomUUID; keep tests deterministic.
  vi.spyOn(globalThis.crypto, 'randomUUID').mockReturnValue(DETERMINISTIC_UUID);
}

// --- Per-test cleanup -------------------------------------------------------
afterEach(() => {
  document.body.innerHTML = '';
  localStorage.clear();
  vi.useRealTimers();
  vi.restoreAllMocks();
});

export { DETERMINISTIC_UUID };
