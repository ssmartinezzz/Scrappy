import { ShoppingBag } from 'lucide-react';
import { thumbSrcSet, thumbUrl } from '../../lib/thumb';
import { ImageWithFallback } from '../ui/image-with-fallback';

export default function FotoPick({ url, sizes }) {
  return (
    <ImageWithFallback
      key={url}
      src={thumbUrl(url, 480) ?? url}
      srcSet={thumbSrcSet(url)}
      sizes={sizes}
      originalSrc={url}
      alt=""
      loading="lazy"
      draggable={false}
      className="pic-foto"
      fallbackClassName="pic-sin-foto"
      fallback={<ShoppingBag size={32} strokeWidth={1.5} aria-hidden="true" />}
    />
  );
}
