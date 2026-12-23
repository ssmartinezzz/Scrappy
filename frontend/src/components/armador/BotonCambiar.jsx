import { cn } from '@/lib/utils';
import { BOTON_NEUTRO } from '../pcs/botones';

export default function BotonCambiar({ ocupado, bloqueado, nombre, onCambiar, className }) {
  return (
    <button
      type="button"
      data-cambiar
      onClick={ocupado ? undefined : e => onCambiar(e.currentTarget)}
      disabled={bloqueado}
      aria-disabled={ocupado || undefined}
      aria-label={ocupado ? undefined : `Cambiar ${nombre}`}
      className={cn(BOTON_NEUTRO, 'min-h-[44px] w-[120px] shrink-0 px-[8px]', ocupado && 'cursor-progress', className)}
    >
      {ocupado ? 'Buscando...' : 'Cambiar'}
    </button>
  );
}
