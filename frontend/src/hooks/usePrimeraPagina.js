import { useState } from 'react';

export function usePrimeraPagina(items, clave) {
  const [estado, setEstado] = useState(() => ({ gen: 0, claves: new Set(), vacia: items.length === 0 }));
  const hay = items.length > 0;
  if (hay && estado.vacia) {
    setEstado({ gen: estado.gen + 1, claves: new Set(items.map(clave)), vacia: false });
  } else if (!hay && !estado.vacia) {
    setEstado({ ...estado, vacia: true });
  }
  return estado;
}
