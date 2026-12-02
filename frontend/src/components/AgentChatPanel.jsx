import { useEffect, useId, useLayoutEffect, useRef, useState } from 'react';
import { AnimatePresence, motion, useDragControls, useMotionValue } from 'framer-motion';
import { MessageSquare, X, Sparkles, Send } from 'lucide-react';
import { cn } from '@/lib/utils';
import { renderRichText } from '@/lib/richText';
import { fetchAgentModels, askAgent, applyProposal } from '../api';

const STORAGE_KEY = 'agentChat:v1';

const STORAGE_TTL_MS = 30 * 60 * 1000;

const MAX_MESSAGES = 100;
const MAX_PROPOSALS = 20;
const MAX_TEXT_LEN = 4000;
const MAX_FIELD_LEN = 500;

const MAX_TRACE_STEPS = 8;
const MAX_TRACE_CALLS = 6;
const MAX_TRACE_ARG_KEYS = 8;
const MAX_TRACE_ARG_LEN = 500;

const PROPOSAL_FIELDS = [
  'url',
  'nombreProducto',
  'categoriaActual',
  'categoriaPropuesta',
  'subCategoriaPropuesta',
  'marcaPropuesta',
  'generoPropuesto',
];

const asString = (v, max) => (typeof v === 'string' ? v.slice(0, max) : '');

const isHttpUrl = (v) => {
  try {
    return ['http:', 'https:'].includes(new URL(v).protocol);
  } catch {
    return false;
  }
};

function sanitizeArgs(raw) {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return {};
  const clean = {};
  for (const [k, v] of Object.entries(raw).slice(0, MAX_TRACE_ARG_KEYS)) {
    const key = k.slice(0, MAX_TRACE_ARG_LEN);
    if (typeof v === 'string') clean[key] = v.slice(0, MAX_TRACE_ARG_LEN);
    else if (typeof v === 'number' || typeof v === 'boolean') clean[key] = v;
  }
  return clean;
}

function sanitizeTrace(raw) {
  if (!Array.isArray(raw)) return [];
  return raw
    .slice(0, MAX_TRACE_STEPS)
    .map(step => ({
      calls: (Array.isArray(step?.calls) ? step.calls : [])
        .slice(0, MAX_TRACE_CALLS)
        .map(c => ({ name: asString(c?.name, MAX_FIELD_LEN), arguments: sanitizeArgs(c?.arguments) }))
        .filter(c => c.name),
    }))
    .filter(step => step.calls.length > 0);
}

function sanitizeMessage(m) {
  if (!m || typeof m !== 'object') return null;
  if (m.role !== 'user' && m.role !== 'assistant') return null;
  const text = asString(m.text, MAX_TEXT_LEN);
  if (!text) return null;
  const trace = m.role === 'assistant' ? sanitizeTrace(m.trace) : [];
  return trace.length > 0 ? { role: m.role, text, trace } : { role: m.role, text };
}

const CONFLICTO_FIELDS = ['categoria', 'marca', 'genero', 'subCategoria'];

function sanitizeProposal(p) {
  if (!p || typeof p !== 'object') return null;
  const clean = {};
  for (const f of PROPOSAL_FIELDS) clean[f] = asString(p[f], MAX_FIELD_LEN);
  if (!isHttpUrl(clean.url) || !clean.categoriaPropuesta) return null;
  if (typeof p._applied === 'boolean') clean._applied = p._applied;
  if (p._mensaje !== undefined) clean._mensaje = asString(p._mensaje, MAX_FIELD_LEN);
  if (p._conflicto && typeof p._conflicto === 'object') {
    const conflicto = {};
    for (const f of CONFLICTO_FIELDS) conflicto[f] = asString(p._conflicto[f], MAX_FIELD_LEN);
    clean._conflicto = conflicto;
  }
  if (typeof p._turn === 'number') clean._turn = p._turn;
  if (typeof p._cid === 'number') clean._cid = p._cid;
  return clean;
}

