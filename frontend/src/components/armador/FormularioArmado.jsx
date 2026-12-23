import { cn } from '@/lib/utils';
import { MoneyInput } from '../ui/money-input';
import AvisoDeError from './AvisoDeError';

export function alEnviar(loading, generar) {
  return evento => {
    evento.preventDefault();
    if (!loading) generar();
  };
}

export function Avisos({ error, vacia, mensajeVacio }) {
  return (
    <>
      <AvisoDeError mensaje={error} />
      {vacia && <output className="block text-center text-[.9rem] text-t3">{mensajeVacio}</output>}
    </>
  );
}

export function CampoPresupuesto({ valor, onCambiar, escritorio }) {
  return (
    <MoneyInput
      id="presupuesto"
      sinSufijo
      value={valor}
      onChange={onCambiar}
      className={cn(
        'pr-[12px] text-left font-semibold sm:text-base',
        escritorio ? 'h-[48px] border-border bg-s1' : 'h-[28px] min-h-0 border-0 bg-transparent py-0'
      )}
    />
  );
}

export function BotonArmar({ loading, deshabilitado = false, escritorio, className, children }) {
  const apagado = loading || deshabilitado;
  return (
    <button
      type="submit"
      disabled={apagado}
      className={cn(
        'inline-flex min-h-[48px] items-center justify-center rounded-btn px-[24px] text-[.95rem] font-bold',
        'focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary',
        apagado ? 'cursor-not-allowed bg-s3 text-t3' : 'cursor-pointer bg-primary text-on-accent hover:bg-primary2',
        !escritorio && 'min-h-[52px] flex-1',
        className
      )}
    >
      {loading ? 'Armando...' : children}
    </button>
  );
}

export function BarraDeArmado({ onSubmit, valor, onCambiar, avisos, boton }) {
  return (
    <form
      onSubmit={onSubmit}
      className="flex shrink-0 flex-col gap-[8px] border-t border-border bg-s1 px-[16px] pt-[12px] pb-[calc(12px+env(safe-area-inset-bottom))]"
    >
      {avisos}
      <div className="flex items-stretch gap-[12px]">
        <div className="w-[150px] shrink-0 rounded-btn border border-border bg-s1 pt-[4px]">
          <label htmlFor="presupuesto" className="block px-[12px] text-[.72rem] leading-[1.2] text-t3">
            Presupuesto
          </label>
          <CampoPresupuesto valor={valor} onCambiar={onCambiar} escritorio={false} />
        </div>
        {boton}
      </div>
    </form>
  );
}
