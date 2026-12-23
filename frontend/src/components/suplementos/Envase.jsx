const TRAZO = 2;
const GUIONES = '8 7';

const FORMAS = {
  pote: {
    cuerpo: [[-38, -118, 76, 22, 6], [-44, -98, 88, 98, 12]],
    marcas: [[-44, -70, 88, 42, 0]],
  },
  doypack: {
    cuerpo: [[-42, -114, 84, 114, 10]],
    lineas: [[-42, -98, 84, 2, 0]],
    marcas: [[-28, -78, 56, 48, 8]],
  },
  frasco: {
    cuerpo: [[-20, -92, 40, 20, 5], [-30, -74, 60, 74, 12]],
    marcas: [[-30, -54, 60, 34, 0]],
  },
  barra: {
    cuerpo: [[-50, -34, 100, 34, 5]],
    marcas: [[-34, -26, 68, 18, 4]],
  },
  botella: {
    cuerpo: [[-11, -111, 22, 19, 5], [-28.5, -92, 57, 92, 14]],
    marcas: [[-28.5, -64, 57, 34, 0]],
  },
};

function rectangulos(lista, propiedades) {
  return lista.map(([x, y, width, height, rx]) => (
    <rect key={`${x} ${y}`} x={x} y={y} width={width} height={height} rx={rx} {...propiedades} />
  ));
}

export default function Envase({ tipo, pastel, escala, vacio = false }) {
  const forma = FORMAS[tipo] ?? FORMAS.pote;
  const contorno = {
    fill: vacio ? 'none' : pastel,
    stroke: vacio ? 'var(--t3)' : 'var(--t1)',
    strokeWidth: TRAZO,
    strokeDasharray: vacio ? GUIONES : undefined,
    vectorEffect: 'non-scaling-stroke',
  };
  return (
    <svg
      viewBox="-52 -120 104 121"
      width={104 * escala}
      height={121 * escala}
      data-envase={vacio ? 'vacio' : tipo}
      aria-hidden="true"
      focusable="false"
    >
      {rectangulos(forma.cuerpo, contorno)}
      {!vacio && rectangulos(forma.lineas ?? [], { fill: 'var(--t1)' })}
      {!vacio && rectangulos(forma.marcas, { fill: 'var(--t1)', opacity: 0.12 })}
    </svg>
  );
}
