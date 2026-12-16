import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { fetchIndices } from '../api';

import Topbar from './Topbar';
import { useAuth } from '../auth/AuthProvider';

vi.mock('../auth/AuthProvider', () => ({ useAuth: vi.fn() }));
vi.mock('../api', async importOriginal => ({ ...(await importOriginal()), fetchIndices: vi.fn(() => Promise.resolve(null)) }));

function baseProps(overrides = {}) {
  return {
    meta: {}, facets: {}, sitioFiltro: '', rubroFiltro: '',
    onSitioChange: vi.fn(), onRubroChange: vi.fn(), onReScrape: vi.fn(),
    gymrat: false, onGymratToggle: vi.fn(),
    ...overrides,
  };
}

describe('Topbar — canScrape gates the "nuevo scraping" button (design D6)', () => {
  it('omits the button entirely (not disabled) when canScrape is false', () => {
    useAuth.mockReturnValue({ identity: { username: 'valeria', roles: ['VIEWER'] }, logout: vi.fn() });

    render(<Topbar {...baseProps({ canScrape: false })} />);

    expect(screen.queryByText(/nuevo scraping/i)).not.toBeInTheDocument();
  });

  it('defaults to hidden when canScrape is not passed at all — fails closed, not open', () => {
    useAuth.mockReturnValue({ identity: { username: 'valeria', roles: ['VIEWER'] }, logout: vi.fn() });

    render(<Topbar {...baseProps()} />);

    expect(screen.queryByText(/nuevo scraping/i)).not.toBeInTheDocument();
  });

  it('renders the button when canScrape is true', () => {
    useAuth.mockReturnValue({ identity: { username: 'admin', roles: ['ADMIN'] }, logout: vi.fn() });

    render(<Topbar {...baseProps({ canScrape: true })} />);

    expect(screen.getByText(/nuevo scraping/i)).toBeInTheDocument();
  });
});

describe('Topbar — user menu + logout (5.11 / 7.5)', () => {
  it('shows the current username', () => {
    useAuth.mockReturnValue({ identity: { username: 'valeria', roles: ['VIEWER'] }, logout: vi.fn() });

    render(<Topbar {...baseProps()} />);

    expect(screen.getByText('valeria')).toBeInTheDocument();
  });

  it('choosing "Cerrar sesión" calls the shared authSession logout path — no second implementation', async () => {
    const user = userEvent.setup();
    const logout = vi.fn();
    useAuth.mockReturnValue({ identity: { username: 'valeria', roles: ['VIEWER'] }, logout });

    render(<Topbar {...baseProps()} />);
    await user.click(screen.getByRole('button', { name: /sesión de valeria/i }));
    await user.click(await screen.findByText('Cerrar sesión'));

    expect(logout).toHaveBeenCalledTimes(1);
  });

  it('renders nothing for the user control when there is no identity', () => {
    useAuth.mockReturnValue({ identity: null, logout: vi.fn() });

    render(<Topbar {...baseProps()} />);

    expect(screen.queryByRole('button', { name: /sesión de/i })).not.toBeInTheDocument();
  });
});

describe('Topbar — ML banner renders from the mlBanner prop (perf/dedupe-load-requests)', () => {
  it('shows accuracy and refined count once a text model exists', () => {
    useAuth.mockReturnValue({ identity: { username: 'valeria', roles: ['VIEWER'] }, logout: vi.fn() });

    render(<Topbar {...baseProps({
      mlBanner: { st: { mlRefinadas: 42 }, ml: { hasTextModel: true, textMeta: { accuracy: 0.873 } } },
    })} />);

    expect(screen.getByText(/87\.3% acc/)).toBeInTheDocument();
    expect(screen.getByText(/42 ref\./)).toBeInTheDocument();
  });

  it('falls back to "ML estadístico" when there is no text model yet', () => {
    useAuth.mockReturnValue({ identity: { username: 'valeria', roles: ['VIEWER'] }, logout: vi.fn() });

    render(<Topbar {...baseProps({ mlBanner: { st: {}, ml: { hasTextModel: false } } })} />);

    expect(screen.getByText(/ML estadístico/)).toBeInTheDocument();
  });

  it('renders no banner at all while the caller has not resolved it yet', () => {
    useAuth.mockReturnValue({ identity: { username: 'valeria', roles: ['VIEWER'] }, logout: vi.fn() });

    render(<Topbar {...baseProps()} />);

    expect(screen.queryByText(/ML estadístico/)).not.toBeInTheDocument();
    expect(screen.queryByText(/acc ·/)).not.toBeInTheDocument();
  });
});

describe('Topbar — no per-site chip row', () => {
  it('renders no site, "Todas" or Gym chips even when the catalog has sites and gym products', () => {
    useAuth.mockReturnValue({ identity: { username: 'valeria', roles: ['VIEWER'] }, logout: vi.fn() });

    render(<Topbar {...baseProps({
      meta: { total: 30, marcas: { Fuark: 12, Sporting: 18 } },
      facets: { gymratCount: 5 },
    })} />);

    expect(screen.queryByRole('button', { name: /Fuark/ })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Sporting/ })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^Todas/ })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Gym/ })).not.toBeInTheDocument();
  });
});

describe('Topbar — brand', () => {
  it('shows the Scrappy mark and name', () => {
    const { container } = render(<Topbar {...baseProps()} />);
    expect(screen.getByText('Scrappy')).toBeInTheDocument();
    expect(container.querySelector('img[src$="favicon.svg"]')).not.toBeNull();
  });
});

describe('Topbar — indices indicator', () => {
  const indices = {
    ipc: { confianza: 'observado', variacionMensual: 1.5, ultimaFecha: '2026-11-30', ultimos: [] },
    usd: { confianza: 'observado', ultimoValor: 1650, variacionMensual: 4.8, ultimaFecha: '2026-12-16', ultimos: [] },
  };

  it('keeps the indicator outside the widgets that hide under 768px, and does not let it shrink', async () => {
    useAuth.mockReturnValue({ identity: { username: 'valeria', roles: ['VIEWER'] }, logout: vi.fn() });
    fetchIndices.mockResolvedValueOnce(indices);

    render(<Topbar {...baseProps()} />);

    const boton = await screen.findByRole('button', { name: /Ver detalle$/ });
    expect(boton.closest('.topbar-meta')).toBeNull();
    expect(boton).toHaveClass('idx-btn');
  });

  it('draws nothing when the indices cannot be read', async () => {
    useAuth.mockReturnValue({ identity: { username: 'valeria', roles: ['VIEWER'] }, logout: vi.fn() });
    fetchIndices.mockRejectedValueOnce(new Error('down'));

    render(<Topbar {...baseProps()} />);

    await screen.findByText('valeria');
    expect(screen.queryByRole('button', { name: /Ver detalle$/ })).toBeNull();
    expect(document.querySelector('.idx-esqueleto')).toBeNull();
  });
});
