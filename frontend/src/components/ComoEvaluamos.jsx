import { useId, useState } from 'react';
import { ChevronDown } from 'lucide-react';
import { dinero } from '../lib/precioProducto';
import { deflactorLabel, notaConfianza } from '../lib/recomendacion';

function esNumero(v) {
  return typeof v === 'number' && Number.isFinite(v);
}

function conSigno(n) {
  return `${n > 0 ? '+' : ''}${n}%`;
}

function filasPrecio(st) {
  if (!st) return [];
  return [
    esNumero(st.median) && ['Mediana', dinero(st.median)],
    esNumero(st.mean) && ['Promedio', dinero(st.mean)],
    esNumero(st.mode) && ['Precio más repetido', dinero(st.mode)],
    esNumero(st.cv) && ['Dispersión', `${st.cv}%`],
    esNumero(st.n) && ['Productos comparados', st.n],
  ];
}

function textoIpc(ipc) {
  const mensual = `${ipc.variacionMensual.toFixed(1)}% por mes`;
  return esNumero(ipc.variacionInteranual) ? `${mensual}, ${ipc.variacionInteranual.toFixed(0)}% anual` : mensual;
}

function filasSenal(data, indices) {
  if (!data?.senal || data.senal === 'sin_datos') return [];
  const ipc = indices?.ipc;
  const conDetalle = data.puntosHistorial >= 2;
  return [
    conDetalle && esNumero(data.precioMin) && esNumero(data.precioMax)
      && ['Rango histórico', `${dinero(data.precioMin)} a ${dinero(data.precioMax)}`],
    conDetalle && esNumero(data.cambioReal)
      && ['Cambio real', `${conSigno(data.cambioReal)} (${deflactorLabel(data)})`],
    esNumero(ipc?.variacionMensual)
      && ['IPC', textoIpc(ipc)],
    ['Confianza', notaConfianza(data) ?? 'observada'],
  ];
}

export default function ComoEvaluamos({ st, data, indices }) {
  const [abierto, setAbierto] = useState(false);
  const id = useId();
  const filas = [...filasPrecio(st), ...filasSenal(data, indices)].filter(Boolean);
  if (filas.length === 0) return null;
  return (
    <section className="detail-seccion">
      <button type="button" className="detail-desplegable" aria-expanded={abierto} aria-controls={abierto ? id : undefined}
              onClick={() => setAbierto(v => !v)}>
        <span className="detail-h">Cómo evaluamos este precio</span>
        <ChevronDown size={20} aria-hidden="true" className="detail-desplegable-ico" />
      </button>
      {abierto && (
        <dl id={id} className="detail-datos">
          {filas.map(([etiqueta, valor]) => (
            <div key={etiqueta} className="detail-dato">
              <dt>{etiqueta}</dt>
              <dd>{valor}</dd>
            </div>
          ))}
        </dl>
      )}
    </section>
  );
}
