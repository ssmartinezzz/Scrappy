import { useId, useState } from 'react';
import { NavLink, useLocation } from 'react-router-dom';
import { ChevronDown, Menu, X } from 'lucide-react';
import { cn } from '@/lib/utils';
import { Button } from '../ui/button';
import { Sheet, SheetTrigger, SheetContent, SheetClose, SheetTitle } from '../ui/sheet';
import { BrandMark } from '../brand/Brand';
import NavEscena from './NavEscena';
import { NAV_CONFIG, isMenuActive, visibleNav } from './nav-config';
import { useAuth } from '../../auth/AuthProvider';

function DrawerLink({ node }) {
  const Icon = node.icon;
  return (
    <SheetClose asChild>
      <NavLink to={node.to} className="nav-fila">
        <Icon size={20} aria-hidden="true" />
        {node.label}
      </NavLink>
    </SheetClose>
  );
}

function DrawerGroup({ node, abierto, onAlternar }) {
  const id = useId();
  const Icon = node.icon;
  return (
    <div className={cn('nav-grupo', abierto && 'nav-arma')} data-abierto={abierto}>
      <button
        type="button"
        className="nav-fila"
        aria-expanded={abierto}
        aria-controls={id}
        onClick={onAlternar}
      >
        <Icon size={20} aria-hidden="true" />
        {node.label}
        <ChevronDown size={18} className="nav-chevron ml-auto" aria-hidden="true" />
      </button>
      <div id={id} className="nav-grupo-cuerpo" {...(abierto ? {} : { inert: '' })}>
        <div className="nav-grupo-lista">
          {node.items.map((item, orden) => (
            <SheetClose asChild key={item.to}>
              <NavLink to={item.to} className="nav-destino" style={{ '--nav-espera': `${orden * 60}ms` }}>
                <NavEscena nombre={item.escena} />
                <span className="nav-opcion-texto">
                  <span className="nav-opcion-nombre">{item.label}</span>{' '}
                  <span className="nav-opcion-descripcion">{item.descripcion}</span>
                </span>
              </NavLink>
            </SheetClose>
          ))}
        </div>
      </div>
    </div>
  );
}

export default function NavDrawer({ className }) {
  const [open, setOpen] = useState(false);
  const [grupo, setGrupo] = useState(null);
  const { pathname } = useLocation();
  const { identity } = useAuth();
  const config = visibleNav(NAV_CONFIG, identity?.roles || []);

  const alternar = siguiente => {
    if (siguiente) {
      const actual = config.find(node => node.kind === 'menu' && isMenuActive(pathname, node.items));
      setGrupo(actual?.label ?? null);
    }
    setOpen(siguiente);
  };

  return (
    <div className={className}>
      <Sheet open={open} onOpenChange={alternar}>
        <SheetTrigger asChild>
          <Button
            variant="ghost"
            size="icon"
            className="h-[44px] w-[44px] border-none"
            aria-label={open ? 'Cerrar menú' : 'Abrir menú'}
          >
            {open ? <X size={20} /> : <Menu size={20} />}
          </Button>
        </SheetTrigger>
        <SheetContent side="left" className="nav-cajon" aria-describedby={undefined}>
          <div className="nav-cajon-cabecera">
            <BrandMark size={26} />
            <span className="text-[1.05rem] font-extrabold tracking-[-.03em] text-t1">Scrappy</span>
            <SheetTitle className="sr-only">Navegación</SheetTitle>
            <SheetClose className="nav-cajon-cerrar" aria-label="Cerrar menú">
              <X size={20} aria-hidden="true" />
            </SheetClose>
          </div>
          <nav className="nav-cajon-lista" aria-label="Principal">
            {config.map(node => (node.kind === 'link'
              ? <DrawerLink key={node.to} node={node} />
              : (
                <DrawerGroup
                  key={node.label}
                  node={node}
                  abierto={grupo === node.label}
                  onAlternar={() => setGrupo(previo => (previo === node.label ? null : node.label))}
                />
              )))}
          </nav>
        </SheetContent>
      </Sheet>
    </div>
  );
}
