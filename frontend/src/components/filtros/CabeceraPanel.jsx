import * as Dialog from '@radix-ui/react-dialog';
import { ChevronLeft, X } from 'lucide-react';

export default function CabeceraPanel({ titulo, modo, onVolver }) {
  if (modo === 'popover') return <Dialog.Title className="sr-only">{titulo}</Dialog.Title>;
  return (
    <header className="fil-cabecera">
      {onVolver && (
        <button type="button" className="fil-redondo" onClick={onVolver} aria-label="Volver a los rubros">
          <ChevronLeft size={20} aria-hidden="true" />
        </button>
      )}
      <Dialog.Title className="fil-titulo">{titulo}</Dialog.Title>
      <Dialog.Close className="fil-redondo fil-cerrar" aria-label="Cerrar">
        <X size={20} aria-hidden="true" />
      </Dialog.Close>
    </header>
  );
}
