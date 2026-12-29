import { SEÑAL_CONFIG, SEÑALES_CONFIABLES } from '../../lib/colors';
import { pastelDeSenal } from '../../lib/pasteles';

function etiquetaDe(senal) {
  if (!SEÑALES_CONFIABLES.includes(senal)) return null;
  return senal === 'caro' ? 'Caro' : SEÑAL_CONFIG[senal].label;
}

export default function Pildoras({ estados, senal }) {
  const etiqueta = estados.length === 0 ? etiquetaDe(senal) : null;
  const rotulos = etiqueta ? [etiqueta] : estados;
  if (rotulos.length === 0) return null;
  return (
    <span className="fav-pildoras">
      {rotulos.map(r => (
        <span key={r} className="fav-pildora" style={{ background: pastelDeSenal(etiqueta ? senal : null) }}>{r}</span>
      ))}
    </span>
  );
}
