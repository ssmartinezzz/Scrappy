export default function SinCoincidencias({ que, consulta, sugeridas, onSugerencia }) {
  return (
    <div className="fil-sin">
      <p className="fil-sin-titulo">No hay {que} con &quot;{consulta}&quot;</p>
      {sugeridas.length > 0 && (
        <>
          <p>¿Buscabas alguna de estas?</p>
          <div className="fil-chips fil-centrado">
            {sugeridas.map(nombre => (
              <button key={nombre} type="button" className="fil-chip fil-pastel" onClick={() => onSugerencia(nombre)}>
                {nombre}
              </button>
            ))}
          </div>
        </>
      )}
    </div>
  );
}
