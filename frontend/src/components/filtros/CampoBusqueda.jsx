import { Search } from 'lucide-react';

export default function CampoBusqueda({ etiqueta, texto, onTexto }) {
  return (
    <div className="fil-buscar">
      <Search size={18} aria-hidden="true" />
      <input type="search" aria-label={etiqueta} placeholder={etiqueta} value={texto}
        onChange={e => onTexto(e.target.value)} />
    </div>
  );
}
