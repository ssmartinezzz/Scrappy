import { PASTEL_PARTE } from '../lib/pasteles';

const TINTA = 'var(--pc-tinta)';
const LINEA = 'var(--pc-linea)';
const FONDO = 'var(--pc-fondo)';
const PANEL = 'var(--pc-panel)';
const GROSOR_COMPACTO = 1.5;

const VENTILADORES = [0, 1, 2, 3].map(i => 30 + i * 78);
const RANURAS_RAM = [208, 226, 244, 262];
const MODULOS_RAM = [226, 262];

const polar = (cx, cy, grados, radio) => {
  const a = (grados * Math.PI) / 180;
  return `${(cx + radio * Math.cos(a)).toFixed(2)} ${(cy + radio * Math.sin(a)).toFixed(2)}`;
};

const aspa = (cx, cy, r, a) => {
  const p = (grados, k) => polar(cx, cy, a + grados, r * k);
  return `M${p(0, 0.26)} Q${p(2, 0.62)} ${p(26, 0.88)} Q${p(42, 0.92)} ${p(56, 0.84)} Q${p(44, 0.5)} ${p(42, 0.26)} Z`;
};

const repetir = (n, fn) => Array.from({ length: n }, (_, i) => fn(i));

function Rect({ x, y, w, h, r = 2, fill = 'none', stroke, grosor = 1.6 }) {
  return <rect x={x} y={y} width={w} height={h} rx={r} fill={fill} stroke={stroke} strokeWidth={stroke && grosor} />;
}

function Circulo({ x, y, r, fill = 'none', stroke, grosor = 1.6 }) {
  return <circle cx={x} cy={y} r={r} fill={fill} stroke={stroke} strokeWidth={stroke && grosor} />;
}

function Trazo({ d, color, grosor, fill = 'none' }) {
  return (
    <path d={d} fill={fill} stroke={color} strokeWidth={color && grosor} strokeLinecap="round" strokeLinejoin="round" />
  );
}

function Ventilador({ x, y, r, fondo, aspas, grosor }) {
  return (
    <>
      <Circulo x={x} y={y} r={r} fill={fondo} stroke={TINTA} grosor={grosor} />
      {repetir(7, i => <path key={i} d={aspa(x, y, r, i * 51.43)} fill={aspas} />)}
      <Circulo x={x} y={y} r={r * 0.27} fill={TINTA} />
      <Circulo x={x} y={y} r={r * 0.12} fill={fondo} />
    </>
  );
}

function Gabinete({ puesto, g }) {
  const linea = puesto ? TINTA : LINEA;
  return (
    <g data-parte="gabinete" data-puesta={puesto}>
      <Rect x={54} y={450} w={56} h={12} r={4} fill={linea} />
      <Rect x={310} y={450} w={56} h={12} r={4} fill={linea} />
      <Rect x={3} y={5} w={414} h={448} r={18} fill={puesto ? '#C9C8C3' : PANEL} stroke={linea} grosor={g(2.4)} />
      <Rect x={14} y={16} w={392} h={426} r={10} fill={puesto ? 'var(--pc-interior)' : FONDO} stroke={linea} grosor={g(1.4)} />
      {VENTILADORES.map(y => (
        <g key={y}>
          <Rect x={338} y={y} w={60} h={70} r={8} fill={puesto ? PASTEL_PARTE.gabinete : FONDO} stroke={linea} grosor={g(1.4)} />
          {puesto
            ? <Ventilador x={368} y={y + 35} r={27} fondo="#F1F0EC" aspas="#A9A8A2" grosor={g(1.6)} />
            : [27, 7].map(r => <Circulo key={r} x={368} y={y + 35} r={r} stroke={linea} grosor={g(1.2)} />)}
        </g>
      ))}
    </g>
  );
}

function Disipador({ x, y, w, h, vertical, colores, detalle, g }) {
  const cortes = detalle ? 6 : 3;
  return (
    <>
      <Rect x={x} y={y} w={w} h={h} r={4} fill={colores.metal} stroke={colores.linea} grosor={g(1.6)} />
      {repetir(cortes - 1, i => {
        const k = (i + 1) / cortes;
        const d = vertical
          ? `M${x + w * k} ${y + 3} L${x + w * k} ${y + h - 3}`
          : `M${x + 3} ${y + h * k} L${x + w - 3} ${y + h * k}`;
        return <Trazo key={i} d={d} color={colores.metalOscuro} grosor={g(1.4)} />;
      })}
    </>
  );
}

