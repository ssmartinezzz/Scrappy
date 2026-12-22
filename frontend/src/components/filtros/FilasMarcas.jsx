import FilaCheck from './FilaCheck';

export default function FilasMarcas({ marcas, elegidas, onAlternar }) {
  return marcas.map(({ nombre, n }) => (
    <FilaCheck key={nombre} nombre={nombre} n={n} marcada={elegidas.includes(nombre)}
      onAlternar={() => onAlternar(nombre)} />
  ));
}
