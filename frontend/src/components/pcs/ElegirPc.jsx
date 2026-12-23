import { useState } from 'react';
import { cn } from '@/lib/utils';
import { PASTEL_PARTE, pastelDeTipo } from '../../lib/pasteles';
import {
  CAPACIDADES, DDRS, DISCOS, FUENTES, GABINETES, PLACAS, POTENCIAS, PROCESADORES, RAM_MINIMAS,
  REFRIGERACIONES, SOBRANTES, USOS, alternar, elegirPlaca, elegirUso, fijar, partesPedidas, resumenPedido,
} from '../../lib/pcs';
import IlustracionPc from '../IlustracionPc';
import { MoneyInput } from '../ui/money-input';
import AvisoDeError from './AvisoDeError';
import GrupoEtiquetas from './GrupoEtiquetas';

function gruposDe(eleccion, tocar, escritorio) {
  const etiqueta = (clave, texto, elegida, cambio, extra) => ({
    clave, texto, elegida, onTocar: () => tocar(cambio), ...extra,
  });
  const exclusivas = (campo, opciones, cambio) => opciones.map(o =>
    etiqueta(o.label, o.label, eleccion[campo] === o.value, cambio(o.value)));
  const opcionales = (campo, opciones) => opciones.map(o =>
    etiqueta(o.label, o.label, eleccion[campo] === o.value, alternar(campo, o.value)));
  const minimos = (campo, opciones) => opciones.map(o => {
    const elegida = eleccion[campo] === o.value;
    const nombre = `${o.label} o más`;
    return etiqueta(o.label, elegida ? nombre : o.label, elegida, alternar(campo, o.value), { nombre });
  });
  const placas = PLACAS.map(o => etiqueta(
    o.label,
    escritorio ? o.label : o.corta ?? o.label,
    eleccion.conGpu && eleccion.marcaGpu === o.value,
    elegirPlaca(o.value),
  ));
  const dosModulos = etiqueta('dual', 'Dos módulos', eleccion.ramDual, alternar('ramDual', true), { separada: true });
  const conWifi = etiqueta('wifi', 'Con WiFi', eleccion.wifi, alternar('wifi', true));
  const gabinetes = eleccion.uso === 'homelab' ? GABINETES.filter(g => g.value !== 'mini') : GABINETES;
  const neutro = pastelDeTipo('valor');
  const esMiniPc = eleccion.uso === 'minipc';
  const esTorre = !esMiniPc;

  return [
    { titulo: '¿Para qué?', pastel: neutro, principal: true, filas: [exclusivas('uso', USOS, elegirUso)] },
    { titulo: 'Potencia', pastel: neutro, principal: true, filas: [opcionales('gama', POTENCIAS)] },
    { titulo: 'Si sobra plata', pastel: neutro, principal: true, filas: [exclusivas('modo', SOBRANTES, v => fijar('modo', v))] },
    {
      titulo: 'Procesador', pastel: PASTEL_PARTE.cpu, visible: esTorre,
      filas: [opcionales('marcaCpu', PROCESADORES)],
    },
    { titulo: 'Placa de video', pastel: PASTEL_PARTE.gpu, visible: eleccion.uso === '', filas: [placas] },
    {
      titulo: 'Memoria', pastel: PASTEL_PARTE.ram, visible: esTorre,
      filas: [opcionales('ddr', DDRS), [...minimos('ramMinimaGb', RAM_MINIMAS), dosModulos]],
    },
    {
      titulo: 'Disco', pastel: PASTEL_PARTE.disco,
      filas: [opcionales('tipoAlmacenamiento', DISCOS), minimos('capacidadMinimaGb', CAPACIDADES)],
    },
    { titulo: 'Mother', pastel: PASTEL_PARTE.mother, visible: esTorre, filas: [[conWifi]] },
    {
      titulo: 'Refrigeración', pastel: PASTEL_PARTE.cooler, visible: esTorre,
      filas: [opcionales('tipoCooler', REFRIGERACIONES)],
    },
    { titulo: 'Fuente', pastel: PASTEL_PARTE.fuente, visible: esTorre, filas: [minimos('wattsMinimos', FUENTES)] },
    {
      titulo: 'Gabinete', pastel: PASTEL_PARTE.gabinete, visible: esTorre,
      filas: [opcionales('tamanioGabinete', gabinetes)],
    },
  ].filter(grupo => grupo.visible !== false);
}

function useEntradas(eleccion, setEleccion, escritorio) {
  const [entrada, setEntrada] = useState({ escritorio, partes: [] });
  if (entrada.escritorio !== escritorio) setEntrada({ escritorio, partes: [] });

  function tocar(cambio) {
    const antes = partesPedidas(eleccion);
    const despues = partesPedidas(cambio(eleccion));
    setEntrada(previa => ({
      escritorio,
      partes: despues.filter(parte => previa.partes.includes(parte) || !antes.includes(parte)),
    }));
    setEleccion(cambio);
  }

  function terminar(parte) {
    setEntrada(previa => ({ ...previa, partes: previa.partes.filter(p => p !== parte) }));
  }

  return { entran: entrada.escritorio === escritorio ? entrada.partes : [], tocar, terminar };
}

function Avisos({ error, vacia }) {
  return (
    <>
      <AvisoDeError mensaje={error} />
      {vacia && (
        <output className="block text-center text-[.9rem] text-t3">No se encontró ningún componente.</output>
      )}
    </>
  );
}

