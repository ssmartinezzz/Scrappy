import { forwardRef, useEffect, useRef, useState } from 'react';
import * as NavigationMenu from '@radix-ui/react-navigation-menu';
import { NavLink, useLocation } from 'react-router-dom';
import { ChevronDown } from 'lucide-react';
import { cn } from '@/lib/utils';
import NavEscena from './NavEscena';
import { NAV_CONFIG, isMenuActive, visibleNav } from './nav-config';
import { useAuth } from '../../auth/AuthProvider';

const PANELES = {
  Armadores: { ancho: 664, alto: 238, disposicion: 'nav-panel-columnas' },
  Análisis: { ancho: 712, alto: 290, disposicion: 'nav-panel-destacado' },
};
const MARGEN_PANEL = 12;
const GRACIA_CLICK_MS = 400;
const ESCALON_MS = 60;

function NavOpcion({ item, orden }) {
  const [vuelta, setVuelta] = useState(0);
  const repetir = () => {
    if (window.matchMedia?.('(hover: hover)').matches) setVuelta(v => v + 1);
  };

  return (
    <NavigationMenu.Link asChild>
      <NavLink
        to={item.to}
        className="nav-opcion"
        style={{ '--nav-espera': vuelta ? '0ms' : `${orden * ESCALON_MS}ms` }}
        onPointerEnter={event => { if (event.pointerType === 'mouse') repetir(); }}
        onFocus={event => { if (event.target.matches(':focus-visible')) setVuelta(v => v + 1); }}
      >
        <NavEscena key={vuelta} nombre={item.escena} />
        <span className="nav-opcion-texto">
          <span className="nav-opcion-nombre">{item.label}</span>{' '}
          <span className="nav-opcion-descripcion">{item.descripcion}</span>
        </span>
      </NavLink>
    </NavigationMenu.Link>
  );
}

const NavMenubar = forwardRef(({ className, scrollRef }, ref) => {
  const { pathname } = useLocation();
  const { identity } = useAuth();
  const config = visibleNav(NAV_CONFIG, identity?.roles || []);

  const [panel, setPanel] = useState({ valor: '', forma: '', x: MARGEN_PANEL, apertura: 0 });
  const raizRef = useRef(null);
  const disparadores = useRef({});
  const porClick = useRef(false);
  const abiertoPorHover = useRef(0);

  const posicion = valor => {
    const disparador = disparadores.current[valor];
    if (!disparador || !raizRef.current) return MARGEN_PANEL;
    const maximo = document.documentElement.clientWidth - PANELES[valor].ancho - MARGEN_PANEL;
    const izquierda = Math.max(MARGEN_PANEL, Math.min(disparador.getBoundingClientRect().left, maximo));
    return izquierda - raizRef.current.getBoundingClientRect().left;
  };

  const cambiar = valor => {
    if (valor && !porClick.current) abiertoPorHover.current = Date.now();
    porClick.current = false;
    setPanel(previo => (valor
      ? { valor, forma: valor, x: posicion(valor), apertura: previo.apertura + (previo.valor ? 0 : 1) }
      : { ...previo, valor: '' }));
  };

  const alPulsar = (event, valor) => {
    const recienAbierto = panel.valor === valor && Date.now() - abiertoPorHover.current < GRACIA_CLICK_MS;
    abiertoPorHover.current = 0;
    if (recienAbierto) {
      event.preventDefault();
      return;
    }
    porClick.current = true;
  };

  const reubicar = () => setPanel(previo => (previo.valor
    ? { ...previo, x: posicion(previo.valor) }
    : previo));

  useEffect(() => {
    setPanel(previo => ({ ...previo, valor: '' }));
  }, [pathname]);

  useEffect(() => {
    if (!panel.valor) return undefined;
    window.addEventListener('resize', reubicar);
    return () => window.removeEventListener('resize', reubicar);
  }, [panel.valor]);

  const forma = PANELES[panel.forma];

  return (
    <NavigationMenu.Root
      ref={nodo => {
        raizRef.current = nodo;
        if (typeof ref === 'function') ref(nodo);
        else if (ref) ref.current = nodo;
      }}
      className={cn('primary-nav', className)}
      aria-label="Principal"
      value={panel.valor}
      onValueChange={cambiar}
    >
      <div className="primary-nav-scroll" ref={scrollRef} onScroll={reubicar}>
        <NavigationMenu.List className="flex w-max items-center gap-1">
          {config.map(node => {
            const Icon = node.icon;
            if (node.kind === 'link') {
              return (
                <NavigationMenu.Item key={node.to}>
                  <NavigationMenu.Link asChild>
                    <NavLink to={node.to} className="nav-pildora">
                      <Icon size={16} aria-hidden="true" />
                      {node.label}
                    </NavLink>
                  </NavigationMenu.Link>
                </NavigationMenu.Item>
              );
            }

            const { ancho, alto, disposicion } = PANELES[node.label];
            return (
              <NavigationMenu.Item key={node.label} value={node.label}>
                <NavigationMenu.Trigger
                  ref={nodo => { disparadores.current[node.label] = nodo; }}
                  className="nav-pildora"
                  data-active={isMenuActive(pathname, node.items) ? 'true' : undefined}
                  onClick={event => alPulsar(event, node.label)}
                >
                  <Icon size={16} aria-hidden="true" />
                  {node.label}
                  <ChevronDown size={14} className="nav-chevron" aria-hidden="true" />
                </NavigationMenu.Trigger>
                <NavigationMenu.Content
                  className={cn('nav-panel nav-arma', disposicion)}
                  style={{ width: ancho, height: alto }}
                >
                  {node.items.map((item, orden) => (
                    <NavOpcion key={item.to} item={item} orden={orden} />
                  ))}
                </NavigationMenu.Content>
              </NavigationMenu.Item>
            );
          })}
        </NavigationMenu.List>
      </div>
      <div
        className="nav-visor-ancla"
        style={{
          '--nav-x': `${panel.x}px`,
          '--nav-ancho': `${forma?.ancho ?? 0}px`,
          '--nav-alto': `${forma?.alto ?? 0}px`,
        }}
      >
        {forma && (
          <div
            key={panel.apertura}
            className="nav-visor-marco"
            data-state={panel.valor ? 'open' : 'closed'}
            aria-hidden="true"
          />
        )}
        <NavigationMenu.Viewport className="nav-visor" />
      </div>
    </NavigationMenu.Root>
  );
});
NavMenubar.displayName = 'NavMenubar';

export default NavMenubar;
