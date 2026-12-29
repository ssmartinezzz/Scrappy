import { useLayoutEffect, useRef, useState } from 'react';

export default function Nombre({ inicial, onGuardar, onCerrar }) {
  const [texto, setTexto] = useState(inicial);
  const campo = useRef(null);
  const cerrado = useRef(false);

  useLayoutEffect(() => {
    campo.current.focus();
    campo.current.select();
  }, []);

  function cerrar({ guarda, teclado }) {
    if (cerrado.current) return;
    cerrado.current = true;
    const nombre = texto.trim();
    if (guarda && nombre && nombre !== inicial) onGuardar(nombre);
    onCerrar(teclado);
  }

  function alTeclear(e) {
    if (e.key !== 'Enter' && e.key !== 'Escape') return;
    e.preventDefault();
    cerrar({ guarda: e.key === 'Enter', teclado: true });
  }

  return (
    <input ref={campo} className="fav-renombrar" aria-label="Nombre" value={texto}
      onChange={e => setTexto(e.target.value)} onBlur={() => cerrar({ guarda: true, teclado: false })} onKeyDown={alTeclear} />
  );
}
