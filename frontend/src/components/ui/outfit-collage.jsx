import { ShoppingBag } from 'lucide-react';
import { ImageWithFallback } from './image-with-fallback';

const MAX_TILES = 4;

export function OutfitCollage({ members, dimmed }) {
  const tiles = (members || []).slice(0, MAX_TILES);
  const cols = tiles.length >= 2 ? 2 : 1;

  return (
    <div
      className="grid h-full w-full gap-[2px] bg-s3"
      style={{ gridTemplateColumns: `repeat(${cols}, 1fr)`, opacity: dimmed ? 0.5 : 1 }}
    >
      {tiles.length === 0 && (
        <div className="flex h-full w-full items-center justify-center text-t4">
          <ShoppingBag aria-hidden="true" className="h-10 w-10" strokeWidth={1.5} />
        </div>
      )}
      {tiles.map(m => (
        <ImageWithFallback
          key={m.url ?? m.nombre}
          src={m.img}
          alt={m.nombre || 'Prenda del outfit'}
          loading="lazy"
          className="h-full w-full object-cover"
          fallbackClassName="flex h-full w-full items-center justify-center bg-s3 text-t4"
          fallback={<ShoppingBag aria-hidden="true" className="h-6 w-6" strokeWidth={1.5} />}
        />
      ))}
    </div>
  );
}
