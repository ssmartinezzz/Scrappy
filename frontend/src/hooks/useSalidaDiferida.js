import { useCallback, useState } from 'react';

export function useSalidaDiferida(actual) {
  const [estado, setEstado] = useState({ visto: actual, previo: actual, aperturas: actual ? 1 : 0 });
  if (actual !== estado.previo) {
    setEstado({
      visto: actual ?? estado.visto,
      previo: actual,
      aperturas: actual ? estado.aperturas + 1 : estado.aperturas,
    });
  }
  const terminar = useCallback(() => setEstado(previo => ({ ...previo, visto: null })), []);
  return {
    valor: actual ?? estado.visto,
    saliendo: !actual && !!estado.visto,
    aperturas: estado.aperturas,
    terminar,
  };
}
