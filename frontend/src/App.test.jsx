import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, useLocation } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import './components/AgentChatPanel';
import App from './App';
import { resetSession } from './lib/authSession';

function refreshRejected() {
  return { ok: false, status: 401, json: async () => ({ error: { code: 'refresh_invalido', message: '' } }) };
}

function renderApp(initialPath = '/catalogo') {
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
      <App />
    </MemoryRouter>,
  );
}

beforeEach(() => {
  resetSession();
});

afterEach(() => {
  resetSession();
});

function jsonResponse(body, init = {}) {
  return { ok: true, status: 200, json: async () => body, ...init };
}

function ok(data, page) {
  return jsonResponse(page ? { data, page } : { data });
}

function refreshOk() {
  return jsonResponse({ data: { accessToken: 'tok', csrfNonce: 'nonce', expiresIn: 900, tokenType: 'Bearer' } });
}

function meWithRoles(roles) {
  return ok({ username: roles.includes('ADMIN') ? 'admin' : 'viewer', roles });
}

const SIN_INTERRUMPIDA = { hayInterrumpida: false };

const CON_INTERRUMPIDA = {
  hayInterrumpida: true,
  uuid: '4f1a2b3c-0000-4000-8000-000000000001',
  startedAt: '2026-08-24T18:20:00.049704Z',
  soloFaltaLaPasadaFinal: false,
  atendidos: ['freres', 'vcp'],
  pendientes: ['entreno'],
  salteados: [],
};

function authedRouter({
  roles, tieneData = false,
  status = tieneData ? 'DONE' : 'IDLE',
  interrumpida = SIN_INTERRUMPIDA,
}) {
  return vi.fn().mockImplementation((url) => {
    const u = String(url);
    if (u.includes('/api/auth/refresh')) return Promise.resolve(refreshOk());
    if (u.includes('/api/auth/me')) return Promise.resolve(meWithRoles(roles));
    if (u.includes('/api/events')) return new Promise(() => {});
    if (u.includes('/api/status')) return Promise.resolve(ok({ tieneData, status, mensaje: '' }));
    if (u.includes('/api/scrape/interrupted')) return Promise.resolve(ok(interrumpida));
    if (u.includes('/api/sitios')) return Promise.resolve(ok({ base: [], extras: [] }));
    if (u.includes('/api/outfits/saved')) return Promise.resolve(ok([]));
    if (u.includes('/api/pcs/saved')) return Promise.resolve(ok([]));
    if (u.includes('/api/ml/estado')) return Promise.resolve(ok({ training: { running: false } }));
    if (u.includes('/api/ml/resultado')) return Promise.resolve(ok({ running: false, done: false }));
    if (u.includes('/api/indices')) return Promise.resolve(ok({ ipc: {}, usd: {}, actualizado: null }));
    if (u.includes('/api/agent/models')) return Promise.resolve(ok({ models: [] }));
    if (u.includes('/api/tendencias')) return Promise.resolve(ok({}));
    if (u.includes('/api/favoritos')) return Promise.resolve(ok([]));
    if (u.includes('/api/facets')) return Promise.resolve(ok({}));
    if (u.includes('/api/data')) return Promise.resolve(ok({ productos: [], meta: {} }, { number: 0, size: 24, total: 0, totalPages: 0 }));
    throw new Error(`unexpected fetch in role-awareness test: ${u}`);
  });
}

describe('App — role-aware UI, hidden not disabled (design D6, spec frontend-role-awareness)', () => {
  it('a VIEWER sees no Cronjobs nav item, no "nuevo scraping" button, and no agent chat FAB', async () => {
    global.fetch = authedRouter({ roles: ['VIEWER'] });

    renderApp('/catalogo');

    expect(await screen.findByText('Catálogo')).toBeInTheDocument();
    expect(screen.queryByText('Cronjobs')).not.toBeInTheDocument();
    expect(screen.queryByText(/nuevo scraping/i)).not.toBeInTheDocument();
    expect(screen.queryByTitle('Ask Agent')).not.toBeInTheDocument();
  });

  it('an ADMIN sees the Cronjobs nav item, the "nuevo scraping" button, and the agent chat FAB', async () => {
    global.fetch = authedRouter({ roles: ['ADMIN'] });

    renderApp('/catalogo');

    expect(await screen.findByText('Catálogo')).toBeInTheDocument();
    expect(screen.getByText('Cronjobs')).toBeInTheDocument();
    expect(screen.getByText(/nuevo scraping/i)).toBeInTheDocument();
    expect(await screen.findByTitle('Ask Agent')).toBeInTheDocument();
  });

  it('a VIEWER deep-linking to /cronjobs renders AccessDenied at that URL — never a redirect', async () => {
    global.fetch = authedRouter({ roles: ['VIEWER'] });

    renderApp('/cronjobs');

    expect(await screen.findByRole('alert')).toBeInTheDocument();
    expect(screen.getByText(/acceso denegado/i)).toBeInTheDocument();
  });

  it('an old /grupos link redirects to /catalogo', async () => {
    global.fetch = authedRouter({ roles: ['VIEWER'] });
    function Ruta() { return <output data-testid="ruta">{useLocation().pathname}</output>; }

    render(
      <MemoryRouter initialEntries={['/grupos']}>
        <App />
        <Ruta />
      </MemoryRouter>,
    );

    await waitFor(() => expect(screen.getByTestId('ruta')).toHaveTextContent(/^\/catalogo$/));
  });

  it('an ADMIN deep-linking to /cronjobs sees the real page, not AccessDenied', async () => {
    global.fetch = vi.fn().mockImplementation((url) => {
      const u = String(url);
      if (u.includes('/api/cron')) return Promise.resolve(ok([]));
      return authedRouter({ roles: ['ADMIN'] })(url);
    });

    renderApp('/cronjobs');

    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument());
  });

  it.each([['VIEWER'], ['ADMIN']])(
    'a %s deep-linking to /apidocs sees the console, not AccessDenied',
    async (rol) => {
      global.fetch = vi.fn().mockImplementation((url) => {
        const u = String(url);
        if (u.includes('/api/openapi.yaml')) {
          return Promise.resolve({ ok: true, status: 200, text: async () => 'openapi: 3.1.0\npaths: {}\n' });
        }
        return authedRouter({ roles: [rol] })(url);
      });

      renderApp('/apidocs');

      await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument());
    },
  );

  it('a non-ADMIN landing on /splash (no data yet) sees the empty state, not a scrape button', async () => {
    global.fetch = authedRouter({ roles: ['VIEWER'], tieneData: false });

    renderApp('/splash');

    expect(await screen.findByText(/todavía no hay datos/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Iniciar' })).not.toBeInTheDocument();
  });
});