function Pcie({ y, w, colores, detalle, g }) {
  return (
    <>
      <Rect x={72} y={y} w={w} h={11} fill={colores.ranura} stroke={colores.linea} grosor={g(1.2)} />
      {detalle && <Trazo d={`M78 ${y + 5.5} L${65 + w} ${y + 5.5}`} color={colores.claro} grosor={g(1.6)} />}
    </>
  );
}

const PISTAS = [
  'M192 140 L204 152 L204 188', 'M186 144 L196 158 L196 188', 'M272 178 L272 236 L256 262',
  'M264 178 L264 230 L248 262', 'M108 262 L120 274 L230 274', 'M296 156 L306 166 L306 258',
];
const TORNILLOS = [[38, 40], [316, 38], [38, 330], [316, 330], [38, 186]];

const COLORES_MOTHER = {
  linea: TINTA, metal: '#A794CF', metalOscuro: '#7F6BAE', ranura: '#4A4066', claro: '#F3EEFB',
  placa: PASTEL_PARTE.mother, pista: '#C4B5E3', zocalo: '#CFC5E6', pila: '#ECEBE6',
};
const COLORES_SIN_MOTHER = {
  linea: LINEA, metal: FONDO, metalOscuro: LINEA, ranura: LINEA, claro: FONDO,
  placa: PANEL, pista: LINEA, zocalo: PANEL, pila: FONDO,
};

function Mother({ puesta, conCpu, detalle, g }) {
  const c = puesta ? COLORES_MOTHER : COLORES_SIN_MOTHER;
  const comun = { colores: c, detalle, g };
  return (
    <g data-parte="mother" data-puesta={puesta}>
      <Rect x={28} y={28} w={298} h={312} r={8} fill={c.placa} stroke={c.linea} grosor={g(2)} />
      {detalle && TORNILLOS.map(([x, y]) => (
        <Circulo key={`${x}-${y}`} x={x} y={y} r={4} fill={c.claro} stroke={c.linea} grosor={g(1)} />
      ))}
      {detalle && PISTAS.map(d => <Trazo key={d} d={d} color={c.pista} grosor={g(1.4)} />)}
      <Rect x={22} y={48} w={32} h={92} r={4} fill={c.metalOscuro} stroke={c.linea} grosor={g(1.6)} />
      {detalle && [56, 74, 92, 110].map((y, i) => <Rect key={y} x={26} y={y} w={16} h={i % 2 ? 8 : 12} fill={c.claro} />)}
      <Disipador x={62} y={56} w={24} h={92} {...comun} />
      <Disipador x={98} y={36} w={96} h={18} vertical {...comun} />
      <Rect x={106} y={64} w={80} h={82} r={5} fill={c.claro} stroke={c.linea} grosor={g(1.6)} />
      <Rect x={114} y={73} w={64} h={64} r={3} fill={c.zocalo} stroke={c.linea} grosor={g(1.2)} />
      {detalle && <Trazo d="M190 70 L190 138 L186 142" color={c.linea} grosor={g(2)} />}
      {detalle && !conCpu && repetir(36, n => {
        const i = Math.floor(n / 6);
        const j = n % 6;
        const centro = i > 1 && i < 4 && j > 1 && j < 4;
        return centro ? null : <Circulo key={n} x={122.5 + i * 9.4} y={81.5 + j * 9.4} r={1.5} fill={c.linea} />;
      })}
      {RANURAS_RAM.map(x => (
        <g key={x}>
          <Rect x={x} y={44} w={10} h={128} fill={c.claro} stroke={c.linea} grosor={g(1.3)} />
          {detalle && [40, 169].map(y => <Rect key={y} x={x - 1} y={y} w={12} h={7} fill={c.ranura} />)}
        </g>
      ))}
      <Rect x={292} y={86} w={16} h={66} fill={c.claro} stroke={c.linea} grosor={g(1.3)} />
      {detalle && repetir(16, n => (
        <Rect key={n} x={n % 2 ? 301 : 294.5} y={89.5 + Math.floor(n / 2) * 7.6} w={4.6} h={4.6} r={1} fill={c.ranura} />
      ))}
      <Rect x={96} y={166} w={100} h={18} r={3} fill={c.claro} stroke={c.linea} grosor={g(1.3)} />
      <Circulo x={204} y={175} r={4} fill={c.claro} stroke={c.linea} grosor={g(1.2)} />
      <Pcie y={216} w={164} {...comun} />
      <Pcie y={280} w={48} {...comun} />
      <Pcie y={304} w={164} {...comun} />
      <Rect x={250} y={262} w={50} h={54} r={6} fill={c.metal} stroke={c.linea} grosor={g(1.6)} />
      {detalle && ['M258 306 L290 272', 'M258 294 L278 272', 'M270 308 L293 284'].map(d => (
        <Trazo key={d} d={d} color={c.metalOscuro} grosor={g(2.4)} />
      ))}
      <Circulo x={146} y={285} r={10} fill={c.pila} stroke={c.linea} grosor={g(1.3)} />
      {detalle && <Trazo d="M142 285 L150 285 M146 281 L146 289" color={c.linea} grosor={g(1.2)} />}
      {[264, 280, 296].map(y => <Rect key={y} x={308} y={y} w={14} h={12} fill={c.ranura} stroke={c.linea} grosor={g(1)} />)}
      {detalle && repetir(9, i => <Rect key={i} x={74 + i * 14} y={326} w={9} h={6} r={1} fill={c.ranura} />)}
      {detalle && [178, 188, 198].map(x => (
        <Circulo key={x} x={x} y={286} r={3.4} fill={c.claro} stroke={c.linea} grosor={g(1.1)} />
      ))}
    </g>
  );
}

