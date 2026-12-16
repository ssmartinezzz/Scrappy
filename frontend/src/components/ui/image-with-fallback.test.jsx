import { fireEvent, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { ImageWithFallback } from './image-with-fallback';

afterEach(() => {
  delete HTMLImageElement.prototype.complete;
  delete HTMLImageElement.prototype.naturalWidth;
});

describe('ImageWithFallback — fadeIn', () => {
  it('sin fadeIn no toca la clase', () => {
    const { container } = render(<ImageWithFallback src="a.jpg" alt="x" className="foto" />);
    const img = container.querySelector('img');
    fireEvent.load(img);
    expect(img).not.toHaveClass('cargada');
  });

  it('se revela al cargar', () => {
    const { container } = render(<ImageWithFallback src="a.jpg" alt="x" className="foto" fadeIn />);
    const img = container.querySelector('img');
    expect(img).not.toHaveClass('cargada');
    fireEvent.load(img);
    expect(img).toHaveClass('cargada');
  });

  it('una imagen ya en caché nace revelada, sin esperar el load', () => {
    Object.defineProperty(HTMLImageElement.prototype, 'complete', { get: () => true, configurable: true });
    Object.defineProperty(HTMLImageElement.prototype, 'naturalWidth', { get: () => 480, configurable: true });
    const { container } = render(<ImageWithFallback src="a.jpg" alt="x" className="foto" fadeIn />);
    expect(container.querySelector('img')).toHaveClass('cargada');
  });

  it('una imagen rota y completa no se revela y muestra el fallback', () => {
    Object.defineProperty(HTMLImageElement.prototype, 'complete', { get: () => true, configurable: true });
    Object.defineProperty(HTMLImageElement.prototype, 'naturalWidth', { get: () => 0, configurable: true });
    const { container, getByText } = render(
      <ImageWithFallback src="a.jpg" alt="x" className="foto" fadeIn fallback={<span>Sitio</span>} />,
    );
    const img = container.querySelector('img');
    expect(img).not.toHaveClass('cargada');
    fireEvent.error(img);
    expect(img.style.display).toBe('none');
    expect(getByText('Sitio').parentElement.style.display).toBe('');
  });
});
