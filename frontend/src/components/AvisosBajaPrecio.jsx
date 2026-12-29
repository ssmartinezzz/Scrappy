import { useEffect, useState } from 'react';
import { Mail } from 'lucide-react';
import { fetchPreferenciaAvisos, savePreferenciaAvisos } from '../api';

export default function AvisosBajaPrecio() {
  const [preferencia, setPreferencia] = useState(null);
  const [guardando, setGuardando] = useState(false);
  const [fallo, setFallo] = useState(false);

  useEffect(() => {
    let vigente = true;
    fetchPreferenciaAvisos()
      .then(p => { if (vigente) setPreferencia(p); })
      .catch(() => {});
    return () => { vigente = false; };
  }, []);

  if (!preferencia) return null;

  if (!preferencia.tieneEmail) {
    return <p className="fav-mail-falta">Para recibir avisos, pedile a un administrador que cargue tu email.</p>;
  }

  async function alternar(activar) {
    setGuardando(true);
    setFallo(false);
    try {
      const nueva = await savePreferenciaAvisos(activar);
      if (nueva) setPreferencia(nueva);
      else setFallo(true);
    } catch {
      setFallo(true);
    } finally {
      setGuardando(false);
    }
  }

  return (
    <div className="fav-mail">
      <label>
        <Mail size={24} strokeWidth={1.75} aria-hidden="true" />
        <span>Mail si baja más de 5%</span>
        <input type="checkbox" role="switch" checked={preferencia.notificarBajasPrecio} disabled={guardando}
          onChange={e => alternar(e.target.checked)} />
      </label>
      {fallo && <span role="alert">No se pudo guardar. Probá de nuevo.</span>}
    </div>
  );
}
