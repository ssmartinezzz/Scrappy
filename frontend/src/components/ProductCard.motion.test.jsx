import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import ProductCard from '@/components/ProductCard';
import { leerFoto, olvidarFoto } from '@/lib/viajeFoto';

vi.mock('@/api', async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, addFavorito: vi.fn(), removeFavorito: vi.fn() };
});

const PRODUCTO = { url: 'https://t.test/p/1', nombre: 'Remera', sitio: 'Freres', precio: 20000, categoria: 'Remera', img: 'https://t.test/a.jpg' };

function tarjeta(props) {
  return render(
    <ProductCard product={PRODUCTO} onOpenDetail={vi.fn()} onToggleComparar={vi.fn()} onToggleFavorito={vi.fn()} {...props} />,
  );
}

afterEach(() => {
  olvidarFoto();
  delete HTMLImageElement.prototype.complete;
  delete HTMLImageElement.prototype.naturalWidth;
});

describe('ProductCard — movimiento', () => {
  it('la foto nace invisible y se revela al cargar', () => {
    const { container } = tarjeta();
    const img = container.querySelector('.card-img');
    expect(img).not.toHaveClass('cargada');
    fireEvent.load(img);
    expect(img).toHaveClass('cargada');
  });

  it('la estrella hace el pop al marcar', () => {
    tarjeta({ isFavorito: false });
    fireEvent.click(screen.getByRole('button', { name: 'Agregar a favoritos' }));
    expect(screen.getByRole('button', { name: 'Agregar a favoritos' }).querySelector('svg')).toHaveClass('fav-pop');
  });

  it('quitar un favorito no hace el pop, y una tarjeta ya guardada no lo hace al montar', () => {
    tarjeta({ isFavorito: true });
    const guardada = screen.getByRole('button', { name: 'Quitar de favoritos' });
    expect(guardada.querySelector('svg')).not.toHaveClass('fav-pop');
    fireEvent.click(guardada);
    expect(guardada.querySelector('svg')).not.toHaveClass('fav-pop');
  });

  it('el pop sobrevive a que React cambie la clase del botón', () => {
    const { rerender } = tarjeta({ isFavorito: false });
    fireEvent.click(screen.getByRole('button', { name: 'Agregar a favoritos' }));
    rerender(<ProductCard product={PRODUCTO} onOpenDetail={vi.fn()} onToggleComparar={vi.fn()} onToggleFavorito={vi.fn()} isFavorito />);
    expect(screen.getByRole('button', { name: 'Quitar de favoritos' }).querySelector('svg')).toHaveClass('fav-pop');
  });

  it('un tap en la tarjeta recuerda la foto para el viaje; el de un botón no', () => {
    Object.defineProperty(HTMLImageElement.prototype, 'complete', { get: () => true, configurable: true });
    Object.defineProperty(HTMLImageElement.prototype, 'naturalWidth', { get: () => 480, configurable: true });
    Object.defineProperty(HTMLImageElement.prototype, 'currentSrc', { get: () => 'https://t.test/a.jpg', configurable: true });
    const { container } = tarjeta();
    fireEvent.click(screen.getByRole('button', { name: 'Agregar a favoritos' }));
    expect(leerFoto()).toBeNull();

    fireEvent.click(container.querySelector('.card-abrir'));
    expect(leerFoto()).toMatchObject({ src: 'https://t.test/a.jpg' });
    delete HTMLImageElement.prototype.currentSrc;
  });
});
