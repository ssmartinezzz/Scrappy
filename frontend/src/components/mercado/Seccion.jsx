export default function Seccion({ id, titulo, texto, children }) {
  return (
    <section className="mer-seccion" aria-labelledby={id}>
      <header className="mer-seccion-texto">
        <h2 className="mer-h2" id={id}>{titulo}</h2>
        {texto && <p className="mer-frase">{texto}</p>}
      </header>
      {children}
    </section>
  );
}
