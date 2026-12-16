import { useEffect, useState } from 'react';
import { fetchIndices, fetchRecomendacion } from '../api';

const INICIAL = { data: null, indices: null, loading: true, error: false };

export function useRecomendacion(url) {
  const [estado, setEstado] = useState(INICIAL);

  useEffect(() => {
    if (!url) {
      setEstado({ ...INICIAL, loading: false });
      return undefined;
    }
    setEstado(INICIAL);
    let montado = true;
    Promise.all([fetchRecomendacion(url), fetchIndices()])
      .then(([data, indices]) => {
        if (montado) setEstado({ data, indices, loading: false, error: false });
      })
      .catch(() => {
        if (montado) setEstado({ ...INICIAL, loading: false, error: true });
      });
    return () => { montado = false; };
  }, [url]);

  return estado;
}
