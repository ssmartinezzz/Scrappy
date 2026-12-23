import { cn } from '@/lib/utils';
import { fmt } from '../../api';
import BarraPresupuesto from '../pcs/BarraPresupuesto';
import CifraAnimada from './CifraAnimada';

export default function BarraInferior({ total, presupuesto, avisos, detalle, excedida, claseFila, animada, children }) {
  return (
    <div className="shrink-0 border-t border-border bg-s1 pb-[env(safe-area-inset-bottom)]">
      <BarraPresupuesto total={total} presupuesto={presupuesto} className="h-[4px]" animada={animada} />
      <div className="flex flex-col gap-[8px] px-[16px] py-[12px]">
        {avisos}
        <div className={cn('flex items-center justify-between gap-[12px]', claseFila)}>
          <div className="min-w-0">
            <p className="text-[1.4rem] font-extrabold tabular-nums text-t1" aria-live={animada ? undefined : 'polite'}>
              {animada ? <CifraAnimada valor={total} /> : <>${fmt(total)}</>}
            </p>
            <p className={excedida ? 'text-[.85rem] text-danger' : 'text-[.85rem] text-t3'}>{detalle}</p>
          </div>
          {children}
        </div>
      </div>
    </div>
  );
}
