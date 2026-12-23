import { Monitor } from 'lucide-react';
import { cn } from '@/lib/utils';
import { thumbUrl } from '../../lib/thumb';
import { pastelDeParte } from '../../lib/pasteles';
import { parteDeSlot } from '../../lib/pcArmada';
import { DibujoParte } from '../IlustracionPc';
import { ImageWithFallback } from '../ui/image-with-fallback';

export function DibujoDeSlot({ slot, className }) {
  const parte = parteDeSlot(slot);
  if (!parte) return <Monitor aria-hidden="true" className={className} strokeWidth={1.5} />;
  return <DibujoParte parte={parte} className={className} />;
}

export default function FotoParte({ pick, className }) {
  const miniatura = thumbUrl(pick.img, 240);
  return (
    <div
      className={cn(
        'flex h-[68px] w-[68px] shrink-0 items-center justify-center overflow-hidden rounded-[12px] border-[4px]',
        'bg-[var(--plate)] text-[var(--plate-ink)]',
        className
      )}
      style={{ borderColor: pastelDeParte(parteDeSlot(pick.slot)) }}
    >
      <ImageWithFallback
        key={pick.url}
        src={miniatura ?? pick.img}
        originalSrc={miniatura ? pick.img : undefined}
        alt=""
        loading="lazy"
        className="h-full w-full object-contain"
        fallbackClassName="flex h-full w-full items-center justify-center"
        fallback={<DibujoDeSlot slot={pick.slot} className="h-[82%] w-[82%]" />}
      />
    </div>
  );
}