export function FormularioPresupuesto({ armador, escritorio }) {
  const { eleccion, setEleccion, loading, error, vacia, generar } = armador;

  function enviar(e) {
    e.preventDefault();
    if (!loading) generar();
  }

  const campo = (
    <MoneyInput
      id="presupuesto"
      sinSufijo
      value={eleccion.presupuesto}
      onChange={valor => setEleccion(fijar('presupuesto', valor))}
      className={cn(
        'pr-[12px] text-left font-semibold sm:text-base',
        escritorio ? 'h-[48px] border-border bg-s1' : 'h-[28px] min-h-0 border-0 bg-transparent py-0'
      )}
    />
  );
  const boton = (
    <button
      type="submit"
      disabled={loading}
      className={cn(
        'inline-flex min-h-[48px] items-center justify-center rounded-btn px-[24px] text-[.95rem] font-bold',
        'focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary',
        loading ? 'cursor-not-allowed bg-s3 text-t3' : 'cursor-pointer bg-primary text-on-accent hover:bg-primary2',
        !escritorio && 'min-h-[52px] flex-1'
      )}
    >
      {loading ? 'Armando...' : 'Armar la PC'}
    </button>
  );

  if (escritorio) {
    return (
      <form onSubmit={enviar} className="flex flex-col gap-[10px]">
        <div>
          <label htmlFor="presupuesto" className="mb-[6px] block text-[.85rem] font-semibold text-t1">
            Presupuesto total
          </label>
          {campo}
        </div>
        {boton}
        <Avisos error={error} vacia={vacia} />
      </form>
    );
  }

  return (
    <form
      onSubmit={enviar}
      className="flex shrink-0 flex-col gap-[8px] border-t border-border bg-s1 px-[16px] pt-[12px] pb-[calc(12px+env(safe-area-inset-bottom))]"
    >
      <Avisos error={error} vacia={vacia} />
      <div className="flex items-stretch gap-[12px]">
        <div className="w-[150px] shrink-0 rounded-btn border border-border bg-s1 pt-[4px]">
          <label htmlFor="presupuesto" className="block px-[12px] text-[.72rem] leading-[1.2] text-t3">
            Presupuesto
          </label>
          {campo}
        </div>
        {boton}
      </div>
    </form>
  );
}

function Pediste({ pedidos }) {
  return (
    <div className="min-w-0 flex-1">
      <p className="mb-[8px] text-[.85rem] text-t3">Pediste</p>
      <ul className="m-0 flex list-none flex-col gap-[8px] p-0">
        {pedidos.map(({ parte, texto }) => (
          <li key={parte} className="flex items-center gap-[8px] text-[.9rem] font-semibold text-t1">
            <span
              aria-hidden="true"
              className="h-[14px] w-[14px] shrink-0 rounded-[4px] border-[1.5px] border-[var(--pc-tinta)]"
              style={{ background: PASTEL_PARTE[parte] }}
            />
            {texto}
          </li>
        ))}
      </ul>
    </div>
  );
}

export default function ElegirPc({ armador, escritorio, tituloRef }) {
  const { eleccion, setEleccion } = armador;
  const partes = partesPedidas(eleccion);
  const pedidos = resumenPedido(eleccion);
  const { entran, tocar, terminar } = useEntradas(eleccion, setEleccion, escritorio);
  const grupos = gruposDe(eleccion, tocar, escritorio);
  const primeroDelResto = grupos.find(g => !g.principal);
  const filas = grupos.map(({ titulo, pastel, filas: etiquetas }) => (
    <GrupoEtiquetas
      key={titulo}
      titulo={titulo}
      pastel={pastel}
      filas={etiquetas}
      escritorio={escritorio}
      destacado={titulo === primeroDelResto?.titulo}
    />
  ));
  const titulo = (
    <h1
      ref={tituloRef}
      tabIndex={-1}
      className={cn('text-t1 outline-none', escritorio ? 'text-display-2' : 'px-[16px] py-[16px] text-[1.5rem] font-extrabold')}
    >
      Armador de PCs
    </h1>
  );

  if (escritorio) {
    return (
      <div className="mx-auto max-w-[1248px] px-[24px] py-[24px]">
        {titulo}
        <div className="mt-[32px] flex items-start gap-[48px]">
          <div className="sticky top-[16px] flex w-[clamp(340px,38vw,460px)] shrink-0 flex-col gap-[20px] rounded-[16px] bg-s2 p-[28px]">
            <IlustracionPc
              partes={partes}
              entran={entran}
              onEntrada={terminar}
              className="h-auto max-h-[min(444px,calc(100dvh-392px))] w-full"
            />
            <FormularioPresupuesto armador={armador} escritorio />
          </div>
          <div className="min-w-0 flex-1">{filas}</div>
        </div>
      </div>
    );
  }

  return (
    <>
      {titulo}
      <div className="flex items-start gap-[20px] bg-s2 px-[16px] py-[12px]">
        <IlustracionPc
          partes={partes}
          entran={entran}
          onEntrada={terminar}
          detalle={false}
          className="h-[170px] w-[153px] shrink-0"
        />
        {pedidos.length > 0 && <Pediste pedidos={pedidos} />}
      </div>
      <div className="flex flex-col gap-[16px] px-[16px] py-[16px]">{filas}</div>
    </>
  );
}
