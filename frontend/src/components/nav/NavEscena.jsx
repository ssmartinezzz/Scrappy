import { cn } from '@/lib/utils';

const INK = '#26231F';
const W = '#FFFFFF';

const ESCENAS = {
  outfits: {
    viewBox: '0 0 200 136',
    fondo: '#DDD3F0',
    dibujo: (
      <g transform="translate(-9 0)">
        <g className="nav-pieza nav-remera">
          <path d="M40 30L54 24Q62 34 70 24L84 30L99 50L86 59L80 52V100H44V52L38 59L25 50Z" fill={W} transform="rotate(-6 62 62)" />
        </g>
        <g className="nav-pieza nav-pantalon">
          <path d="M104 28H142L149 116H128L123 62L118 116H97Z" fill="#4C639F" />
          <rect x="103" y="22" width="40" height="9" rx="2" fill={INK} />
        </g>
        <g className="nav-pieza nav-zapato">
          <path d="M152 84H165Q169 95 181 97Q192 99 192 109H152Z" fill={INK} />
          <rect x="150" y="108" width="44" height="7" rx="3.5" fill={W} />
        </g>
      </g>
    ),
  },
  suplementos: {
    viewBox: '0 0 200 136',
    fondo: '#CDE8D6',
    dibujo: (
      <>
        <rect x="38" y="40" width="68" height="80" rx="9" fill={W} />
        <rect x="38" y="62" width="68" height="34" fill="#3E8A5F" />
        <g className="nav-pieza nav-tapa">
          <rect x="34" y="24" width="76" height="19" rx="6" fill={INK} />
        </g>
        <rect x="118" y="72" width="42" height="48" rx="8" fill="#3E8A5F" />
        <g className="nav-pieza nav-tapa nav-tapa-chica">
          <rect x="114" y="58" width="50" height="16" rx="5" fill={INK} />
        </g>
        <g className="nav-pieza nav-capsula">
          <g transform="rotate(-24 178 106)">
            <rect x="164" y="99" width="28" height="13" rx="6.5" fill={W} />
            <path d="M178 99H185.5A6.5 6.5 0 0 1 185.5 112H178Z" fill={INK} />
          </g>
        </g>
      </>
    ),
  },
  pcs: {
    viewBox: '0 0 200 136',
    fondo: '#CFE0F3',
    dibujo: (
      <>
        <rect x="48" y="12" width="104" height="112" rx="9" fill={INK} />
        <rect x="56" y="20" width="88" height="96" rx="4" fill={W} />
        <rect x="62" y="26" width="50" height="60" rx="3" fill="#3F6FA8" />
        <rect x="70" y="34" width="20" height="20" rx="2" fill={W} />
        <rect x="96" y="32" width="4" height="26" rx="1" fill={W} />
        <rect x="103" y="32" width="4" height="26" rx="1" fill={W} />
        <circle cx="128" cy="44" r="12" fill="#A9C4E4" />
        <path className="nav-pieza nav-aspas" d="M128 44L128 33A11 11 0 0 1 136 37ZM128 44L139 44A11 11 0 0 1 135 52ZM128 44L128 55A11 11 0 0 1 120 51ZM128 44L117 44A11 11 0 0 1 121 36Z" fill={INK} />
        <g className="nav-pieza nav-gpu">
          <rect x="62" y="66" width="76" height="16" rx="3" fill={INK} />
          <circle cx="82" cy="74" r="5" fill="#A9C4E4" />
          <circle cx="118" cy="74" r="5" fill="#A9C4E4" />
        </g>
        <rect x="62" y="94" width="76" height="16" rx="3" fill="#A9C4E4" />
      </>
    ),
  },
  mercado: {
    viewBox: '0 0 320 196',
    fondo: '#C8E7E8',
    dibujo: (
      <>
        <path className="nav-pieza nav-area" d="M28 146L76 134L118 140L160 108L204 114L248 76L292 84V168H28Z" fill={W} fillOpacity=".6" />
        <path d="M28 156L292 48" fill="none" stroke="#0B7272" strokeWidth="4" strokeLinecap="round" />
        <circle cx="292" cy="48" r="7" fill="#0B7272" />
        <path className="nav-pieza nav-precios" d="M28 146L76 134L118 140L160 108L204 114L248 76L292 84" fill="none" stroke={INK} strokeWidth="6" strokeLinecap="round" strokeLinejoin="round" pathLength="1" />
        <g className="nav-pieza nav-extremo">
          <circle cx="292" cy="84" r="9" fill={INK} />
          <circle cx="292" cy="84" r="4" fill={W} />
        </g>
      </>
    ),
  },
  oportunidades: {
    viewBox: '0 0 148 121',
    fondo: '#F0E7B9',
    dibujo: (
      <>
        <rect x="16" y="86" width="116" height="12" rx="6" fill={W} />
        <rect x="66" y="86" width="50" height="12" rx="6" fill="#A87A1C" />
        <g className="nav-pieza nav-etiqueta">
          <path d="M22 32Q22 24 30 24H52Q60 24 60 32V58L41 78L22 58Z" fill={INK} />
          <circle cx="41" cy="38" r="6" fill="#F0E7B9" />
          <rect x="38" y="82" width="6" height="20" rx="3" fill={INK} />
        </g>
      </>
    ),
  },
  cuotas: {
    viewBox: '0 0 148 121',
    fondo: '#F3D5DE',
    dibujo: (
      <>
        <g className="nav-pieza nav-tarjeta">
          <g transform="rotate(-6 74 48)">
            <rect x="30" y="20" width="88" height="56" rx="8" fill={INK} />
            <rect x="30" y="32" width="88" height="10" fill="#B24E74" />
            <rect x="40" y="56" width="26" height="8" rx="2" fill={W} />
          </g>
        </g>
        {[0, 1, 2, 3, 4, 5].map(i => (
          <rect key={i} x={17 + i * 20} y="92" width="14" height="12" rx="3" fill={W} />
        ))}
        <rect className="nav-pieza nav-cuota" x="17" y="92" width="14" height="12" rx="3" fill={INK} />
        <rect className="nav-pieza nav-cuota nav-cuota-segunda" x="37" y="92" width="14" height="12" rx="3" fill={INK} />
      </>
    ),
  },
};

export default function NavEscena({ nombre, className }) {
  const { viewBox, fondo, dibujo } = ESCENAS[nombre];
  return (
    <div className={cn('nav-escena', className)} style={{ background: fondo }} aria-hidden="true">
      <svg viewBox={viewBox} preserveAspectRatio="xMidYMid meet" width="100%" height="100%" aria-hidden="true" focusable="false">
        {dibujo}
      </svg>
    </div>
  );
}
