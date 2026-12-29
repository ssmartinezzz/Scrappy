import { useRef, useState } from 'react';

export default function Nombre({ inicial, onGuardar, onCerrar }) {
  const [texto, setTexto] = useState(inicial);

  const cerrado = useRef(false);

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
    <input autoFocus className="fav-renombrar" aria-label="Nombre" value={texto} onFocus={e => e.target.select()}
      onChange={e => setTexto(e.target.value)} onBlur={() => cerrar({ guarda: true, teclado: false })} onKeyDown={alTeclear} />
  );
}
