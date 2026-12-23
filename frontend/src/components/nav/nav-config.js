import {
  ShoppingBag, Trophy, Sparkles,
  LineChart, Bookmark,
  Tag, Pill, Cpu, Boxes, TrendingUp, Sparkle, CreditCard, Shirt, Clock, Users,
} from 'lucide-react';

export const NAV_CONFIG = [
  { kind: 'link', label: 'Catálogo', to: '/catalogo', icon: ShoppingBag },
  { kind: 'link', label: 'Picks', to: '/picks', icon: Trophy },
  { kind: 'link', label: 'Para ti', to: '/recomendados', icon: Sparkles },
  { kind: 'link', label: 'Marcas', to: '/marcas', icon: Tag },
  {
    kind: 'menu', label: 'Armadores', icon: Boxes,
    items: [
      { label: 'Outfits', to: '/outfits', icon: Shirt, escena: 'outfits',
        descripcion: 'Un conjunto completo dentro de tu presupuesto' },
      { label: 'Suplementos', to: '/suplementos', icon: Pill, escena: 'suplementos',
        descripcion: 'El combo que mejor aprovecha lo que querés gastar' },
      { label: 'PCs', to: '/pcs', icon: Cpu, escena: 'pcs',
        descripcion: 'Piezas compatibles entre sí, según tu presupuesto' },
    ],
  },
  {
    kind: 'menu', label: 'Análisis', icon: LineChart,
    items: [
      { label: 'Mercado', to: '/analisis/mercado', icon: TrendingUp, escena: 'mercado',
        descripcion: 'Cómo se mueven los precios frente a la inflación y el dólar' },
      { label: 'Oportunidades', to: '/analisis/oportunidades', icon: Sparkle, escena: 'oportunidades',
        descripcion: 'Productos por debajo de su precio habitual' },
      { label: 'Cuotas', to: '/financiacion', icon: CreditCard, escena: 'cuotas',
        descripcion: 'Cuándo conviene financiar y cuándo pagar al contado' },
    ],
  },
  { kind: 'link', label: 'Guardados', to: '/favoritos', icon: Bookmark },
  { kind: 'link', label: 'Cronjobs', to: '/cronjobs', icon: Clock, requires: 'ADMIN' },
  { kind: 'link', label: 'Cuentas', to: '/admin/manage/users', icon: Users, requires: 'ADMIN' },
];

export function visibleNav(config, roles = []) {
  const has = role => roles.includes(role);
  return config.reduce((acc, node) => {
    if (node.kind === 'link') {
      if (!node.requires || has(node.requires)) acc.push(node);
      return acc;
    }
    const items = node.items.filter(item => !item.requires || has(item.requires));
    if (items.length > 0) acc.push({ ...node, items });
    return acc;
  }, []);
}

export function isLinkActive(pathname, to) {
  return pathname === to || pathname.startsWith(to + '/');
}

export function isMenuActive(pathname, items) {
  return items.some(item => isLinkActive(pathname, item.to));
}
