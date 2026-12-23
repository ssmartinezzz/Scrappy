import { cn } from '@/lib/utils';

export default function TiraDeVuelta({ pastel, diferencia, accion, onVolver, disabled, className }) {
  function volver(evento) {
    evento.currentTarget.closest('li').querySelector('[data-cambiar]').focus();
    onVolver();
  }

  return (
    <div
      role="status"
      className={cn('mt-[8px] flex flex-wrap items-center justify-between gap-[8px] rounded-[12px] px-[14px] py-[4px]', className)}
      style={{ background: pastel, color: 'var(--tinta-pastel)' }}
    >
      <span className="text-[.9rem]">{diferencia}</span>
      <button
        type="button"
        onClick={volver}
        disabled={disabled}
        className="min-h-[44px] cursor-pointer text-[.9rem] font-bold focus-visible:outline focus-visible:outline-2 focus-visible:outline-[var(--tinta-pastel)]"
      >
        {accion}
      </button>
    </div>
  );
}
