import { useState } from 'react';
import { getBrandLogoUrl, logoSobreOscuro } from '../../lib/brandLogos';

export default function PlacaMarca({ nombre, className = '' }) {
  const [fallo, setFallo] = useState(null);
  const url = getBrandLogoUrl(nombre);
  const conLogo = url && fallo !== url;
  const oscuro = conLogo && logoSobreOscuro(nombre);

  return (
    <span className={`mar-placa${oscuro ? ' mar-placa-oscura' : ''} ${className}`} data-placa>
      {conLogo
        ? <img className="mar-logo" src={url} alt="" loading="lazy" onError={() => setFallo(url)} />
        : <span className="mar-wordmark" aria-hidden="true">{nombre}</span>}
    </span>
  );
}
