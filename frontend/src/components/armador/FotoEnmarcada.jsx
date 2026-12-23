import { cn } from '@/lib/utils';
import { thumbUrl } from '../../lib/thumb';
import { ImageWithFallback } from '../ui/image-with-fallback';

export default function FotoEnmarcada({ img, url, ancho, pastel, fallback, claseFallback, className }) {
  const miniatura = thumbUrl(img, ancho);
  return (
    <div
      className={cn(
        'flex shrink-0 items-center justify-center overflow-hidden bg-[var(--plate)] text-[var(--plate-ink)]',
        className
      )}
      style={{ borderColor: pastel }}
    >
      <ImageWithFallback
        key={url}
        src={miniatura ?? img}
        originalSrc={miniatura ? img : undefined}
        alt=""
        loading="lazy"
        className="h-full w-full object-contain"
        fallbackClassName={cn('flex h-full w-full items-center justify-center', claseFallback)}
        fallback={fallback}
      />
    </div>
  );
}
