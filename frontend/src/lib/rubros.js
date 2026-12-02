export const RUBROS = [
  { key: '',             icon: '🛍', label: 'Todos'        },
  { key: 'indumentaria', icon: '👕', label: 'Indumentaria' },
  { key: 'tecnologia',   icon: '💻', label: 'Tecnología'   },
  { key: 'suplementos',  icon: '💊', label: 'Suplementos'  },
  { key: 'oficina',      icon: '🪑', label: 'Oficina'      },
  { key: 'construccion', icon: '🧱', label: 'Construcción' },
  { key: 'hogar',        icon: '🛋', label: 'Hogar'        },
  { key: 'deporte',      icon: '⚽', label: 'Deporte'      },
  { key: 'juguetes',     icon: '🧸', label: 'Juguetes'     },
  { key: 'libros',       icon: '📚', label: 'Libros'       },
  { key: 'belleza',      icon: '🌸', label: 'Belleza'      },
  { key: 'electrodomesticos', icon: '🔌', label: 'Electrodomésticos' },
  { key: 'celulares',    icon: '📱', label: 'Celulares'    },
];

export const RUBRO_KEYS = RUBROS.map((r) => r.key);

export function rubroLabel(key) {
  const found = RUBROS.find((r) => r.key === key);
  return found ? found.label : key;
}

export function groupByRubro(sitios) {
  const byRubro = {};
  for (const s of sitios) {
    const r = s.rubro || 'indumentaria';
    byRubro[r] ??= [];
    byRubro[r].push(s);
  }
  return byRubro;
}