function sanitizeSnapshot(raw) {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return null;
  const rawMessages = Array.isArray(raw.messages) ? raw.messages : [];
  const messages = rawMessages.slice(-MAX_MESSAGES).map(sanitizeMessage).filter(Boolean);
  const truncated = rawMessages.length > MAX_MESSAGES;
  const proposals = (Array.isArray(raw.proposals) ? raw.proposals : [])
    .slice(-MAX_PROPOSALS)
    .map(sanitizeProposal)
    .filter(Boolean)
    .map(p => {
      if (!truncated || p._turn === undefined) return p;
      const { _turn, ...rest } = p;
      return rest;
    });
  return {
    open: raw.open === true,
    model: asString(raw.model, MAX_FIELD_LEN),
    messages,
    proposals,
  };
}

function nextCid(proposals) {
  let max = 0;
  for (const p of proposals) {
    if (typeof p._cid === 'number' && p._cid > max) max = p._cid;
  }
  return max + 1;
}

function appendProposals(prev, incoming, turnIndex) {
  if (!incoming || incoming.length === 0) return prev;
  let cid = nextCid(prev);
  const tagged = incoming.map(p => {
    const withCid = { ...p, _cid: cid++ };
    return typeof turnIndex === 'number' ? { ...withCid, _turn: turnIndex } : withCid;
  });
  return [...prev, ...tagged].slice(-MAX_PROPOSALS);
}

function anchorGroups(messages, proposals) {
  const byTurn = new Map();
  const trailing = [];
  proposals.forEach((proposal, idx) => {
    const entry = { proposal, idx };
    if (typeof proposal._turn === 'number' && proposal._turn >= 0 && proposal._turn < messages.length) {
      if (!byTurn.has(proposal._turn)) byTurn.set(proposal._turn, []);
      byTurn.get(proposal._turn).push(entry);
    } else {
      trailing.push(entry);
    }
  });
  return { byTurn, trailing };
}

const proposalRenderKey = ({ proposal, idx }) => (typeof proposal._cid === 'number' ? proposal._cid : `legacy-${idx}`);

const proposalIdentity = (p) => (typeof p._cid === 'number' ? p._cid : p);

const appliedNotice = (proposal) =>
  `Cambio aplicado en el catálogo: «${proposal.nombreProducto}» → categoría ${proposal.categoriaPropuesta}.`;

const OPTIONAL_FIELD_LABELS = {
  subCategoriaPropuesta: 'Subcategoría',
  marcaPropuesta: 'Marca',
  generoPropuesto: 'Género',
};

function disclosureRows(proposal) {
  const categoryChanged = proposal.categoriaPropuesta !== proposal.categoriaActual;
  const optionalRows = Object.entries(OPTIONAL_FIELD_LABELS)
    .filter(([field]) => typeof proposal[field] === 'string' && proposal[field].trim() !== '')
    .map(([field, label]) => ({ field, label, value: proposal[field] }));
  return { categoryChanged, optionalRows };
}

function loadPersisted() {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY);
    const parsed = raw ? JSON.parse(raw) : null;
    if (!parsed || typeof parsed !== 'object') return null;
    const age = Date.now() - parsed.savedAt;
    if (Number.isNaN(age) || age >= STORAGE_TTL_MS) {
      sessionStorage.removeItem(STORAGE_KEY);
      return null;
    }
    return sanitizeSnapshot(parsed);
  } catch {
    return null;
  }
}

const SUGGESTED_PROMPTS = [
  'Buscá remeras oversize en el catálogo',
  '¿Qué productos hay de la marca Nike?',
  'Mostrame un buzo y cómo está clasificado',
  'Revisá la categoría de un pantalón cargo',
];

const panelVariants = {
  hidden:  { opacity: 0, y: 20, scale: 0.95 },
  visible: { opacity: 1, y: 0, scale: 1, transition: { type: 'spring', damping: 26, stiffness: 320 } },
  exit:    { opacity: 0, y: 20, scale: 0.95, transition: { duration: 0.15 } },
};

