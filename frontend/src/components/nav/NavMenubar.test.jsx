import { act, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';

import NavMenubar from './NavMenubar';
import { useAuth } from '../../auth/AuthProvider';

vi.mock('../../auth/AuthProvider', () => ({ useAuth: vi.fn() }));

const viewer = () => useAuth.mockReturnValue({ identity: { username: 'v', roles: ['VIEWER'] } });
const disparador = nombre => screen.getByRole('button', { name: nombre });

function renderMenubar(ruta = '/') {
  return render(
    <MemoryRouter initialEntries={[ruta]}>
      <NavMenubar />
    </MemoryRouter>,
  );
}

describe('NavMenubar — role-aware rendering (design D6)', () => {
  it('a VIEWER sees no Cronjobs nav node', () => {
    useAuth.mockReturnValue({ identity: { username: 'v', roles: ['VIEWER'] } });

    renderMenubar();

    expect(screen.queryByText('Cronjobs')).not.toBeInTheDocument();
  });

  it('an ADMIN sees the Cronjobs nav node', () => {
    useAuth.mockReturnValue({ identity: { username: 'a', roles: ['ADMIN'] } });

    renderMenubar();

    expect(screen.getByText('Cronjobs')).toBeInTheDocument();
  });
});

describe('NavMenubar — menus', () => {
  afterEach(() => { vi.useRealTimers(); });

  it('lists links and triggers in nav-config order inside one Principal nav', () => {
    viewer();

    renderMenubar();

    const nav = screen.getByRole('navigation', { name: 'Principal' });
    const nombres = [...nav.querySelectorAll('li > a, li > button')].map(n => n.textContent);
    expect(nombres).toEqual(['Catálogo', 'Picks', 'Para ti', 'Marcas', 'Armadores', 'Análisis', 'Guardados']);
    expect(screen.getAllByRole('navigation')).toHaveLength(1);
  });

  it('opening a menu shows each destination with its href and description', () => {
    viewer();
    renderMenubar();

    fireEvent.click(disparador('Armadores'));

    for (const [nombre, href, descripcion] of [
      ['Outfits', '/outfits', 'Un conjunto completo dentro de tu presupuesto'],
      ['Suplementos', '/suplementos', 'El combo que mejor aprovecha lo que querés gastar'],
      ['PCs', '/pcs', 'Piezas compatibles entre sí, según tu presupuesto'],
    ]) {
      const enlace = screen.getByRole('link', { name: new RegExp(`^${nombre}`) });
      expect(enlace).toHaveAttribute('href', href);
      expect(within(enlace).getByText(descripcion)).toBeInTheDocument();
    }
  });

  it('marks the current destination and the menu that holds it', () => {
    viewer();
    renderMenubar('/financiacion');

    expect(disparador('Análisis')).toHaveAttribute('data-active', 'true');
    expect(disparador('Armadores')).not.toHaveAttribute('data-active');
    fireEvent.click(disparador('Análisis'));

    expect(screen.getByRole('link', { name: /^Cuotas/ })).toHaveAttribute('aria-current', 'page');
    expect(screen.getByRole('link', { name: /^Mercado/ })).not.toHaveAttribute('aria-current');
  });

  it('Escape closes the panel', () => {
    viewer();
    renderMenubar();
    fireEvent.click(disparador('Armadores'));

    fireEvent.keyDown(screen.getByRole('link', { name: /^Outfits/ }), { key: 'Escape' });

    expect(screen.queryByRole('link', { name: /^Outfits/ })).not.toBeInTheDocument();
    expect(disparador('Armadores')).toHaveAttribute('aria-expanded', 'false');
  });

  it('choosing a destination closes the panel', () => {
    viewer();
    renderMenubar();
    fireEvent.click(disparador('Armadores'));

    fireEvent.click(screen.getByRole('link', { name: /^PCs/ }));

    expect(disparador('Armadores')).toHaveAttribute('aria-expanded', 'false');
  });

  it('ignores the click that lands right after hover opened the menu, and closes on a later one', () => {
    vi.useFakeTimers();
    viewer();
    renderMenubar();

    fireEvent.pointerMove(disparador('Armadores'), { pointerType: 'mouse' });
    act(() => { vi.advanceTimersByTime(250); });
    expect(disparador('Armadores')).toHaveAttribute('aria-expanded', 'true');

    act(() => { vi.advanceTimersByTime(100); });
    fireEvent.click(disparador('Armadores'));
    expect(disparador('Armadores')).toHaveAttribute('aria-expanded', 'true');

    act(() => { vi.advanceTimersByTime(500); });
    fireEvent.click(disparador('Armadores'));
    expect(disparador('Armadores')).toHaveAttribute('aria-expanded', 'false');
  });
});
