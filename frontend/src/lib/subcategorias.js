import { CABELLO_SUBCATEGORIAS, MAQUILLAJE_SUBCATEGORIAS, PERFUME_SUBCATEGORIAS, PIEL_SUBCATEGORIAS } from './belleza';
import { slugify } from './cat';

// Sub-category chips of a category detail, keyed `<rubro>/<categoria>`. An entry is a stored `subCategoria` value, or
// `{ value, label }` when the stored value (lowercase, as SubcategoryResolver writes it) reads badly on a chip.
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

// Tecnología: the stored values are what SubcategoryResolver / V103 write into `productos.sub_categoria`.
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
  // V148: a keyboard + mouse kit is its own shelf (stored Title-ish value, the chip says it as is); "ergonómico" is vertical, trackball and the office brands' ergonomic models.
  'tecnologia/Teclado': ['Combo teclado + mouse', c('gamer', 'Gamer'), c('inalámbrico', 'Inalámbrico'), c('mecánico', 'Mecánico')],
  'tecnologia/Mouse': [c('ergonómico', 'Vertical / ergonómico'), c('gamer', 'Gamer'), c('inalámbrico', 'Inalámbrico')],
  // V148: a CPU cooler or a fan (Title Case values, SubsPorNombre); the radiator length of a líquida is the third level (NivelLiquida).
  'tecnologia/Cooler': ['Cooler de aire', 'Ventilador', c('líquida', 'Líquida'), c('gabinete', 'Gabinete'), c('pasta', 'Pasta térmica')],
  // V148: barebone (no memory or disk) first, then the CPU maker; Title Case values (SubsPorNombre).
  'tecnologia/Mini PC': ['Barebone', 'Intel', 'AMD Ryzen'],
  'tecnologia/Gabinete': ['Con fuente', 'Panorámico', 'Mini / Micro', 'Full Tower', 'Airflow / Mesh'],
  'tecnologia/Fuente': [c('80 plus', '80 Plus'), c('modular', 'Modular')],
  // V147: gamer wins; then the Mac, then the chip family (Core Ultra is matched before Intel Core); "básica" is Celeron, Pentium, Athlon and N-series.
  'tecnologia/Notebook': [c('gamer', 'Gamer'), c('macbook', 'MacBook'), c('core ultra', 'Core Ultra'), c('intel core', 'Intel Core'),
    c('ryzen', 'Ryzen'), c('básica', 'Uso básico')],
  'tecnologia/Monitor': [c('4k', '4K'), c('curvo', 'Curvo'), c('gaming', 'Gaming')],
  'tecnologia/Joystick': [c('gamepad', 'Gamepad'), c('volante', 'Volante')],
  // V135: the platform; the stored values are what GamingReglas / V135 write.
  'tecnologia/Consola': [c('playstation', 'PlayStation'), c('xbox', 'Xbox'), c('nintendo switch', 'Nintendo Switch'),
    c('nintendo', 'Nintendo'), c('pc portátil', 'PC portátil'),
    c('emulador portátil', 'Emulador portátil'), c('emulador tv', 'Emulador para TV'), c('retro', 'Retro')],
  'tecnologia/Videojuego': [c('ps5', 'PS5'), c('ps4', 'PS4'), c('playstation retro', 'PlayStation retro'), c('switch 2', 'Switch 2'),
    c('switch', 'Switch'), c('xbox', 'Xbox'), c('nintendo 3ds', 'Nintendo 3DS'), c('wii', 'Wii'), c('pc', 'PC'), c('retro', 'Retro')],
  // V141: Title Case values (NetworkingReglas), so the chip label is the stored value. The network cables left Cable for it.
  'tecnologia/Networking': ['Router', 'Mesh', 'Access Point', 'Switch', 'Repetidor', 'Placa y Adaptador', 'Cable de Red', 'Conector'],
  'tecnologia/Cable': [c('poder', 'Poder'), c('usb', 'USB'), c('video', 'Video')],
  // V142: pads and desk mats are one shelf and always oficina; the values are Title Case (MousepadReglas), in the order of its rules.
  'oficina/Mousepad y Mat': ['Antifatiga', 'Apoyamuñecas', 'Mousepad Ergonómico', 'Mat de Escritorio', 'Mousepad RGB', 'Mousepad XL', 'Mousepad'],
  // V142: only a desk whose name proves a motor; "regulable" alone is height-adjustable and has no chip. V148: Gamer is a desk without a motor that says so.
  'oficina/Escritorio': ['Motorizado', 'Gamer'],
  // V146: a 3D printer and its filament or resin are not office printers; the stored values are lowercase like the three it had.
  'tecnologia/Impresión': [c('impresora', 'Impresora'), c('impresora 3d', 'Impresora 3D'), c('filamento', 'Filamento'), c('tinta', 'Tinta'),
    c('toner', 'Tóner')],
  // V146: the resolution a webcam says (SubsPorNombre); the stored values are lowercase.
  'tecnologia/Webcam': [c('hd', 'HD (720p)'), c('full hd', 'Full HD (1080p)'), c('2k', '2K'), c('4k', '4K')],
  // V146: the platform of an upgrade kit, the same values and labels as the CPU and Motherboard chips.
  'tecnologia/Combo de Actualización': [c('am4', 'AM4'), c('am5', 'AM5'), c('lga1700', 'LGA1700'), c('lga1851', 'LGA1851')],
  // Stored values of Accesorio Apple (SubcategoryResolver): the device it is for.
  'tecnologia/Accesorio Apple': ['iPad', 'Apple Watch', 'MacBook', 'AirPods'],
  // V118 + V146: a chair is for the office, gaming or the dining room (the last two the sites that force oficina or tecnologia).
  'oficina/Silla': [c('oficina', 'Oficina'), c('gamer', 'Gamer'), c('comedor', 'Comedor')],
  'tecnologia/Silla': [c('oficina', 'Oficina'), c('gamer', 'Gamer'), c('comedor', 'Comedor')],
  // V147: Title Case values (SubsPorNombre), in the order of its rules: the first one the name says wins (a wireless lavalier is a Corbatero).
  'tecnologia/Micrófono': ['Corbatero', 'Inalámbrico', 'USB', 'Condensador', 'Dinámico'],
  'tecnologia/UPS': ['UPS', 'Estabilizador'],
  // V147: kids first, then the maker; Xiaomi (8 rows) and the rest of the makers have no chip.
  'tecnologia/Tablet': ['Kids', 'iPad', 'Samsung', 'Lenovo'],
  // V147: the platform, the same stored values and labels as the Consola chips.
  'tecnologia/Accesorio Gaming': [c('playstation', 'PlayStation'), c('xbox', 'Xbox'), c('nintendo switch', 'Nintendo Switch'),
    c('nintendo', 'Nintendo'), c('pc portátil', 'PC portátil'), c('retro', 'Retro')],
  // V146: Title Case values (SubsPorNombre); the first noun in the name wins.
  'oficina/Librería': ['Cartuchera', 'Carpeta', 'Cuaderno', 'Agenda', 'Arte', 'Marcador y Lápiz'],
  'tecnologia/Cámara': [c('exterior', 'Exterior'), c('interior', 'Interior'), c('wifi', 'WiFi')],
  // V143: lowercase like the two it had; a strap stays tecnologia, a plain watch is indumentaria on a store with no forced rubro
  // (and stays tecnologia on a forced one, so the chip is under both).
  'tecnologia/Reloj': [c('deportivo', 'Deportivo'), c('malla', 'Malla'), c('smartwatch', 'Smartwatch'), c('analógico', 'Analógico')],
  'indumentaria/Reloj': [c('analógico', 'Analógico')],
  // V128: Title Case values, so the chip label is the stored value.
  // V139: eight of the ten moved to electrodomesticos; a forced technology store still holds all ten under tecnologia.
  'tecnologia/TV y Audio': ['Barra de Sonido', 'Consola y Mixer', 'Equipo de Música', 'Handy', 'Parlante', 'Proyector', 'Radio',
    'Soporte', 'Tocadiscos', 'Televisor'],
  'electrodomesticos/TV y Audio': ['Barra de Sonido', 'Equipo de Música', 'Parlante', 'Proyector', 'Radio', 'Soporte', 'Tocadiscos',
    'Televisor'],
  'electrodomesticos/Pequeño Electrodoméstico': ['Accesorio y Repuesto', 'Afeitadora y Cortadora', 'Batidora y Mixer', 'Cafetera', 'Depiladora',
    'Freidora', 'Licuadora y Exprimidor', 'Pava Eléctrica', 'Plancha de Ropa', 'Planchita y Rizador', 'Procesadora', 'Secador de Pelo',
    'Tostadora y Sandwichera'],
  // V144: Title Case values (GrandesElectroSubcategoryResolver). No forced store holds these categories, so only electrodomesticos has
  // chips. Artículo de Bebé and Salud carry no sub: they have no chips, only their category.
  'electrodomesticos/Lavarropas': ['Lavarropas', 'Lavavajillas', 'Secarropas'],
  'electrodomesticos/Cocina y Horno': ['Cocina', 'Horno', 'Microondas', 'Anafe'],
  'electrodomesticos/Heladera': ['Heladera', 'Freezer', 'Cava', 'Exhibidora'],
  'electrodomesticos/Calefactor': ['Caloventor', 'Convector', 'Estufa', 'Panel', 'Radiador', 'Tiro Balanceado', 'Sin Salida'],
  'electrodomesticos/Termotanque': ['Eléctrico', 'A Gas'],
  // V140: the phone category has its own rubro; Batería Externa is carved out of Cargador (power banks).
  'celulares/Celular': ['Smartphone', 'Funda', 'Protector', 'Cargador', 'Batería Externa', 'Cable', 'Soporte', 'Repuesto'],
  // V129: Argentine retail words; the chip label is the stored value.
  'construccion/Iluminación': ['Aplique', 'Colgante', 'Farol y Estaca', 'Guirnalda', 'Lamparita', 'Lámpara de Pie',
    'Luz de Emergencia', 'Panel y Listón', 'Plafón', 'Portalámpara', 'Reflector', 'Spot', 'Tira LED', 'Velador'],
  'hogar/Mueble': ['Alacena', 'Aparador', 'Bajo Mesada', 'Biblioteca', 'Chifonier', 'Cocina Modular', 'Cómoda y Cajonera', 'Despensero',
    'Mesa de Luz', 'Portahorno', 'Rack de TV', 'Vajillero', 'Zapatero'],
  // V130: bedding by product type, mattress by size in plazas (the value keeps no "½": its slug would collide with 1 Plaza).
  'hogar/Ropa de Cama': ['Acolchado', 'Almohada', 'Cubrecama', 'Frazada y Manta', 'Funda', 'Juego de Sábanas', 'Plumón', 'Protector'],
  'hogar/Colchón': ['1 Plaza', '1 1/2 Plaza', '2 Plazas', '2 1/2 Plazas', 'Queen', 'King'],
  // V131: the names of a ferretería.
  'construccion/Herramienta Manual': ['Albañilería', 'Corte y Limado', 'Destornillador y Puntas', 'Engrampadora y Remachadora',
    'Espátula y Rasqueta', 'Juego y Set', 'Llave y Tubo', 'Martillo y Maza', 'Medición', 'Pinza y Alicate', 'Pistola de Silicona',
    'Prensa y Morsa'],
  // V132: the bike type; a stationary bike is exercise equipment and has no chip.
  'deporte/Bicicleta': ['BMX', 'Camicleta', 'Eléctrica', 'Infantil', 'Mountain Bike', 'Paseo y Playera', 'Plegable', 'Ruta', 'Triciclo',
    'Urbana / Fixie'],
};

export function subChipsDe(rubro, categoria) {
  return CHIPS[`${rubro}/${categoria}`];
}

/** The chip whose URL slug is `slug` (see `slugify`), or undefined. */
export function chipPorSlug(chips, slug) {
  return (chips || []).find(chip => slugify(chip.value ?? chip) === slug);
}
