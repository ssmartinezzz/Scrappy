import { Armchair, BookOpen, BrickWall, Dumbbell, Laptop, Refrigerator, Shirt, Smartphone, Sofa, Sparkles, Tag, ToyBrick, Volleyball } from 'lucide-react';

const ICONOS = {
  indumentaria: Shirt,
  hogar: Sofa,
  construccion: BrickWall,
  tecnologia: Laptop,
  electrodomesticos: Refrigerator,
  juguetes: ToyBrick,
  belleza: Sparkles,
  deporte: Volleyball,
  oficina: Armchair,
  celulares: Smartphone,
  suplementos: Dumbbell,
  libros: BookOpen,
};

export const iconoDeRubro = rubro => ICONOS[rubro] ?? Tag;
