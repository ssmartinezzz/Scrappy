import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import FailedLastRunBanner from './FailedLastRunBanner';

const RUN = {
  hayCorrida: true,
  finishedAt: '2026-01-05T07:12:00Z',
  fallidos: [
    { sitio: 'city', error: 'Deadline global', porDeadline: true },
    { sitio: 'freres', error: 'timeout', porDeadline: false },
  ],
};

function renderBanner(props = {}) {
  return render(<FailedLastRunBanner run={RUN} busy={false} error="" onRetry={vi.fn()} onDismiss={vi.fn()} {...props}/>);
}

function terminarAnimacion(nodo) {
  act(() => {
    for (const nombre of ['animationend', 'webkitAnimationEnd']) nodo.dispatchEvent(new Event(nombre, { bubbles: true }));
  });
}

describe('FailedLastRunBanner', () => {
  it('renders nothing when the last completed run has no failures', () => {
    const { container } = renderBanner({ run: null });
    expect(container).toBeEmptyDOMElement();
  });

  it('counts the sites per cause and says when the run ended', () => {
    renderBanner();
    const alert = screen.getByRole('alert');
    expect(screen.getByRole('heading', { name: '2 sitios sin completar' })).toBeInTheDocument();
    expect(alert).toHaveTextContent(/1 Error/);
    expect(alert).toHaveTextContent(/1 Tiempo agotado/);
    expect(alert).not.toHaveTextContent(/Bloqueado/);
    expect(alert.querySelector('time')).toHaveTextContent(/05\/01\/2026/);
  });

  it('uses the singular for one site and shows no date when the run has none', () => {
    renderBanner({ run: { fallidos: [{ sitio: 'venex', error: 'timeout', porDeadline: false }] } });
    expect(screen.getByRole('heading', { name: '1 sitio sin completar' })).toBeInTheDocument();
    expect(screen.getByRole('alert').querySelector('time')).toBeNull();
  });

  it('keeps the site list closed until it is asked for', async () => {
    renderBanner();
    const ver = screen.getByRole('button', { name: 'Sitios' });
    expect(ver).toHaveAttribute('aria-expanded', 'false');
    expect(screen.queryByRole('heading', { name: 'Error' })).not.toBeInTheDocument();

    await userEvent.click(ver);

    expect(ver).toHaveAttribute('aria-expanded', 'true');
    const error = screen.getByRole('heading', { name: 'Error' }).closest('section');
    expect(within(error).getByRole('listitem')).toHaveTextContent('FreresTimeout');
    const tiempo = screen.getByRole('heading', { name: 'Tiempo agotado' }).closest('section');
    expect(within(tiempo).getByRole('listitem')).toHaveTextContent(/^City$/);

    await userEvent.click(ver);
    expect(screen.queryByRole('heading', { name: 'Error' })).not.toBeInTheDocument();
  });

  it('excludes blocked sites from the retry count and groups them apart', async () => {
    renderBanner({ run: { fallidos: [
      { sitio: 'allbirds', error: 'paginación cortada en p1: bloqueado por la tienda (HTTP 403)', porDeadline: false },
      { sitio: 'venex', error: 'HTTP 429', porDeadline: false },
      { sitio: 'freres', error: 'timeout', porDeadline: false },
    ] } });
    expect(screen.getByRole('button', { name: 'Reintentar 1' })).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Sitios' }));
    const bloqueados = screen.getByRole('heading', { name: /Bloqueado/ }).closest('section');
    expect(bloqueados).toHaveTextContent('En unas horas');
    expect(within(bloqueados).getAllByRole('listitem').map(li => li.textContent)).toEqual(['AllbirdsHTTP 403', 'VenexHTTP 429']);
  });

  it('offers no retry when every failed site was blocked, only Ocultar', () => {
    renderBanner({ run: { fallidos: [{ sitio: 'allbirds', error: 'HTTP 403', porDeadline: false }] } });
    expect(screen.queryByRole('button', { name: /reintentar/i })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Ocultar' })).toBeInTheDocument();
  });

  it('retries or dismisses only through its explicit actions', async () => {
    const onRetry = vi.fn();
    const onDismiss = vi.fn();
    renderBanner({ onRetry, onDismiss });

    await userEvent.click(screen.getByRole('button', { name: 'Sitios' }));
    expect(onRetry).not.toHaveBeenCalled();
    await userEvent.click(screen.getByRole('button', { name: 'Reintentar 2' }));
    await userEvent.click(screen.getByRole('button', { name: 'Ocultar' }));

    expect(onRetry).toHaveBeenCalledTimes(1);
    expect(onDismiss).toHaveBeenCalledTimes(1);
  });

  it('locks both actions while the retry is in flight', () => {
    renderBanner({ busy: true });
    expect(screen.getByRole('button', { name: 'Reintentando' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Ocultar' })).toBeDisabled();
  });

  it('shows the error next to the actions', () => {
    renderBanner({ error: 'No se pudo contactar al servidor.' });
    expect(screen.getByRole('alert')).toHaveTextContent('No se pudo contactar al servidor.');
  });

  it('plays the exit before leaving, with its actions locked, and ignores inner animations', () => {
    const { container, rerender } = renderBanner();
    rerender(<FailedLastRunBanner run={null} onRetry={vi.fn()} onDismiss={vi.fn()}/>);

    const entrada = container.firstChild;
    expect(entrada).toHaveAttribute('data-state', 'closed');
    expect(screen.getByRole('button', { name: 'Ocultar' })).toBeDisabled();

    terminarAnimacion(container.querySelector('.cf-marca'));
    expect(container).not.toBeEmptyDOMElement();
    terminarAnimacion(entrada);
    expect(container).toBeEmptyDOMElement();
  });
});
