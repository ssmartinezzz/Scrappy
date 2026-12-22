import { lazy } from 'react';

function panel(cargar) {
  return { Panel: lazy(cargar), precargar: () => { void cargar(); } };
}

export const CATEGORIA = panel(() => import('./PanelCategoria'));
export const MARCA = panel(() => import('./PanelMarca'));
export const MAS = panel(() => import('./PanelMas'));
