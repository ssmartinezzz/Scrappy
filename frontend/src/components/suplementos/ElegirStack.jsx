import { useRef } from 'react';
import { cn } from '@/lib/utils';
import { useGrupoEnVista } from '../../hooks/useGrupoEnVista';
import { useMediaQuery } from '../../hooks/useMediaQuery';
import { nombreConCantidad, textoDeArmado } from '../../lib/suplementos';
import AvisoDeError from '../armador/AvisoDeError';
import {
  Avisos, BarraDeArmado, BotonArmar, CampoPresupuesto, alEnviar,
} from '../armador/FormularioArmado';
import GrupoEtiquetas from '../armador/GrupoEtiquetas';
import { BOTON_NEUTRO } from '../pcs/botones';
import Estante from './Estante';
import ListaDeTipos, { PestanasDeGrupo } from './ListaDeTipos';

const TITULO = 'Stack de suplementos';

export function FormularioDeStack({ armador, escritorio }) {
  const { elegidos, loading, error, vacia, presupuesto, setPresupuesto, generar } = armador;
  const enviar = alEnviar(loading, generar);
  const avisos = <Avisos error={error} vacia={vacia} mensajeVacio="No se encontraron suplementos." />;
  const boton = (
    <BotonArmar
      loading={loading}
      deshabilitado={elegidos.length === 0}
      escritorio={escritorio}
      className={escritorio ? 'min-w-[214px]' : 'px-[12px]'}
    >
      {textoDeArmado(elegidos.length)}
    </BotonArmar>
  );

  if (!escritorio) {
    return (
      <BarraDeArmado onSubmit={enviar} valor={presupuesto} onCambiar={setPresupuesto} avisos={avisos} boton={boton} />
    );
  }

  return (
    <form onSubmit={enviar} className="flex flex-col gap-[12px] py-[22px]">
      <div className="flex items-center justify-between gap-[16px]">
        <label htmlFor="presupuesto" className="block">
          <span className="block text-[.95rem] font-semibold text-t1">Presupuesto total</span>
          <span className="block text-[.85rem] text-t3">Opcional</span>
        </label>
        <div className="flex items-stretch gap-[16px]">
          <div className="w-[240px]">
            <CampoPresupuesto valor={presupuesto} onCambiar={setPresupuesto} escritorio />
          </div>
          {boton}
        </div>
      </div>
      {avisos}
    </form>
  );
}

function FalloDeTipos({ armador }) {
  if (!armador.errorDeTipos) return null;
  return (
    <div className="flex flex-col items-start gap-[12px] py-[16px]">
      <AvisoDeError mensaje={armador.errorDeTipos} />
      <button type="button" onClick={armador.reintentar} className={BOTON_NEUTRO}>Reintentar</button>
    </div>
  );
}

function propsDeEstante({ elegidos, tocar, grupos, loading }) {
  return { elegidos, onQuitar: tocar, listo: grupos.length > 0, armando: loading };
}

function Escritorio({ armador, tituloRef }) {
  const { grupos, elegidos, tocar } = armador;
  const marcados = new Set(elegidos.map(e => e.tipo));
  return (
    <div className="mx-auto max-w-[1248px] px-[24px] py-[32px]">
      <h1 ref={tituloRef} tabIndex={-1} className="mb-[32px] text-display-2 text-t1 outline-none">{TITULO}</h1>
      <Estante {...propsDeEstante(armador)} escritorio />
      <FormularioDeStack armador={armador} escritorio />
      <FalloDeTipos armador={armador} />
      {grupos.map(({ titulo, pastel, tipos }) => (
        <GrupoEtiquetas
          key={titulo}
          titulo={titulo}
          pastel={pastel}
          escritorio
          claseTitulo="w-[180px] text-[1.05rem]"
          filas={[tipos.map(entrada => ({
            clave: entrada.tipo,
            texto: entrada.chip,
            nombre: nombreConCantidad(entrada),
            cantidad: entrada.cantidad,
            elegida: marcados.has(entrada.tipo),
            onTocar: () => tocar(entrada.tipo),
          }))]}
        />
      ))}
    </div>
  );
}

function Mobile({ armador, tituloRef, desplazamientoRef }) {
  const { grupos, elegidos, tocar } = armador;
  const apaisado = useMediaQuery('(max-height: 600px)', false);
  const fijoRef = useRef(null);
  const { activo, irA, registrar } = useGrupoEnVista(
    desplazamientoRef, fijoRef, grupos.map(g => g.titulo), !apaisado,
  );

  return (
    <>
      <h1 ref={tituloRef} tabIndex={-1} className="px-[16px] py-[16px] text-[1.5rem] font-extrabold text-t1 outline-none">
        {TITULO}
      </h1>
      <div ref={fijoRef} data-testid="cabecera" className={cn('bg-bg', !apaisado && 'sticky top-0 z-10')}>
        <Estante {...propsDeEstante(armador)} escritorio={false} />
        {grupos.length > 0 && <PestanasDeGrupo grupos={grupos} activo={activo} onIr={irA} />}
      </div>
      <div className="px-[16px] empty:hidden">
        <FalloDeTipos armador={armador} />
      </div>
      <ListaDeTipos grupos={grupos} elegidos={elegidos} onTocar={tocar} registrar={registrar} />
    </>
  );
}

export default function ElegirStack({ escritorio, ...props }) {
  return escritorio ? <Escritorio {...props} /> : <Mobile {...props} />;
}
