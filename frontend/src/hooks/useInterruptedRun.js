import { useCallback, useEffect, useState } from 'react';

import { descartarInterrumpida, fetchInterrumpida, retomarScrape } from '../api';

export function useInterruptedRun(enabled) {
  const [run, setRun]     = useState(null);
  const [busy, setBusy]   = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!enabled) return undefined;
    let alive = true;
    void fetchInterrumpida()
      .catch(() => null)
      .then(r => {
        if (!alive) return;
        setRun(r?.hayInterrumpida ? r : null);
      });
    return () => { alive = false; };
  }, [enabled]);

  const dismiss = useCallback(async () => {
    setBusy(true);
    setError('');
    try {
      await descartarInterrumpida();
    } catch {
    } finally {
      setBusy(false);
      setRun(null);
    }
  }, []);

  const retomar = useCallback(async () => {
    setBusy(true);
    setError('');
    try {
      const r = await retomarScrape();
      if (!r?.retomando) {
        setError(r?.mensaje || 'No se pudo retomar la corrida.');
        return false;
      }
      setRun(null);
      return true;
    } catch {
      setError('No se pudo contactar al servidor.');
      return false;
    } finally {
      setBusy(false);
    }
  }, []);

  return { run, busy, error, dismiss, retomar };
}
