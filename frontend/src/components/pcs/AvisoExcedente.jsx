import { cn } from '@/lib/utils';
import { fmt } from '../../api';
import { PASTEL_EXCEDENTE } from '../../lib/pasteles';
import { propuesta } from '../../lib/pcArmada';
import { BOTON_OSCURO } from './botones';

export default function AvisoExcedente({ armador, escritorio }) {
  const { data, loading, usarCambioMasBarato } = armador;
  if ((data.excedente ?? 0) <= 0) return null;
  const cambio = propuesta(data);
  const deCuanto = escritorio ? ` de $${fmt(data.presupuesto)}.` : '';

  return (
    <div
      className={cn('flex gap-[12px] rounded-[12px] px-[16px] py-[12px]', escritorio ? 'items-center px-[20px]' : 'flex-col items-start')}
      style={{ background: PASTEL_EXCEDENTE, color: 'var(--tinta-pastel)' }}
    >
      <div className="min-w-0 flex-1">
        <p className="text-[1rem] font-bold">{`Te pasaste $${fmt(data.excedente)}${deCuanto}`}</p>
        {cambio && <p className="line-clamp-2 text-[.9rem]">{`Con ${cambio.nombre}: $${fmt(cambio.total)}`}</p>}
      </div>
      {cambio && (
        <button
          type="button"
          onClick={usarCambioMasBarato}
          disabled={loading}
          className={cn(BOTON_OSCURO, 'min-h-[44px] min-w-[144px] shrink-0 bg-[var(--tinta-pastel)] text-[#FBF7EF]')}
        >
          {cambio.accion}
        </button>
      )}
    </div>
  );
}
