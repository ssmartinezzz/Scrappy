import { useCallback, useMemo } from 'react';
import { useOutletContext } from 'react-router-dom';
import { armarArbol, rubroDeCategoria } from '../../lib/filtros/arbol';
import { pastelDeRubro } from '../../lib/pasteles';
import { useMediaQuery } from '../../hooks/useMediaQuery';

export function useFiltros() {
  const { S, dispatch } = useOutletContext();
  const facets = S.facets ?? {};
  const arbol = useMemo(() => armarArbol(S.facets), [S.facets]);
  const elegir = useCallback(payload => dispatch({ type: 'SET_FILTER', payload, agrupar: true }), [dispatch]);
  const alternar = useCallback((type, v) => dispatch({ type, v }), [dispatch]);
  const rubroActivo = rubroDeCategoria(arbol, S.categorias[0]) || S.rubroFiltro || 'indumentaria';
  return { S, dispatch, facets, arbol, elegir, alternar, rubroActivo, pastel: pastelDeRubro(rubroActivo) };
}

export function useEscritorio() {
  return useMediaQuery('(min-width: 900px)');
}
