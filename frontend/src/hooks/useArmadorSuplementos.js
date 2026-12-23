import { useEffect, useMemo, useRef, useState } from 'react';
import { fetchSuplementosBuilder, fetchSuplementosTipos } from '../api';
import {
  TIPOS_INICIALES, agrupar, alternar, anotarVistos, excluirDeCambio, excluirDeTodo, ofrecidos, presupuestoRestante,
  sugerencias, totalDe,
} from '../lib/suplementos';
import { ESCALON_DE_PRODUCTO_MS, escalon } from '../lib/motion';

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

function todasNuevas(picks) {
  return Object.fromEntries(picks.map(
    (p, i) => [p.tipo, { modo: 'nuevo', espera: escalon(i) * ESCALON_DE_PRODUCTO_MS }],
  ));
}

const unaCambiada = anterior => ({ [anterior.tipo]: { modo: 'cambio', anterior } });

function useFotos() {
  const [fotos, setFotos] = useState({});

  function ajustar(tipo, campo) {
    setFotos(previas => (previas[tipo]?.[campo]
      ? { ...previas, [tipo]: { ...previas[tipo], [campo]: undefined } }
      : previas));
  }

  return {
    fotos,
    setFotos,
    asentar: tipo => ajustar(tipo, 'modo'),
    soltarAnterior: tipo => ajustar(tipo, 'anterior'),
    sinEntrada: () => setFotos({}),
  };
}

async function pedirStack(pedido, signal) {
  const data = await fetchSuplementosBuilder(pedido, { signal });
  if (!data) throw new Error(SIN_CONEXION);
  return { picks: data.picks ?? [], sinStock: data.sinStock ?? [] };
}

async function pedirUno(tipo, presupuesto, excluir, signal) {
  const { picks } = await pedirStack({ tipos: [tipo], presupuesto, excluir }, signal);
  return picks.find(p => p.tipo === tipo);
}

async function buscarOtro(actual, presupuesto, excluir, signal) {
  const distinto = async lista => {
    const pick = await pedirUno(actual.tipo, presupuesto, lista, signal);
    return pick?.url === actual.url ? undefined : pick;
  };
  const primero = await distinto(excluir);
  if (primero || signal.aborted || excluir.length <= 1) return primero;
  return distinto([actual.url]);
}

