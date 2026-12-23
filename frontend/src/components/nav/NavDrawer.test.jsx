import { fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';

import NavDrawer from './NavDrawer';
import { useAuth } from '../../auth/AuthProvider';

vi.mock('../../auth/AuthProvider', () => ({ useAuth: vi.fn() }));

const viewer = () => useAuth.mockReturnValue({ identity: { username: 'v', roles: ['VIEWER'] } });
const grupo = nombre => screen.getByRole('button', { name: nombre });

function renderDrawer(ruta = '/') {
  const utils = render(
    <MemoryRouter initialEntries={[ruta]}>
      <NavDrawer />
    </MemoryRouter>,
  );
  fireEvent.click(screen.getByLabelText('Abrir menú'));
  return utils;
}

describe('NavDrawer — role-aware rendering (design D6)', () => {
  it('a VIEWER sees no Cronjobs entry in the drawer', () => {
    useAuth.mockReturnValue({ identity: { username: 'v', roles: ['VIEWER'] } });

    renderDrawer();

    expect(screen.queryByText('Cronjobs')).not.toBeInTheDocument();
  });

  it('an ADMIN sees the Cronjobs entry in the drawer', () => {
    useAuth.mockReturnValue({ identity: { username: 'a', roles: ['ADMIN'] } });

    renderDrawer();

    expect(screen.getByText('Cronjobs')).toBeInTheDocument();
  });
});

describe('NavDrawer — groups', () => {
  it('starts with every group closed outside the grouped pages, and their content inert', () => {
    viewer();

    renderDrawer('/catalogo');

    for (const nombre of ['Armadores', 'Análisis']) {
      expect(grupo(nombre)).toHaveAttribute('aria-expanded', 'false');
      expect(document.getElementById(grupo(nombre).getAttribute('aria-controls'))).toHaveAttribute('inert');
    }
    expect(screen.getByRole('link', { name: 'Catálogo' })).toHaveAttribute('aria-current', 'page');
  });

  it('opens the group holding the current page and marks that destination', () => {
    viewer();

    renderDrawer('/pcs');

    expect(grupo('Armadores')).toHaveAttribute('aria-expanded', 'true');
    expect(grupo('Análisis')).toHaveAttribute('aria-expanded', 'false');
    const panel = document.getElementById(grupo('Armadores').getAttribute('aria-controls'));
    expect(panel).not.toHaveAttribute('inert');
    const pcs = within(panel).getByRole('link', { name: /^PCs/ });
    expect(pcs).toHaveAttribute('aria-current', 'page');
    expect(pcs).toHaveAttribute('href', '/pcs');
    expect(within(pcs).getByText('Piezas compatibles entre sí, según tu presupuesto')).toBeInTheDocument();
  });

  it('keeps only one group open at a time', () => {
    viewer();
    renderDrawer('/pcs');

    fireEvent.click(grupo('Análisis'));

    expect(grupo('Análisis')).toHaveAttribute('aria-expanded', 'true');
    expect(grupo('Armadores')).toHaveAttribute('aria-expanded', 'false');

    fireEvent.click(grupo('Análisis'));

    expect(grupo('Análisis')).toHaveAttribute('aria-expanded', 'false');
  });

  it('closes on Escape and reopens with the current group open again', () => {
    viewer();
    renderDrawer('/pcs');
    fireEvent.click(grupo('Análisis'));

    fireEvent.keyDown(screen.getByRole('dialog'), { key: 'Escape' });

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    fireEvent.click(screen.getByLabelText('Abrir menú'));
    expect(grupo('Armadores')).toHaveAttribute('aria-expanded', 'true');
    expect(grupo('Análisis')).toHaveAttribute('aria-expanded', 'false');
  });

  it('the close button and choosing a destination both close the drawer', () => {
    viewer();
    renderDrawer('/catalogo');

    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Cerrar menú' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    fireEvent.click(screen.getByLabelText('Abrir menú'));
    fireEvent.click(screen.getByRole('link', { name: 'Picks' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });
});
