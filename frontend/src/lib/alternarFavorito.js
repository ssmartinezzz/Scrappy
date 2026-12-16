import { addFavorito, removeFavorito } from '../api';
import { destacarFavorito } from './motion';

export function alternarFavorito(boton, producto, esFavorito, alCambiar) {
  if (!esFavorito) destacarFavorito(boton);
  Promise.resolve(esFavorito
    ? removeFavorito(producto.url)
    : addFavorito({ url: producto.url, sitio: producto.sitio, nombre: producto.nombre })).catch(() => {});
  alCambiar?.(producto);
}