export function useArmadorSuplementos() {
  const [seleccion, setSeleccion] = useState(TIPOS_INICIALES);
  const [presupuesto, setPresupuesto] = useState('');
  const [enCurso, setEnCurso] = useState(null);
  const [error, setError] = useState(null);
  const [resultado, setResultado] = useState(null);
  const [vistos, setVistos] = useState({});
  const [aviso, setAviso] = useState(null);
  const [vuelta, setVuelta] = useState(null);
  const [sumado, setSumado] = useState(null);
  const controlRef = useRef(null);
  const tipos = useTipos(setSeleccion);
  const { setFotos, ...movimiento } = useFotos();

  useEffect(() => () => controlRef.current?.abort(), []);

  const porTipo = new Map(tipos.grupos.flatMap(g => g.tipos).map(t => [t.tipo, t]));
  const elegidos = seleccion.map(tipo => porTipo.get(tipo)).filter(Boolean);
  const loading = enCurso?.accion === 'armar';

  function cortar() {
    controlRef.current?.abort();
    setEnCurso(null);
    setError(null);
    setAviso(null);
    setVuelta(null);
    setSumado(null);
    setFotos({});
  }

  async function ejecutar(curso, accion) {
    cortar();
    controlRef.current = new AbortController();
    const { signal } = controlRef.current;
    setEnCurso(curso);
    try {
      await accion(signal);
    } catch {
      if (!signal.aborted) setError(SIN_CONEXION);
    } finally {
      if (!signal.aborted) setEnCurso(null);
    }
  }

  function generar() {
    if (elegidos.length === 0) return;
    setResultado(null);
    const monto = presupuesto ? Number(presupuesto) : 0;
    void ejecutar({ accion: 'armar' }, async signal => {
      const data = await fetchSuplementosBuilder(
        { tipos: elegidos.map(e => e.tipo), presupuesto: monto, excluir: [] },
        { signal },
      );
      if (signal.aborted) return;
      const picks = data?.picks ?? [];
      setResultado({ picks, sinStock: data?.sinStock ?? [], presupuesto: monto });
      setVistos(anotarVistos({}, picks));
      setFotos(todasNuevas(picks));
    });
  }

  function cambiarTodo() {
    void ejecutar({ accion: 'todo' }, async signal => {
      const { picks, sinStock } = resultado;
      const enStack = [...picks.map(p => p.tipo), ...sinStock];
      const nuevo = await pedirStack({
        tipos: enStack,
        presupuesto: resultado.presupuesto,
        excluir: excluirDeTodo(vistos, enStack, picks),
      }, signal);
      if (signal.aborted) return;
      setResultado({ ...nuevo, presupuesto: resultado.presupuesto });
      setVistos(anotarVistos(vistos, nuevo.picks));
      setFotos(todasNuevas(nuevo.picks));
    });
  }

  function reemplazar(pick) {
    setResultado(previo => ({ ...previo, picks: previo.picks.map(p => (p.tipo === pick.tipo ? pick : p)) }));
  }

  function cambiar(tipo) {
    void ejecutar({ accion: 'cambiar', tipo }, async signal => {
      const actual = resultado.picks.find(p => p.tipo === tipo);
      const resto = presupuestoRestante(resultado.presupuesto, totalDe(resultado.picks) - actual.precio);
      const nuevo = await buscarOtro(actual, resto, excluirDeCambio(actual.url, vistos[tipo]), signal);
      if (signal.aborted) return;
      if (!nuevo) {
        setAviso({ accion: 'cambiar', tipo });
        return;
      }
      reemplazar(nuevo);
      setVistos(anotarVistos(vistos, [nuevo]));
      setVuelta({ tipo, anterior: actual });
      setFotos(unaCambiada(actual));
    });
  }

  function sumar(tipo) {
    void ejecutar({ accion: 'sumar', tipo }, async signal => {
      const resto = presupuestoRestante(resultado.presupuesto, totalDe(resultado.picks));
      const nuevo = await pedirUno(tipo, resto, [], signal);
      if (signal.aborted) return;
      if (!nuevo) {
        setAviso({ accion: 'sumar', tipo });
        return;
      }
      setResultado(previo => ({ ...previo, picks: [...previo.picks, nuevo] }));
      setVistos(anotarVistos(vistos, [nuevo]));
      setSeleccion(previa => (previa.includes(tipo) ? previa : [...previa, tipo]));
      setSumado(tipo);
      setFotos({ [tipo]: { modo: 'nuevo' } });
    });
  }

  function deshacer() {
    const reemplazada = resultado.picks.find(p => p.tipo === vuelta.tipo);
    cortar();
    reemplazar(vuelta.anterior);
    setFotos(unaCambiada(reemplazada));
  }

  function volver() {
    cortar();
    setResultado(null);
  }

  function tocar(tipo) {
    setSeleccion(previa => alternar(previa, tipo));
  }

  const armado = resultado !== null && (resultado.picks.length > 0 || resultado.sinStock.length > 0);
  const enStack = armado ? [...resultado.picks.map(p => p.tipo), ...resultado.sinStock] : [];

  return {
    ...tipos,
    ...movimiento,
    elegidos,
    porTipo,
    sugeridos: armado ? sugerencias([...porTipo.values()], enStack) : [],
    tocar,
    presupuesto,
    setPresupuesto,
    loading,
    enCurso,
    error,
    resultado,
    armado,
    vacia: !loading && !error && resultado !== null && !armado,
    aviso,
    vuelta,
    sumado,
    generar,
    cambiarTodo,
    cambiar,
    sumar,
    deshacer,
    volver,
  };
}
