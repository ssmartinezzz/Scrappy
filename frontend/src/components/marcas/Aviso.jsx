export default function Aviso({ titulo, texto, accion, onAccion, nivel: Titulo = 'h2' }) {
  return (
    <div className="opo-aviso">
      <Titulo className="opo-aviso-titulo">{titulo}</Titulo>
      {texto && <p className="opo-aviso-texto">{texto}</p>}
      {accion && <button type="button" className="opo-boton" onClick={onAccion}>{accion}</button>}
    </div>
  );
}

export function FalloAlSeguir({ texto, onReintentar }) {
  return (
    <div className="opo-mas" role="alert">
      <p className="opo-aviso-texto">{texto}</p>
      <button type="button" className="opo-boton" onClick={onReintentar}>Reintentar</button>
    </div>
  );
}
