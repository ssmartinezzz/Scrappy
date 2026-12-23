import { Monitor } from 'lucide-react';
import { cn } from '@/lib/utils';
import { pastelDeParte } from '../../lib/pasteles';
import { parteDeSlot } from '../../lib/pcArmada';
import { DibujoParte } from '../IlustracionPc';
import FotoEnmarcada from '../armador/FotoEnmarcada';

export function DibujoDeSlot({ slot, className }) {
  const parte = parteDeSlot(slot);
  if (!parte) return <Monitor aria-hidden="true" className={className} strokeWidth={1.5} />;
  return <DibujoParte parte={parte} className={className} />;
}

export default function FotoParte({ pick, className }) {
  return (
    <FotoEnmarcada
      img={pick.img}
      url={pick.url}
      ancho={240}
      pastel={pastelDeParte(parteDeSlot(pick.slot))}
      className={cn('h-[68px] w-[68px] rounded-[12px] border-[4px]', className)}
      fallback={<DibujoDeSlot slot={pick.slot} className="h-[82%] w-[82%]" />}
    />
  );
}
