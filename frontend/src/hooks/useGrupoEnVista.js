import { useEffect, useRef, useState } from 'react';

const TOLERANCIA = 8;

function alturaDe(ref, fijo) {
  return fijo ? ref.current.getBoundingClientRect().height : 0;
}

export function useGrupoEnVista(desplazamientoRef, fijoRef, titulos, fijo) {
  const seccionesRef = useRef(new Map());
  const ancladoRef = useRef(null);
  const [activo, setActivo] = useState(null);
  const claves = titulos.join('|');

  useEffect(() => {
    const contenedor = desplazamientoRef.current;
    const orden = claves.split('|');
    contenedor.style.setProperty('--alto-fijo', `${alturaDe(fijoRef, fijo)}px`);

    function mirar() {
      if (ancladoRef.current === contenedor.scrollTop) return;
      ancladoRef.current = null;
      const linea = contenedor.getBoundingClientRect().top + alturaDe(fijoRef, fijo) + TOLERANCIA;
      const alFinal = contenedor.scrollTop > 0
        && contenedor.scrollTop + contenedor.clientHeight >= contenedor.scrollHeight - 1;
      const pasados = orden.filter(t => seccionesRef.current.get(t)?.getBoundingClientRect().top <= linea);
      setActivo((alFinal ? orden : pasados).at(-1) ?? orden[0]);
    }

    contenedor.addEventListener('scroll', mirar, { passive: true });
    return () => contenedor.removeEventListener('scroll', mirar);
  }, [desplazamientoRef, fijoRef, claves, fijo]);

  function irA(titulo) {
    const contenedor = desplazamientoRef.current;
    const seccion = seccionesRef.current.get(titulo);
    contenedor.scrollTop += seccion.getBoundingClientRect().top
      - contenedor.getBoundingClientRect().top - alturaDe(fijoRef, fijo);
    ancladoRef.current = contenedor.scrollTop;
    setActivo(titulo);
  }

  function registrar(titulo) {
    return elemento => {
      if (elemento) seccionesRef.current.set(titulo, elemento);
      else seccionesRef.current.delete(titulo);
    };
  }

  return { activo: titulos.includes(activo) ? activo : titulos[0], irA, registrar };
}