export default function AgentChatPanel() {
  const modelSelectId = useId();
const [restored] = useState(loadPersisted);
  const [open, setOpen] = useState(!!restored?.open);
  const [models, setModels] = useState({ available: [], default: '' });
  const [model, setModel] = useState(restored?.model || '');
  const [messages, setMessages] = useState(restored?.messages || []);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [scrapeWait, setScrapeWait] = useState(false);
  const [proposals, setProposals] = useState(restored?.proposals || []);
  const [notice, setNotice] = useState(null);
  const scrollRef = useRef(null);

  const boundsRef = useRef(null);
  const dockRef = useRef(null);
  const dragControls = useDragControls();
  const draggingRef = useRef(false);
  const x = useMotionValue(0);
  const y = useMotionValue(0);
  const [flipped, setFlipped] = useState(false);

  const clampIntoView = () => {
    const el = dockRef.current;
    if (!el || typeof el.getBoundingClientRect !== 'function') return;
    const r = el.getBoundingClientRect();
    if (!r.width && !r.height) return;
    const m = 8;
    let dx = 0;
    let dy = 0;
    if (r.right > window.innerWidth - m) dx = window.innerWidth - m - r.right;
    if (r.left + dx < m) dx += m - (r.left + dx);
    if (r.bottom > window.innerHeight - m) dy = window.innerHeight - m - r.bottom;
    if (r.top + dy < m) dy += m - (r.top + dy);
    if (dx) x.set(x.get() + dx);
    if (dy) y.set(y.get() + dy);
  };

  const endDrag = () => {
    const r = dockRef.current?.getBoundingClientRect?.();
    if (r) setFlipped(r.top + r.height / 2 < window.innerHeight / 2);
    setTimeout(() => { draggingRef.current = false; }, 0);
  };

  const toggleOpen = () => {
    if (draggingRef.current) return;
    setOpen(o => !o);
  };

  useEffect(() => {
    window.addEventListener('resize', clampIntoView);
    return () => window.removeEventListener('resize', clampIntoView);
  }, []);

  useLayoutEffect(() => { clampIntoView(); }, [open]);

  useEffect(() => {
    fetchAgentModels().then(m => {
      if (!m) return;
      setModels(m);
      setModel(prev => (m.available?.includes(prev) ? prev : (m.default || '')));
    }).catch(() => {
    });
  }, []);

  useEffect(() => {
    try {
      sessionStorage.setItem(
        STORAGE_KEY,
        JSON.stringify({ savedAt: Date.now(), open, model, messages, proposals }),
      );
    } catch {
    }
  }, [open, model, messages, proposals]);

  useEffect(() => {
    scrollRef.current?.scrollTo({ top: scrollRef.current.scrollHeight, behavior: 'smooth' });
  }, [messages, proposals, notice, sending, open]);

  const runTurn = async (historyForApi, turnIndex) => {
    setSending(true);
    setScrapeWait(false);
    setNotice(null);

    let resp;
    try {
      resp = await askAgent(historyForApi, model || undefined);
    } catch {
      setNotice({ kind: 'failure', text: 'No se pudo consultar al agente.' });
      return;
    } finally {
      setSending(false);
    }

    if (resp?.scraping) { setScrapeWait(true); return; }
    if (resp?.error) {
      setNotice({ kind: 'failure', text: resp.mensaje });
      return;
    }

    if (resp.outcome === 'ungrounded') {
      setNotice({ kind: 'ungrounded', text: resp.assistantText });
      return;
    }
    if (resp.outcome === 'exhausted') {
      setNotice({ kind: 'exhausted', text: resp.assistantText });
      setProposals(ps => appendProposals(ps, resp.proposals, null));
      return;
    }
    const trace = sanitizeTrace(resp.trace);
    setMessages(m => [...m, trace.length > 0
      ? { role: 'assistant', text: resp.assistantText, trace }
      : { role: 'assistant', text: resp.assistantText }]);
    setProposals(ps => appendProposals(ps, resp.proposals, turnIndex));
  };

  const send = async (preset) => {
    const text = (preset ?? input).trim();
    if (!text || sending) return;
    const nextMessages = [...messages, { role: 'user', text }];
    setMessages(nextMessages);
    setInput('');
    const turnIndex = nextMessages.length;
    await runTurn(nextMessages, turnIndex);
  };

  const retry = () => {
    if (sending) return;
    void runTurn(messages, messages.length);
  };

  const confirmProposal = async (proposal) => {
    if (sending) return;
    const res = await applyProposal(proposal);
    if (res?.scraping) { setScrapeWait(true); return; }
    if (res?.codigo === 'conflicto_stale') {
      setProposals(ps => ps.map(p => proposalIdentity(p) === proposalIdentity(proposal)
        ? { ...p, _conflicto: res.actual || {} }
        : p));
      return;
    }
    setProposals(ps => ps.map(p => proposalIdentity(p) === proposalIdentity(proposal)
      ? { ...p, _applied: !!res?.ok, _mensaje: res?.mensaje }
      : p));
    if (res?.ok) {
      setMessages(m => [...m, { role: 'assistant', text: appliedNotice(proposal) }]);
    }
  };

  const rejectProposal = (proposal) => {
    setProposals(ps => ps.filter(p => proposalIdentity(p) !== proposalIdentity(proposal)));
  };

  const requeryProposal = (proposal) => {
    setProposals(ps => ps.filter(p => proposalIdentity(p) !== proposalIdentity(proposal)));
    void send(`Volvé a revisar la clasificación de ${proposal.url} — la propuesta anterior quedó desactualizada.`);
  };

  const anchoredProposals = anchorGroups(messages, proposals);

  const renderProposalCard = (entry) => (
    <ProposalCard
      key={proposalRenderKey(entry)}
      proposal={entry.proposal}
      onConfirm={confirmProposal}
      onReject={rejectProposal}
      onRequery={requeryProposal}
      busy={sending}
    />
  );

  return (
    <div ref={boundsRef} className="pointer-events-none fixed inset-0 z-[60]">
      <motion.div
        ref={dockRef}
        drag
        dragListener={false}
        dragControls={dragControls}
        dragConstraints={boundsRef}
        dragElastic={0}
        dragMomentum={false}
        onDragStart={() => { draggingRef.current = true; }}
        onDragEnd={endDrag}
        style={{ x, y, bottom: 'calc(88px + var(--compare-bar-h, 0px))' }}
        className={cn(
          'pointer-events-auto absolute right-4 flex w-max items-end gap-3 sm:right-6',
          flipped ? 'flex-col-reverse' : 'flex-col',
        )}
      >
      <AnimatePresence>
        {open && (
          <motion.div
            key="agent-panel"
            variants={panelVariants}
            initial="hidden"
            animate="visible"
            exit="exit"
            className="flex max-h-[70vh] w-[min(380px,calc(100vw-2rem))] flex-col overflow-hidden rounded-card border border-border bg-s2 shadow-2xl"
          >
            <div className="flex items-center justify-between gap-2 border-b border-border bg-s1 px-4 py-3">
              <div className="flex items-center gap-2">
                <div className="flex h-8 w-8 items-center justify-center rounded-full bg-primary/15 text-primary">
                  <Sparkles className="h-4 w-4" />
                </div>
                <div>
                  <div className="text-[.8rem] font-bold leading-tight text-t1">Agente del catálogo</div>
                  <div className="text-[.62rem] text-t4">Propone · vos confirmás</div>
                </div>
              </div>
              <button
                onClick={() => setOpen(false)}
                className="rounded-full p-1 text-t3 transition-colors hover:bg-s3 hover:text-t1"
                aria-label="Cerrar"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="border-b border-border px-4 py-2">
              <label htmlFor={modelSelectId} className="mb-1 block text-[.58rem] font-semibold uppercase tracking-wide text-t4">Modelo</label>
              <select
                id={modelSelectId}
                value={model}
                onChange={e => setModel(e.target.value)}
                className="w-full rounded-btn border border-bd2 bg-s1 px-2 py-1.5 text-[.72rem] text-t2 outline-none transition-colors focus:border-primary"
              >
                {models.available.length === 0 && <option value="">(sin modelos disponibles)</option>}
                {models.available.map(m => (
                  <option key={m} value={m}>{m}{m === models.default ? ' (default)' : ''}</option>
                ))}
              </select>
            </div>

            <div ref={scrollRef} className="flex flex-1 flex-col gap-2 overflow-y-auto px-4 py-3">
              {messages.length === 0 && !scrapeWait && (
                <div className="flex flex-col gap-2.5">
                  <div className="text-[.72rem] leading-relaxed text-t2">
                    Preguntame sobre un producto del catálogo — puedo buscarlo, verlo y proponerte una
                    re-clasificación. Nada se guarda hasta que confirmes.
                  </div>
                  <div className="text-[.58rem] font-semibold uppercase tracking-wide text-t3">
                    Para empezar
                  </div>
                  <div className="flex flex-col items-start gap-1.5">
                    {SUGGESTED_PROMPTS.map(p => (
                      <button
                        key={p}
                        onClick={() => send(p)}
                        disabled={sending}
                        className="rounded-full border border-bd2 bg-s1 px-3 py-1.5 text-left text-[.7rem] text-t2 transition-colors hover:border-primary hover:text-primary disabled:opacity-40"
                      >
                        {p}
                      </button>
                    ))}
                  </div>
                </div>
              )}
              {messages.map((m, i) => (
                <div key={i} className="flex flex-col gap-2">
                  <div
                    className={cn(
                      'flex max-w-[85%] flex-col rounded-2xl px-3 py-2 text-[.75rem] leading-snug',
                      m.role === 'user'
                        ? 'self-end rounded-tr-sm bg-primary text-on-accent'
                        : 'self-start rounded-tl-sm bg-s3 text-t2 [&_a]:text-primary',
                    )}
                  >
                    {m.role === 'assistant' ? renderRichText(m.text) : m.text}
                  </div>
                  {(anchoredProposals.byTurn.get(i) || []).map(renderProposalCard)}
                </div>
              ))}
              {anchoredProposals.trailing.map(renderProposalCard)}
              {sending && <div className="self-start text-[.7rem] italic text-t4">Pensando…</div>}
              {scrapeWait && (
                <div className="text-[.72rem] italic text-warning">
                  Hay un scraping en curso — esperá a que termine para usar el agente.
                </div>
              )}
              {notice && (
                <div
                  className={cn(
                    'rounded-card border px-3 py-2 text-[.72rem] italic leading-snug',
                    notice.kind === 'failure'
                      ? 'border-danger/40 bg-danger/10 text-danger'
                      : 'border-bd2 bg-s3 text-t3',
                  )}
                >
                  <span>{notice.text}</span>
                  {notice.kind === 'failure' && (
                    <button
                      onClick={retry}
                      disabled={sending}
                      className="ml-2 rounded-btn border border-danger px-2 py-0.5 font-semibold not-italic text-danger transition-colors hover:bg-danger hover:text-on-accent disabled:opacity-40"
                    >
                      Reintentar
                    </button>
                  )}
                </div>
              )}
            </div>

            <div className="flex items-center gap-2 border-t border-border bg-s1 px-3 py-2.5">
              <input
                value={input}
                onChange={e => setInput(e.target.value)}
                onKeyDown={e => { if (e.key === 'Enter') void send(); }}
                placeholder="Preguntale al agente…"
                className="flex-1 rounded-full border border-bd2 bg-s1 px-3 py-2 text-[.75rem] text-t1 outline-none transition-colors focus:border-primary"
              />
              <button
                onClick={() => send()}
                disabled={sending || !input.trim()}
                className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-primary text-on-accent transition hover:bg-primary2 disabled:opacity-40"
                aria-label="Enviar"
              >
                <Send className="h-4 w-4" />
              </button>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      <motion.button
        whileHover={{ scale: 1.05 }}
        whileTap={{ scale: 0.95 }}
        onPointerDown={e => dragControls.start(e)}
        onClick={toggleOpen}
        title="Ask Agent"
        style={{ touchAction: 'none' }}
        className={cn(
          'flex h-14 w-14 cursor-grab items-center justify-center rounded-full text-on-accent shadow-2xl transition-colors active:cursor-grabbing',
          open ? 'bg-danger' : 'bg-primary hover:bg-primary2',
        )}
      >
        {open ? <X className="h-6 w-6" /> : <MessageSquare className="h-6 w-6" />}
      </motion.button>
      </motion.div>
    </div>
  );
}

function ProposalCard({ proposal, onConfirm, onReject, onRequery, busy }) {
  const applied = proposal._applied;
  const conflicto = proposal._conflicto;
  const { categoryChanged, optionalRows } = disclosureRows(proposal);
  return (
    <div className="rounded-card border border-primary/25 bg-primary/[.08] px-3 py-2.5 text-[.72rem]">
      <div className="mb-1 font-bold text-t1">{proposal.nombreProducto}</div>
      {categoryChanged && (
        <div className="text-t3">
          <span className="text-t4">{proposal.categoriaActual}</span>
          {' → '}
          <strong className="text-primary">{proposal.categoriaPropuesta}</strong>
        </div>
      )}
      {optionalRows.map(row => (
        <div key={row.field} className="mt-0.5 text-t3">
          <span className="text-t4">Se guardará / {row.label}:</span>{' '}
          <strong className="text-primary">{row.value}</strong>
        </div>
      ))}
      {!categoryChanged && !conflicto && (
        <div className="mt-1.5 text-t4">La categoría no cambia.</div>
      )}
      {conflicto ? (
        <>
          <div className="mt-1.5 text-warning">
            El producto cambió desde que se generó esta propuesta.
          </div>
          <div className="mt-1 text-t3">
            Categoría actual: <strong className="text-t2">{conflicto.categoria || '—'}</strong>
          </div>
          <div className="mt-2 flex gap-2">
            <button
              onClick={() => onRequery(proposal)}
              disabled={busy}
              className="rounded-btn border border-primary px-3 py-1 font-semibold text-primary transition-colors hover:bg-primary hover:text-on-accent disabled:opacity-40"
            >
              Volver a consultar
            </button>
            <button
              onClick={() => onReject(proposal)}
              className="rounded-btn border border-bd2 px-3 py-1 font-semibold text-t3 transition-colors hover:border-t3"
            >
              Descartar
            </button>
          </div>
        </>
      ) : (
        <>
          {applied === undefined && (
            <div className="mt-2 flex gap-2">
              <button
                onClick={() => onConfirm(proposal)}
                disabled={busy}
                className="rounded-btn border border-primary px-3 py-1 font-semibold text-primary transition-colors hover:bg-primary hover:text-on-accent disabled:opacity-40"
              >
                Sí
              </button>
              <button
                onClick={() => onReject(proposal)}
                className="rounded-btn border border-bd2 px-3 py-1 font-semibold text-t3 transition-colors hover:border-t3"
              >
                No
              </button>
            </div>
          )}
          {applied === true && <div className="mt-1.5 text-success">Aplicado ✓</div>}
          {applied === false && <div className="mt-1.5 text-t4">No se pudo aplicar: {proposal._mensaje}</div>}
        </>
      )}
    </div>
  );
}
