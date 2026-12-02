import { useCallback, useEffect, useRef, useState } from 'react';

import { readStatus } from '../lib/readStatus';
import { useScrapeStatus, useStreamState } from './EventStreamProvider';

const TERMINAL = new Set(['DONE', 'ERROR']);

export function useScrapeStatusPolling() {
  const live = useScrapeStatus();
  const stream = useStreamState();

  const [view, setView] = useState({ status: 'IDLE', mensaje: '', progreso: null, totalProds: 0, tieneData: false });
  const [readFailed, setReadFailed] = useState(false);
  const [runInFlightAtMount, setRunInFlightAtMount] = useState(false);

  const firstStatusSeen = useRef(false);
  const streamSeen = useRef(false);
  const pushes = useRef(0);
  const onDone = useRef(null);

  const apply = useCallback(st => {
    setView(prev => ({
      status: st.status || 'IDLE',
      mensaje: st.mensaje || '',
      progreso: st.progreso || null,
      tieneData: !!st.tieneData,
      totalProds: st.tieneData ? (st.total || 0) : prev.totalProds,
    }));
    if (!firstStatusSeen.current) {
      firstStatusSeen.current = true;
      if (st.status === 'RUNNING') setRunInFlightAtMount(true);
    }
  }, []);

  useEffect(() => {
    let alive = true;
    void readStatus().then(st => {
      if (!alive || streamSeen.current) return;
      if (!st) { setReadFailed(true); return; }
      setReadFailed(false);
      apply(st);
    });
    return () => { alive = false; };
  }, [apply]);

  useEffect(() => {
    if (!live) return;
    streamSeen.current = true;
    pushes.current++;
    setReadFailed(false);
    apply(live);
  }, [live, apply]);

  useEffect(() => {
    if (!TERMINAL.has(view.status) || !onDone.current) return;
    const done = onDone.current;
    onDone.current = null;
    done();
  }, [view.status]);

  const watchRun = useCallback((done, { reconcile = false } = {}) => {
    onDone.current = done;
    if (!reconcile) return;
    const pushesBefore = pushes.current;
    void readStatus().then(st => {
      if (pushes.current !== pushesBefore) return;
      if (!st) { setReadFailed(true); return; }
      setReadFailed(false);
      apply(st);
    });
  }, [apply]);

  const markRunning = useCallback(() => {
    setView(prev => ({ ...prev, status: 'RUNNING' }));
    setReadFailed(false);
  }, []);

  return {
    ...view,
    backendUnreachable: readFailed || stream.phase === 'reconnecting',
    runInFlightAtMount,
    watchRun,
    markRunning,
  };
}