const CONTORNO_CPU = 'M127 82 L165 82 L169 86 L169 96 L166 99 L166 111 L169 114 L169 124 L165 128 L127 128 '
  + 'L123 124 L123 114 L126 111 L126 99 L123 96 L123 86 Z';

function Cpu({ detalle, g }) {
  return (
    <g data-parte="cpu" data-puesta>
      <Rect x={117} y={76} w={58} h={58} r={4} fill="#EFE48A" stroke={TINTA} grosor={g(1.6)} />
      <Trazo d={CONTORNO_CPU} fill="#FFFBDD" color={TINTA} grosor={g(1.3)} />
      {detalle && (
        <>
          <path d="M121 130 L121 125 L126 130 Z" fill={TINTA} />
          <Rect x={134} y={96} w={24} h={4} r={1} fill="#C9BB55" />
          <Rect x={134} y={104} w={16} h={4} r={1} fill="#C9BB55" />
        </>
      )}
    </g>
  );
}

function Ram({ detalle, g }) {
  return (
    <g data-parte="ram" data-puesta>
      {MODULOS_RAM.map(x => (
        <g key={x}>
          <Rect x={x - 2} y={49} w={14} h={118} r={3} fill={PASTEL_PARTE.ram} stroke={TINTA} grosor={g(1.6)} />
          {detalle
            ? [56, 72, 96, 112, 128].map(y => <Rect key={y} x={x + 1.5} y={y} w={7} h={11} r={1} fill="#7FA3CB" />)
            : <Trazo d={`M${x + 5} 58 L${x + 5} 158`} color="#7FA3CB" grosor={g(2)} />}
        </g>
      ))}
    </g>
  );
}

function Disco({ detalle, g }) {
  return (
    <g data-parte="disco" data-puesta>
      <Rect x={100} y={167} w={104} h={16} fill={PASTEL_PARTE.disco} stroke={TINTA} grosor={g(1.6)} />
      {detalle && (
        <>
          <Rect x={108} y={170.5} w={18} h={9} r={1} fill="#6F8A3C" />
          <Rect x={130} y={170.5} w={18} h={9} r={1} fill="#6F8A3C" />
          <Rect x={153} y={170.5} w={34} h={9} r={1} fill="#FAFDEB" />
        </>
      )}
      <Circulo x={204} y={175} r={3} fill={TINTA} />
    </g>
  );
}

