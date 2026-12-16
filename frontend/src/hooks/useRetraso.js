import { useEffect, useState } from 'react';

export function useRetraso(activo, ms) {
  const [listo, setListo] = useState(false);
  useEffect(() => {
    if (!activo) {
      setListo(false);
      return undefined;
    }
    const temporizador = setTimeout(() => setListo(true), ms);
    return () => clearTimeout(temporizador);
  }, [activo, ms]);
  return activo && listo;
}