describe('App — a fresh install with no data still knows its ADMIN is an ADMIN', () => {
  it('an ADMIN landing on /splash sees the scrape panel, not the VIEWER empty state', async () => {
    global.fetch = authedRouter({ roles: ['ADMIN'], tieneData: false });

    renderApp('/');

    expect(await screen.findByRole('button', { name: 'Iniciar' })).toBeInTheDocument();
    expect(screen.queryByText(/pedile a un administrador/i)).not.toBeInTheDocument();
  });
});

describe('App — RootGate survives a backend that is not listening', () => {
  it('lands on /splash instead of hanging on the route fallback forever', async () => {
    global.fetch = vi.fn().mockImplementation((url) => {
      const u = String(url);
      if (u.includes('/api/auth/refresh')) return Promise.resolve(refreshOk());
      if (u.includes('/api/auth/me')) return Promise.resolve(meWithRoles(['VIEWER']));
      if (u.includes('/api/status')) return Promise.reject(new TypeError('Failed to fetch'));
      if (u.includes('/api/scrape/interrupted')) return Promise.resolve(ok(SIN_INTERRUMPIDA));
      return Promise.resolve(ok({}));
    });

    renderApp('/');

    expect(await screen.findByText(/todavía no hay datos/i)).toBeInTheDocument();
  });
});

describe('App — AuthGate wraps the tree above <Routes> (design D5)', () => {
  it('never calls GET /api/status before bootstrap settles — RootGate cannot mount early', async () => {
    let resolveRefresh;
    global.fetch = vi.fn().mockImplementation((url) => {
      if (String(url).includes('/api/auth/refresh')) {
        return new Promise(resolve => { resolveRefresh = resolve; });
      }
      throw new Error(`unexpected fetch before bootstrap settled: ${url}`);
    });

    renderApp('/catalogo');

    await waitFor(() => expect(global.fetch).toHaveBeenCalled());
    const statusCalls = global.fetch.mock.calls.filter(c => String(c[0]).includes('/api/status'));
    expect(statusCalls).toHaveLength(0);

    resolveRefresh(refreshRejected());
  });

  it('an anonymous deep link to a protected route redirects to /login instead of rendering it', async () => {
    global.fetch = vi.fn().mockResolvedValue(refreshRejected());

    renderApp('/catalogo');

    expect(await screen.findByLabelText(/usuario/i)).toBeInTheDocument();
  });

  it('an anonymous visitor landing on /login sees the login form directly', async () => {
    global.fetch = vi.fn().mockResolvedValue(refreshRejected());

    renderApp('/login');

    expect(await screen.findByLabelText(/usuario/i)).toBeInTheDocument();
  });
});