function Cooler({ g }) {
  return (
    <g data-parte="cooler" data-puesta>
      <Rect x={92} y={50} w={108} h={108} r={12} fill={PASTEL_PARTE.cooler} stroke={TINTA} grosor={g(2)} />
      {[[101, 59], [191, 59], [101, 149], [191, 149]].map(([x, y]) => (
        <Circulo key={`${x}-${y}`} x={x} y={y} r={3.4} fill={TINTA} />
      ))}
      <Ventilador x={146} y={104} r={46} fondo="#EAF8F8" aspas="#7DBDC0" grosor={g(1.6)} />
    </g>
  );
}

function BahiaDeFuente({ gabinete, detalle, g }) {
  const linea = gabinete ? TINTA : LINEA;
  const rejilla = gabinete ? '#8F8E88' : LINEA;
  return (
    <g data-parte="bahia">
      <Rect x={14} y={350} w={392} h={92} r={0} fill={gabinete ? '#C9C8C3' : PANEL} stroke={linea} grosor={g(1.4)} />
      {detalle && repetir(36, n => (
        <Rect key={n} x={238 + Math.floor(n / 4) * 17} y={372 + (n % 4) * 14} w={10} h={5} r={2.5} fill={rejilla} />
      ))}
      <Rect x={26} y={360} w={176} h={72} r={6} fill={FONDO} stroke={rejilla} grosor={g(1.4)} />
    </g>
  );
}

function Gpu({ conFuente, detalle, g }) {
  return (
    <g data-parte="gpu" data-puesta>
      {conFuente && <Trazo d="M300 198 C300 186 328 190 330 214 L330 352" color={TINTA} grosor={g(4)} />}
      <Rect x={24} y={188} w={7} h={82} fill="#BDBCB6" stroke={TINTA} grosor={g(1.3)} />
      <Rect x={31} y={194} w={292} h={66} r={10} fill={PASTEL_PARTE.gpu} stroke={TINTA} grosor={g(2)} />
      <Trazo d="M40 260 L64 260 L72 252 L282 252 L290 260 L314 260" color="#C98BA0" grosor={g(2)} />
      <Rect x={290} y={192} w={24} h={8} fill={TINTA} />
      {[78, 164, 250].map(x => <Ventilador key={x} x={x} y={226} r={27} fondo="#FBECF0" aspas="#D59AAD" grosor={g(1.6)} />)}
      {detalle && (
        <Trazo d="M118 206 L128 206 M114 246 L124 246 M204 206 L214 206 M202 246 L212 246" color="#C98BA0" grosor={g(3)} />
      )}
    </g>
  );
}

function Fuente({ conMother, detalle, g }) {
  return (
    <g data-parte="fuente" data-puesta>
      {conMother && <Trazo d="M308 118 C330 118 330 140 330 170 L330 352" color={TINTA} grosor={g(4)} />}
      <Rect x={26} y={360} w={176} h={72} r={6} fill={PASTEL_PARTE.fuente} stroke={TINTA} grosor={g(2)} />
      <Ventilador x={66} y={396} r={29} fondo="#FBF6DC" aspas="#CDBB6A" grosor={g(1.6)} />
      <Rect x={108} y={374} w={78} h={44} r={4} fill="#FBF6DC" stroke={TINTA} grosor={g(1.3)} />
      {detalle && <path d="M154 382 L140 398 L149 398 L142 411 L159 393 L150 393 Z" fill={TINTA} />}
    </g>
  );
}

