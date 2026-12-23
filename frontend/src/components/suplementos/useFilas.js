import { useState } from 'react';

function conEntradas(previas, elegidos) {
  const anteriores = new Map(previas.map(f => [f.item.tipo, f]));
  return elegidos.map(item => {
    const previa = anteriores.get(item.tipo);
    return { item, entra: !previa || previa.sale || previa.entra };
  });
}

function conSalidas(previas, filas) {
  const resultado = [...filas];
  previas.forEach((previa, indice) => {
    if (resultado.some(f => f.item.tipo === previa.item.tipo)) return;
    const antes = previas[indice - 1]?.item.tipo;
    const lugar = resultado.findIndex(f => f.item.tipo === antes) + 1;
    resultado.splice(lugar, 0, { item: previa.item, sale: true });
  });
  return resultado;
}

export function useFilas(elegidos, listo) {
  const firma = elegidos.map(e => e.tipo).join('|');
  const [estado, setEstado] = useState(() => ({ firma, listo, filas: elegidos.map(item => ({ item })) }));

  if (estado.firma !== firma || estado.listo !== listo) {
    const filas = estado.listo && listo
      ? conSalidas(estado.filas, conEntradas(estado.filas, elegidos))
      : elegidos.map(item => ({ item }));
    setEstado({ firma, listo, filas });
  }

  const vigentes = new Map(elegidos.map(item => [item.tipo, item]));

  function asentar(tipo) {
    setEstado(previo => ({
      ...previo,
      filas: previo.filas.map(f => (f.item.tipo === tipo ? { ...f, entra: false } : f)),
    }));
  }

  function soltar(tipo) {
    setEstado(previo => ({ ...previo, filas: previo.filas.filter(f => !(f.sale && f.item.tipo === tipo)) }));
  }

  return {
    filas: estado.filas.map(f => ({ ...f, item: vigentes.get(f.item.tipo) ?? f.item })),
    asentar,
    soltar,
  };
}
