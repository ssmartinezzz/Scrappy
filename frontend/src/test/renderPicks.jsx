import { render } from '@testing-library/react';
import { vi } from 'vitest';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';

import PicksPanel from '@/components/PicksPanel';

function Ruta() {
  return <output data-testid="ruta">{useLocation().pathname}</output>;
}

export function renderPicks(ruta = '/picks', props = {}) {
  return render(
    <MemoryRouter initialEntries={[ruta]}>
      <Routes>
        <Route path="/picks/*" element={<><PicksPanel {...props} /><Ruta /></>} />
      </Routes>
    </MemoryRouter>
  );
}

export function simularNavegadorDePicks() {
  window.matchMedia = vi.fn().mockImplementation(query => ({
    matches: true, media: query, addEventListener: vi.fn(), removeEventListener: vi.fn(),
    addListener: vi.fn(), removeListener: vi.fn(),
  }));
  window.IntersectionObserver = class {
    constructor(cb) { this.cb = cb; }
    observe() { this.cb([{ isIntersecting: true }]); }
    disconnect = vi.fn();
  };
}