const RECORTES = {
  cpu: { vista: '113 72 66 66', detalle: true, dibujo: c => <Cpu {...c} /> },
  cooler: { vista: '88 46 116 116', detalle: true, dibujo: c => <Cooler {...c} /> },
  ram: { vista: '188 46 124 124', detalle: true, dibujo: c => <Ram {...c} /> },
  disco: { vista: '96 119 112 112', detalle: true, dibujo: c => <Disco {...c} /> },
  gpu: { vista: '19 74 310 310', detalle: false, dibujo: c => <Gpu conFuente={false} {...c} /> },
  fuente: { vista: '23 305 182 182', detalle: false, dibujo: c => <Fuente conMother={false} {...c} /> },
  mother: { vista: '14 24 320 320', detalle: false, dibujo: c => <Mother puesta conCpu={false} {...c} /> },
  gabinete: {
    vista: '0 0 420 466',
    detalle: false,
    dibujo: c => (
      <>
        <Gabinete puesto g={c.g} />
        <BahiaDeFuente gabinete {...c} />
      </>
    ),
  },
};

const grosorPara = detalle => grosor => (detalle ? grosor : grosor * GROSOR_COMPACTO);

export function DibujoParte({ parte, className }) {
  const recorte = RECORTES[parte];
  if (!recorte) return null;
  const { vista, detalle, dibujo } = recorte;
  return (
    <svg viewBox={vista} className={className} aria-hidden="true" focusable="false">
      {dibujo({ detalle, g: grosorPara(detalle) })}
    </svg>
  );
}

const ORDEN_DE_ARMADO = ['gabinete', 'mother', 'cpu', 'ram', 'disco', 'cooler', 'fuente', 'gpu'];
const PASO_DE_ARMADO_MS = 60;

function Pieza({ parte, entra, espera, children }) {
  return (
    <g
      className="pc-pieza"
      data-entra={entra ? parte : undefined}
      style={entra && espera > 0 ? { '--pc-espera': `${espera}ms` } : undefined}
    >
      {children}
    </g>
  );
}

export default function IlustracionPc({
  partes = [], detalle = true, className, entran = [], secuencia = false, onEntrada,
}) {
  const puestas = new Set(partes);
  const entrando = new Set(entran.filter(parte => puestas.has(parte)));
  const enOrden = ORDEN_DE_ARMADO.filter(parte => puestas.has(parte));
  const g = grosorPara(detalle);
  const comun = { detalle, g };
  const pieza = parte => ({
    parte,
    entra: entrando.has(parte),
    espera: secuencia ? enOrden.indexOf(parte) * PASO_DE_ARMADO_MS : 0,
  });
  const mother = puesta => <Mother puesta={puesta} conCpu={puestas.has('cpu')} {...comun} />;
  const bahia = gabinete => <BahiaDeFuente gabinete={gabinete} {...comun} />;

  function alTerminar(evento) {
    const parte = evento.target.getAttribute('data-entra');
    if (parte) onEntrada?.(parte);
  }

  return (
    <svg
      viewBox="0 0 420 466"
      className={className}
      aria-hidden="true"
      focusable="false"
      onAnimationEnd={alTerminar}
    >
      {entrando.has('gabinete') && <g data-contorno="gabinete"><Gabinete puesto={false} g={g} /></g>}
      <Pieza {...pieza('gabinete')}><Gabinete puesto={puestas.has('gabinete')} g={g} /></Pieza>
      {entrando.has('mother') && <g data-contorno="mother">{mother(false)}</g>}
      <Pieza {...pieza('mother')}>{mother(puestas.has('mother'))}</Pieza>
      {puestas.has('cpu') && <Pieza {...pieza('cpu')}><Cpu {...comun} /></Pieza>}
      {puestas.has('ram') && <Pieza {...pieza('ram')}><Ram {...comun} /></Pieza>}
      {puestas.has('disco') && <Pieza {...pieza('disco')}><Disco {...comun} /></Pieza>}
      {puestas.has('cooler') && <Pieza {...pieza('cooler')}><Cooler g={g} /></Pieza>}
      {entrando.has('gabinete') && <g data-contorno="bahia">{bahia(false)}</g>}
      <Pieza {...pieza('gabinete')}>{bahia(puestas.has('gabinete'))}</Pieza>
      {puestas.has('gpu') && <Pieza {...pieza('gpu')}><Gpu conFuente={puestas.has('fuente')} {...comun} /></Pieza>}
      {puestas.has('fuente') && <Pieza {...pieza('fuente')}><Fuente conMother={puestas.has('mother')} {...comun} /></Pieza>}
    </svg>
  );
}
