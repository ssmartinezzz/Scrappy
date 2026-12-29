import { OutfitCollage } from '../ui/outfit-collage';

export default function Placa({ entrada, ancho, nodoRef }) {
  return (
    <span ref={nodoRef} className="fav-placa" data-placa data-disponible={entrada.disponible}
      style={{ '--fav-pastel': entrada.pastel }}>
      <OutfitCollage members={entrada.fotos} ancho={ancho} />
    </span>
  );
}