describe('App — the interrupted-run banner is ADMIN-only (slice 6, task 6.1/6.2)', () => {
  it('an ADMIN on the catalogue is told a run was left unfinished', async () => {
    global.fetch = authedRouter({ roles: ['ADMIN'], tieneData: true, interrumpida: CON_INTERRUMPIDA });

    renderApp('/catalogo');

    expect(await screen.findByText(/quedó una corrida sin terminar/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /retomar/i })).toBeInTheDocument();
  });

  it("a VIEWER's DOM does not contain the banner, and never asks for the offer", async () => {
    global.fetch = authedRouter({ roles: ['VIEWER'], tieneData: true, interrumpida: CON_INTERRUMPIDA });

    renderApp('/catalogo');
    expect(await screen.findByText('Catálogo')).toBeInTheDocument();

    expect(screen.queryByText(/quedó una corrida sin terminar/i)).not.toBeInTheDocument();
    const asked = global.fetch.mock.calls.filter(c => String(c[0]).includes('/api/scrape/interrupted'));
    expect(asked).toHaveLength(0);
  });

  it('shows no banner to an ADMIN when nothing was left unfinished', async () => {
    global.fetch = authedRouter({ roles: ['ADMIN'], tieneData: true });

    renderApp('/catalogo');
    expect(await screen.findByText('Catálogo')).toBeInTheDocument();

    expect(screen.queryByText(/quedó una corrida sin terminar/i)).not.toBeInTheDocument();
  });

  it('does not redirect the ADMIN anywhere — the catalogue stays put under the banner', async () => {
    global.fetch = authedRouter({ roles: ['ADMIN'], tieneData: true, interrumpida: CON_INTERRUMPIDA });

    renderApp('/catalogo');

    expect(await screen.findByText(/quedó una corrida sin terminar/i)).toBeInTheDocument();
    expect(screen.getByText('Catálogo')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Iniciar' })).not.toBeInTheDocument();
  });
});


describe('App — catalog default order', () => {
  it('the first /api/data request of /catalogo asks for the most expensive products first', async () => {
    global.fetch = authedRouter({ roles: ['VIEWER'], tieneData: true });

    renderApp('/catalogo');

    await waitFor(() => {
      const dataCall = global.fetch.mock.calls.map(([url]) => String(url)).find(u => u.includes('/api/data'));
      expect(dataCall).toBeDefined();
      expect(new URL(dataCall, 'http://x').searchParams.get('orden')).toBe('precio_desc');
    });
  });
});

describe('App — T5: RootGate hands its status to AppLayout (frontend-perf)', () => {
  it('a cold load of "/" with data present drops the AppLayout-side re-read of /api/status', async () => {
    global.fetch = authedRouter({ roles: ['ADMIN'], tieneData: true });

    renderApp('/');

    expect(await screen.findByText('Catálogo')).toBeInTheDocument();

    const statusCalls = global.fetch.mock.calls.filter(c => String(c[0]).includes('/api/status'));
    expect(statusCalls).toHaveLength(1);
  });

  it('a direct load of "/catalogo" (no handed status, e.g. a refresh) still reads status itself', async () => {
    global.fetch = authedRouter({ roles: ['ADMIN'], tieneData: true });

    renderApp('/catalogo');

    expect(await screen.findByText('Catálogo')).toBeInTheDocument();

    const statusCalls = global.fetch.mock.calls.filter(c => String(c[0]).includes('/api/status'));
    expect(statusCalls).toHaveLength(1);
  });

  it('the no-data path (splash) is unaffected: "/" still lands on splash reading status twice', async () => {
    global.fetch = authedRouter({ roles: ['ADMIN'], tieneData: false });

    renderApp('/');

    expect(await screen.findByRole('button', { name: 'Iniciar' })).toBeInTheDocument();

    const statusCalls = global.fetch.mock.calls.filter(c => String(c[0]).includes('/api/status'));
    expect(statusCalls).toHaveLength(2);
  });

  it('a cold load of "/" with data present fires /api/ml/estado and /api/tendencias exactly once each', async () => {
    global.fetch = authedRouter({ roles: ['ADMIN'], tieneData: true });

    renderApp('/');

    expect(await screen.findByText('Catálogo')).toBeInTheDocument();

    const mlEstadoCalls   = global.fetch.mock.calls.filter(c => String(c[0]).includes('/api/ml/estado'));
    const tendenciasCalls = global.fetch.mock.calls.filter(c => String(c[0]).includes('/api/tendencias'));
    expect(mlEstadoCalls).toHaveLength(1);
    expect(tendenciasCalls).toHaveLength(1);
  });
});

describe('App — one status stream for the whole session', () => {
  const eventCalls = () => global.fetch.mock.calls.filter(c => String(c[0]).includes('/api/events'));

  it('opens /api/events once, with the Bearer token and Accept: text/event-stream, however many screens read it', async () => {
    global.fetch = authedRouter({ roles: ['ADMIN'], tieneData: true });

    renderApp('/catalogo');

    expect(await screen.findByText('Catálogo')).toBeInTheDocument();
    await waitFor(() => expect(eventCalls()).toHaveLength(1));
    const headers = new Headers(eventCalls()[0][1].headers);
    expect(headers.get('Authorization')).toBe('Bearer tok');
    expect(headers.get('Accept')).toBe('text/event-stream');
    expect(eventCalls()[0][1].signal).toBeInstanceOf(AbortSignal);
  });

  it('opens none for an anonymous visitor: there is no token to send', async () => {
    global.fetch = vi.fn().mockResolvedValue(refreshRejected());

    renderApp('/login');

    expect(await screen.findByLabelText(/usuario/i)).toBeInTheDocument();
    expect(eventCalls()).toHaveLength(0);
  });
});
