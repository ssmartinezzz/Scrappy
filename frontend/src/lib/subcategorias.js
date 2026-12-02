import { CABELLO_SUBCATEGORIAS, MAQUILLAJE_SUBCATEGORIAS, PERFUME_SUBCATEGORIAS, PIEL_SUBCATEGORIAS } from './belleza';
import { slugify } from './cat';

const TCG_FRANQUICIAS = [
  { value: 'pokemon',     label: 'Pokémon' },
  { value: 'dragon ball', label: 'Dragon Ball' },
  { value: 'magic',       label: 'Magic' },
  { value: 'yu-gi-oh',    label: 'Yu-Gi-Oh!' },
  { value: 'one piece',   label: 'One Piece' },
  { value: 'lorcana',     label: 'Lorcana' },
  { value: 'digimon',     label: 'Digimon' },
];

const c = (value, label) => ({ value, label });
const SOCKETS = [c('am4', 'AM4'), c('am5', 'AM5'), c('lga1700', 'LGA1700'), c('lga1851', 'LGA1851'),
  c('lga1200', 'LGA1200'), c('lga1151', 'LGA1151')];

const CHIPS = {
  'belleza/Perfume': PERFUME_SUBCATEGORIAS,
  'belleza/Maquillaje': MAQUILLAJE_SUBCATEGORIAS,
  'belleza/Cuidado de la Piel': PIEL_SUBCATEGORIAS,
  'belleza/Cuidado del Cabello': CABELLO_SUBCATEGORIAS,
  'juguetes/TCG': TCG_FRANQUICIAS,
  'tecnologia/CPU': SOCKETS,
  'tecnologia/Motherboard': SOCKETS,
  'tecnologia/RAM': [c('notebook', 'Notebook'), c('ddr5', 'DDR5'), c('ddr4', 'DDR4'), c('ddr3', 'DDR3')],
  'tecnologia/GPU': [c('nvidia', 'NVIDIA'), c('amd', 'AMD'), c('intel', 'Intel')],
  'tecnologia/Auricular': [c('inalámbrico', 'Inalámbrico'), c('gamer', 'Gamer'), c('oficina', 'Oficina'), c('in-ear', 'In-ear')],
  'tecnologia/PC': [c('gamer', 'Gamer'), c('oficina', 'Oficina')],
  'tecnologia/Almacenamiento': [c('hdd', 'HDD'), c('microsd', 'microSD'), c('nvme', 'NVMe'), c('pendrive', 'Pendrive'), c('ssd', 'SSD')],
  'tecnologia/Teclado': ['Combo teclado + mouse', c('gamer', 'Gamer'), c('inalámbrico', 'Inalámbrico'), c('mecánico', 'Mecánico')],
  'tecnologia/Mouse': [c('ergonómico', 'Vertical / ergonómico'), c('gamer', 'Gamer'), c('inalámbrico', 'Inalámbrico')],
  'tecnologia/Cooler': ['Cooler de aire', 'Ventilador', c('líquida', 'Líquida'), c('gabinete', 'Gabinete'), c('pasta', 'Pasta térmica')],
  'tecnologia/Mini PC': ['Barebone', 'Intel', 'AMD Ryzen'],
  'tecnologia/Gabinete': ['Con fuente', 'Panorámico', 'Mini / Micro', 'Full Tower', 'Airflow / Mesh'],
  'tecnologia/Fuente': [c('80 plus', '80 Plus'), c('modular', 'Modular')],
  'tecnologia/Notebook': [c('gamer', 'Gamer'), c('macbook', 'MacBook'), c('core ultra', 'Core Ultra'), c('intel core', 'Intel Core'),
    c('ryzen', 'Ryzen'), c('básica', 'Uso básico')],
  'tecnologia/Monitor': [c('4k', '4K'), c('curvo', 'Curvo'), c('gaming', 'Gaming')],
  'tecnologia/Joystick': [c('gamepad', 'Gamepad'), c('volante', 'Volante')],
  'tecnologia/Consola': [c('playstation', 'PlayStation'), c('xbox', 'Xbox'), c('nintendo switch', 'Nintendo Switch'),
    c('nintendo', 'Nintendo'), c('pc portátil', 'PC portátil'),
    c('emulador portátil', 'Emulador portátil'), c('emulador tv', 'Emulador para TV'), c('retro', 'Retro')],
  'tecnologia/Videojuego': [c('ps5', 'PS5'), c('ps4', 'PS4'), c('playstation retro', 'PlayStation retro'), c('switch 2', 'Switch 2'),
    c('switch', 'Switch'), c('xbox', 'Xbox'), c('nintendo 3ds', 'Nintendo 3DS'), c('wii', 'Wii'), c('pc', 'PC'), c('retro', 'Retro')],
  'tecnologia/Networking': ['Router', 'Mesh', 'Access Point', 'Switch', 'Repetidor', 'Placa y Adaptador', 'Cable de Red', 'Conector'],
  'tecnologia/Cable': [c('poder', 'Poder'), c('usb', 'USB'), c('video', 'Video')],
  'oficina/Mousepad y Mat': ['Antifatiga', 'Apoyamuñecas', 'Mousepad Ergonómico', 'Mat de Escritorio', 'Mousepad RGB', 'Mousepad XL', 'Mousepad'],
  'oficina/Escritorio': ['Motorizado', 'Gamer'],
  'tecnologia/Impresión': [c('impresora', 'Impresora'), c('impresora 3d', 'Impresora 3D'), c('filamento', 'Filamento'), c('tinta', 'Tinta'),
    c('toner', 'Tóner')],
  'tecnologia/Webcam': [c('hd', 'HD (720p)'), c('full hd', 'Full HD (1080p)'), c('2k', '2K'), c('4k', '4K')],
  'tecnologia/Combo de Actualización': [c('am4', 'AM4'), c('am5', 'AM5'), c('lga1700', 'LGA1700'), c('lga1851', 'LGA1851')],
  'tecnologia/Accesorio Apple': ['iPad', 'Apple Watch', 'MacBook', 'AirPods'],
  'oficina/Silla': [c('oficina', 'Oficina'), c('gamer', 'Gamer'), c('comedor', 'Comedor')],
  'tecnologia/Silla': [c('oficina', 'Oficina'), c('gamer', 'Gamer'), c('comedor', 'Comedor')],
  'tecnologia/Micrófono': ['Corbatero', 'Inalámbrico', 'USB', 'Condensador', 'Dinámico'],
  'tecnologia/UPS': ['UPS', 'Estabilizador'],
  'tecnologia/Tablet': ['Kids', 'iPad', 'Samsung', 'Lenovo'],
  'tecnologia/Accesorio Gaming': [c('playstation', 'PlayStation'), c('xbox', 'Xbox'), c('nintendo switch', 'Nintendo Switch'),
    c('nintendo', 'Nintendo'), c('pc portátil', 'PC portátil'), c('retro', 'Retro')],
  'oficina/Librería': ['Cartuchera', 'Carpeta', 'Cuaderno', 'Agenda', 'Arte', 'Marcador y Lápiz'],
  'tecnologia/Cámara': [c('exterior', 'Exterior'), c('interior', 'Interior'), c('wifi', 'WiFi')],
  'tecnologia/Reloj': [c('deportivo', 'Deportivo'), c('malla', 'Malla'), c('smartwatch', 'Smartwatch'), c('analógico', 'Analógico')],
  'indumentaria/Reloj': [c('analógico', 'Analógico')],
  'tecnologia/TV y Audio': ['Barra de Sonido', 'Consola y Mixer', 'Equipo de Música', 'Handy', 'Parlante', 'Proyector', 'Radio',
    'Soporte', 'Tocadiscos', 'Televisor'],
  'electrodomesticos/TV y Audio': ['Barra de Sonido', 'Equipo de Música', 'Parlante', 'Proyector', 'Radio', 'Soporte', 'Tocadiscos',
    'Televisor'],
  'electrodomesticos/Pequeño Electrodoméstico': ['Accesorio y Repuesto', 'Afeitadora y Cortadora', 'Batidora y Mixer', 'Cafetera', 'Depiladora',
    'Freidora', 'Licuadora y Exprimidor', 'Pava Eléctrica', 'Plancha de Ropa', 'Planchita y Rizador', 'Procesadora', 'Secador de Pelo',
    'Tostadora y Sandwichera'],
  'electrodomesticos/Lavarropas': ['Lavarropas', 'Lavavajillas', 'Secarropas'],
  'electrodomesticos/Cocina y Horno': ['Cocina', 'Horno', 'Microondas', 'Anafe'],
  'electrodomesticos/Heladera': ['Heladera', 'Freezer', 'Cava', 'Exhibidora'],
  'electrodomesticos/Calefactor': ['Caloventor', 'Convector', 'Estufa', 'Panel', 'Radiador', 'Tiro Balanceado', 'Sin Salida'],
  'electrodomesticos/Termotanque': ['Eléctrico', 'A Gas'],
  'celulares/Celular': ['Smartphone', 'Funda', 'Protector', 'Cargador', 'Batería Externa', 'Cable', 'Soporte', 'Repuesto'],
  'construccion/Iluminación': ['Aplique', 'Colgante', 'Farol y Estaca', 'Guirnalda', 'Lamparita', 'Lámpara de Pie',
    'Luz de Emergencia', 'Panel y Listón', 'Plafón', 'Portalámpara', 'Reflector', 'Spot', 'Tira LED', 'Velador'],
  'hogar/Mueble': ['Alacena', 'Aparador', 'Bajo Mesada', 'Biblioteca', 'Chifonier', 'Cocina Modular', 'Cómoda y Cajonera', 'Despensero',
    'Mesa de Luz', 'Portahorno', 'Rack de TV', 'Vajillero', 'Zapatero'],
  'hogar/Ropa de Cama': ['Acolchado', 'Almohada', 'Cubrecama', 'Frazada y Manta', 'Funda', 'Juego de Sábanas', 'Plumón', 'Protector'],
  'hogar/Colchón': ['1 Plaza', '1 1/2 Plaza', '2 Plazas', '2 1/2 Plazas', 'Queen', 'King'],
  'construccion/Herramienta Manual': ['Albañilería', 'Corte y Limado', 'Destornillador y Puntas', 'Engrampadora y Remachadora',
    'Espátula y Rasqueta', 'Juego y Set', 'Llave y Tubo', 'Martillo y Maza', 'Medición', 'Pinza y Alicate', 'Pistola de Silicona',
    'Prensa y Morsa'],
  'deporte/Bicicleta': ['BMX', 'Camicleta', 'Eléctrica', 'Infantil', 'Mountain Bike', 'Paseo y Playera', 'Plegable', 'Ruta', 'Triciclo',
    'Urbana / Fixie'],
};

export function subChipsDe(rubro, categoria) {
  return CHIPS[`${rubro}/${categoria}`];
}

export function chipPorSlug(chips, slug) {
  return (chips || []).find(chip => slugify(chip.value ?? chip) === slug);
}
