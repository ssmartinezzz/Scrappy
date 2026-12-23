import { useRef } from 'react';
import { cn } from '@/lib/utils';
import { useArrastreCierre } from '../../hooks/useArrastreCierre';
import { pastelDeParte } from '../../lib/pasteles';
import { nombreConArticulo, parteDeSlot, resumenPlataforma } from '../../lib/pcArmada';
import { Dialog, DialogContent, DialogTitle } from '../ui/dialog';
import { Sheet, SheetContent, SheetTitle } from '../ui/sheet';
import FotoParte from './FotoParte';

const SIN_SCROLL = { current: null };

function Opcion({ titulo, detalle, partes, onElegir }) {
  return (
    <button
      type="button"
      onClick={onElegir}
      className="flex w-full cursor-pointer flex-col items-start gap-[8px] rounded-[16px] bg-[var(--plate)] p-[16px] text-left focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[var(--tinta-pastel)]"
    >
      <span className="text-[1.05rem] font-bold">{titulo}</span>
      {detalle && <span className="text-[.85rem]">{detalle}</span>}
      <span className="mt-[8px] flex gap-[8px]">
        {partes.map(pick => <FotoParte key={pick.slot} pick={pick} className="h-[54px] w-[54px]" />)}
      </span>
    </button>
  );
}

function Opciones({ slot, picks, Titulo, onElegir }) {
  const { partes, nombres, conocidos } = resumenPlataforma(picks);
  return (
    <>
      <Titulo className="text-[1.25rem] font-extrabold leading-[1.3] text-[var(--tinta-pastel)]">
        {`Cambiar ${nombreConArticulo(slot)}`}
      </Titulo>
      <Opcion
        titulo={`Sólo ${nombreConArticulo(slot)}`}
        detalle={conocidos}
        partes={picks.filter(p => p.slot === slot)}
        onElegir={() => onElegir(false)}
      />
      <Opcion titulo="Otra plataforma" detalle={nombres} partes={partes} onElegir={() => onElegir(true)} />
    </>
  );
}

function Asa({ panelRef, onCerrar }) {
  const zonaRef = useRef(null);
  useArrastreCierre({ zonaRef, panelRef, scrollRef: SIN_SCROLL, onClose: onCerrar });
  return (
    <div ref={zonaRef} data-testid="asa" aria-hidden="true" className="flex shrink-0 touch-none justify-center py-[10px]">
      <span className="h-[4px] w-[56px] rounded-full bg-[var(--tinta-pastel)] opacity-40" />
    </div>
  );
}

export default function SelectorDeCambio({ abierto, slot, picks, escritorio, onElegir, onCerrar, devolverFocoA }) {
  const panelRef = useRef(null);
  const estilo = { background: pastelDeParte(parteDeSlot(slot)), color: 'var(--tinta-pastel)' };
  const alCambiar = siguiente => {
    if (!siguiente) onCerrar();
  };
  const alCerrarFoco = evento => {
    evento.preventDefault();
    devolverFocoA.current?.focus();
  };
  const opciones = <Opciones slot={slot} picks={picks} onElegir={onElegir} Titulo={escritorio ? DialogTitle : SheetTitle} />;

  if (escritorio) {
    return (
      <Dialog open={abierto} onOpenChange={alCambiar}>
        <DialogContent
          className={cn(
            'pc-selector gap-[16px] border-0 p-[24px]',
            'data-[state=open]:slide-in-from-left-1/2 data-[state=open]:slide-in-from-top-1/2',
            'data-[state=closed]:slide-out-to-left-1/2 data-[state=closed]:slide-out-to-top-1/2'
          )}
          style={estilo}
          aria-describedby={undefined}
          onCloseAutoFocus={alCerrarFoco}
        >
          {opciones}
        </DialogContent>
      </Dialog>
    );
  }

  return (
    <Sheet open={abierto} onOpenChange={alCambiar}>
      <SheetContent
        ref={panelRef}
        side="bottom"
        className="pc-selector flex flex-col gap-[16px] px-[16px] pb-[calc(16px+env(safe-area-inset-bottom))] pt-0"
        style={estilo}
        aria-describedby={undefined}
        onCloseAutoFocus={alCerrarFoco}
      >
        <Asa panelRef={panelRef} onCerrar={onCerrar} />
        {opciones}
      </SheetContent>
    </Sheet>
  );
}
