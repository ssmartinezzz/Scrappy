import { cn } from '@/lib/utils';
import { BOTON_PRIMARIO } from './botones';

const TEXTOS = { guardando: 'Guardando...', guardada: 'PC guardada' };

export default function BotonGuardar({ armador, texto, className }) {
  const { estadoGuardado, loading, cambiando, guardar } = armador;
  return (
    <button
      type="button"
      onClick={guardar}
      disabled={loading || Boolean(cambiando) || Boolean(TEXTOS[estadoGuardado])}
      className={cn(BOTON_PRIMARIO, className)}
    >
      {TEXTOS[estadoGuardado] ?? texto}
    </button>
  );
}

export function errorDeGuardado({ estadoGuardado }) {
  return estadoGuardado === 'error' ? 'No se pudo guardar la PC.' : null;
}
