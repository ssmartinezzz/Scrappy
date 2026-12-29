import { ShoppingBag } from 'lucide-react';
import { thumbUrl } from '../../lib/thumb';
import { ImageWithFallback } from './image-with-fallback';

const MAX_TILES = 4;

export function OutfitCollage({ members, ancho = 240 }) {
  const tiles = (members || []).slice(0, MAX_TILES);
  if (tiles.length === 0) {
    return <span className="fav-sin-foto"><ShoppingBag aria-hidden="true" strokeWidth={1.5} /></span>;
  }
  return (
    <span className="fav-fotos" data-fotos={tiles.length}>
      {tiles.map(m => (
        <span key={m.url ?? m.nombre} className="fav-foto">
          <ImageWithFallback
            src={thumbUrl(m.img, ancho) ?? m.img}
            originalSrc={m.img}
            alt=""
            loading="lazy"
            draggable={false}
            fallbackClassName="fav-sin-foto"
            fallback={<ShoppingBag aria-hidden="true" strokeWidth={1.5} />}
          />
        </span>
      ))}
    </span>
  );
}
