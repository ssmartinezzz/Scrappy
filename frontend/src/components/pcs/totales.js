import { fmt } from '../../api';

export function enDolares(total, cotizacionUsd) {
  return cotizacionUsd ? `US$ ${Math.round(total / cotizacionUsd).toLocaleString('es-AR')}` : '';
}

export function resto({ presupuesto, totalEstimado, excedente }) {
  if (excedente > 0) return `Te pasaste $${fmt(excedente)}`;
  return presupuesto > totalEstimado ? `Te quedan $${fmt(presupuesto - totalEstimado)}` : '';
}
