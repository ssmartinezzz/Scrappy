import { Star } from 'lucide-react';
import { Link } from 'react-router-dom';
import { pastelDeRubro } from '../../lib/pasteles';

export default function Vacio() {
  return (
    <div className="fav-vacio">
      <div className="fav-vacio-placas" aria-hidden="true">
        <span style={{ '--fav-pastel': pastelDeRubro('indumentaria') }} />
        <span style={{ '--fav-pastel': pastelDeRubro('tecnologia') }} />
        <span style={{ '--fav-pastel': pastelDeRubro('juguetes') }}><Star size={48} strokeWidth={1.5} /></span>
      </div>
      <h2>Sin favoritos</h2>
      <div className="fav-vacio-acciones">
        <Link className="fav-principal" to="/catalogo">Ir al catálogo</Link>
        <Link className="fav-secundario" to="/outfits">Armar un outfit</Link>
        <Link className="fav-secundario" to="/pcs">Armar una PC</Link>
      </div>
    </div>
  );
}
