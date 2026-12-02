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
      { label: 'Outfits', to: '/outfits', icon: Shirt },
      { label: 'Suplementos', to: '/suplementos', icon: Pill },
      { label: 'PCs', to: '/pcs', icon: Cpu },
    ],
  },
  {
    kind: 'menu', label: 'Análisis', icon: LineChart,
    items: [
      { label: 'Mercado', to: '/analisis/mercado', icon: TrendingUp },
      { label: 'Oportunidades', to: '/analisis/oportunidades', icon: Sparkle },
      { label: 'Cuotas', to: '/financiacion', icon: CreditCard },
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
