import { cn } from '@/lib/utils';
import { thumbUrl } from '../../lib/thumb';
import { ImageWithFallback } from '../ui/image-with-fallback';

export default function FotoEnmarcada({ img, url, ancho, pastel, fallback, claseFallback, className, capas }) {
  const dibujar = foto => {
    const miniatura = thumbUrl(foto.img, ancho);
    return (
      <ImageWithFallback
        key={foto.url}
        src={miniatura ?? foto.img}
        originalSrc={miniatura ? foto.img : undefined}
        alt=""
        loading="lazy"
        className="h-full w-full object-contain"
        fallbackClassName={cn('flex h-full w-full items-center justify-center', claseFallback)}
        fallback={fallback}
      />
    );
  };
  const actual = dibujar({ img, url });
  return (
    <div
      className={cn(
        'flex shrink-0 items-center justify-center overflow-hidden bg-[var(--plate)] text-[var(--plate-ink)]',
        className
      )}
      style={{ borderColor: pastel }}
    >
      {capas ? capas(actual, dibujar) : actual}
    </div>
  );
}
