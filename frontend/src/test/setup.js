import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach, vi } from 'vitest';

import { resetSession } from '../lib/authSession';

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  resetSession();
});

const TEST_CHART_SIZE = { width: 800, height: 300 };

if (globalThis.ResizeObserver === undefined) {
  globalThis.ResizeObserver = class {
    constructor(callback) { this.callback = callback; }
    observe(target) {
      this.callback([{ target, contentRect: { ...TEST_CHART_SIZE, top: 0, left: 0 } }], this);
    }
    unobserve() { }
    disconnect() { }
  };
}

if (globalThis.IntersectionObserver === undefined) {
  globalThis.IntersectionObserver = class {
    observe() { }
    unobserve() { }
    disconnect() { }
  };
}

if (!HTMLElement.prototype.getBoundingClientRect.__chartStub) {
  const stub = function () {
    return { ...TEST_CHART_SIZE, top: 0, left: 0, right: TEST_CHART_SIZE.width,
             bottom: TEST_CHART_SIZE.height, x: 0, y: 0, toJSON: () => ({}) };
  };
  stub.__chartStub = true;
  HTMLElement.prototype.getBoundingClientRect = stub;
}
