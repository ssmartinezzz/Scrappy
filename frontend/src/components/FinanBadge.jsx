import { FINANCIACION_CONFIG } from '../financiacionConfig';

export default function FinanBadge({ finan }) {
  if (!finan?.senal) return null;
  const cfg = FINANCIACION_CONFIG[finan.senal];
  if (!cfg) return null;

  const title = finan.presetLabel
    ? `${cfg.label} · preset: ${finan.presetLabel} (asumido por vos, no es una tasa oficial)`
    : cfg.label;

  return (
    <span
      className="badge-financiacion"
      style={{ background: cfg.bg, borderColor: cfg.border, color: 'var(--t1)' }}
      title={title}
    >
      {cfg.label}
    </span>
  );
}
