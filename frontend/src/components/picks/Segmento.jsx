export default function Segmento({ etiqueta, opciones, valor, onElegir }) {
  return (
    <fieldset className="pic-segmento" aria-label={etiqueta}>
      {opciones.map(o => (
        <button key={o.key} type="button" className={valor === o.key ? 'active' : undefined}
          aria-pressed={valor === o.key} onClick={() => onElegir(o.key)}>{o.label}</button>
      ))}
    </fieldset>
  );
}
