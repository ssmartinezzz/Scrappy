export default function CabeceraMobile({ tituloRef, titulo, accion, onAccion, disabled }) {
  return (
    <div className="flex items-center justify-between gap-[12px]">
      <h1 ref={tituloRef} tabIndex={-1} className="text-[1.5rem] font-extrabold text-t1 outline-none">{titulo}</h1>
      <button
        type="button"
        onClick={onAccion}
        disabled={disabled}
        className="min-h-[44px] cursor-pointer text-[.95rem] font-bold text-primary focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary disabled:opacity-60"
      >
        {accion}
      </button>
    </div>
  );
}
