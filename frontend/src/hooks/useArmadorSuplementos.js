import { useEffect, useMemo, useRef, useState } from 'react';
import { fetchSuplementosBuilder, fetchSuplementosTipos } from '../api';
import { TIPOS_INICIALES, agrupar, alternar, anotarVistos, ofrecidos } from '../lib/suplementos';

const SIN_TIPOS = 'No se pudieron cargar los suplementos.';
const SIN_CONEXION = 'Error al conectar con el servidor.';

function useTipos(setSeleccion) {
  const [lista, setLista] = useState([]);
  const [fallo, setFallo] = useState(false);
  const [intento, setIntento] = useState(0);
  const grupos = useMemo(() => agrupar(lista), [lista]);

  useEffect(() => {
    let vivo = true;
    fetchSuplementosTipos()
      .then(tipos => {
        if (!vivo) return;
        if (tipos.length === 0) {
          setFallo(true);
          return;
        }
        const disponibles = new Set(ofrecidos(tipos).map(t => t.tipo));
        setLista(tipos);
        setSeleccion(previa => previa.filter(tipo => disponibles.has(tipo)));
      })
      .catch(() => {
        if (vivo) setFallo(true);
      });
    return () => { vivo = false; };
  }, [intento, setSeleccion]);

  function reintentar() {
    setFallo(false);
    setIntento(n => n + 1);
  }

  return { grupos, errorDeTipos: fallo ? SIN_TIPOS : null, reintentar };
}

export function useArmadorSuplementos() {
  const [seleccion, setSeleccion] = useState(TIPOS_INICIALES);
  const [presupuesto, setPresupuesto] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);
  const [resultado, setResultado] = useState(null);
  const [vistos, setVistos] = useState({});
  const controlRef = useRef(null);
  const tipos = useTipos(setSeleccion);

  useEffect(() => () => controlRef.current?.abort(), []);

  const porTipo = new Map(tipos.grupos.flatMap(g => g.tipos).map(t => [t.tipo, t]));
  const elegidos = seleccion.map(tipo => porTipo.get(tipo)).filter(Boolean);

  async function pedir(previos) {
    controlRef.current?.abort();
    controlRef.current = new AbortController();
    const { signal } = controlRef.current;
    setLoading(true);
    setError(null);
    try {
      const data = await fetchSuplementosBuilder({
        tipos: elegidos.map(e => e.tipo),
        presupuesto: presupuesto ? Number(presupuesto) : 0,
        excluir: Object.values(previos).flat(),
      }, { signal });
      if (signal.aborted) return;
      const picks = data?.picks ?? [];
      setResultado({ picks, sinStock: data?.sinStock ?? [] });
      setVistos(anotarVistos(previos, picks));
    } catch {
      if (!signal.aborted) setError(SIN_CONEXION);
    } finally {
      if (!signal.aborted) setLoading(false);
    }
  }

  function generar() {
    if (elegidos.length === 0) return;
    setResultado(null);
    void pedir({});
  }

  function regenerar() {
    void pedir(vistos);
  }

  function volver() {
    controlRef.current?.abort();
    setLoading(false);
    setError(null);
    setResultado(null);
  }

  function tocar(tipo) {
    setSeleccion(previa => alternar(previa, tipo));
  }

  const armado = resultado !== null && (resultado.picks.length > 0 || resultado.sinStock.length > 0);

  return {
    ...tipos,
    elegidos,
    tocar,
    presupuesto,
    setPresupuesto,
    loading,
    error,
    resultado,
    armado,
    vacia: !loading && !error && resultado !== null && !armado,
    generar,
    regenerar,
    volver,
  };
}
