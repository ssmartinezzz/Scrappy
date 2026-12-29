package ar.scraper.classification;

import java.util.Set;
import org.apache.commons.lang3.StringUtils;

public final class CategoryGroups {

    private CategoryGroups() {}

    private static final Set<String> INDUMENTARIA_O_CALZADO_EXTRA = Set.of(
        "Puffer","Campera","Sweater","Buzo","Musculosa","Camisa","Remera",
        "Chomba","Casaca","Chaleco","Saco","Camisaco","Traje","Piloto",
        "Calza","Baggy","Jean","Jogging","Short","Bermuda","Pollera",
        "Vestido","Enterito","Pantalón",
        "Calzoncillos","Bombacha","Corpino","Top","Top Deportivo","Malla",
        "Mochila","Bolso","Valija","Riñonera","Billetera","Cinturón",
        "Bufanda","Corbata","Body","Guantes","Gorro","Gorra","Vincha","Bandana","Traje Deportivo","Lentes","Medias","Bijouterie",
        "Accesorio Deportivo"
    );

    private static final Set<String> CATEGORIAS_SUPLEMENTO = Set.of(
        "Suplemento","Alimentos","Creatina","Proteína","Colágeno",
        "Magnesio","Pre-Workout","BCAA","Vitaminas","Quemadores","Gainer",
        "Barra Proteica","Pancake Proteico","Snack Proteico",
        "Proteína Isolada","Proteína Vegetal","Bebida"
    );

    private static final Set<String> CATEGORIAS_CALZADO = Set.of(
        "Zapatilla Running","Zapatilla Entrenamiento","Zapatilla Skate","Zapatilla Trekking",
        "Zapatilla Urbana","Zapatilla","Sneaker",
        "Botines","Borcego","Botas","Ojotas","Sandalia","Mocasin","Zapato","Pantufla"
    );

    private static final Set<String> CATEGORIAS_TECH = Set.of(
        "Notebook","PC","Monitor","GPU","CPU","RAM","Gabinete","Teclado","Mouse","Auricular","Webcam",
        "Almacenamiento",
        "Cooler","Fuente","Motherboard","Networking","Cable","Impresión",
        "Joystick","Micrófono","UPS","Tablet","Cámara","Reloj",
        "Mini PC", "Combo de Actualización", "TV y Audio",
        "Consola", "Videojuego", "Accesorio Apple", "Accesorio Gaming",
        "Dock y Hub", "Insumo de Impresión", "Correa de Reloj", "Pasta Térmica"
    );

    private static final Set<String> CATEGORIAS_CELULARES = Set.of("Celular", "Accesorio de Celular");

    private static final Set<String> CATEGORIAS_DEPORTE = Set.of(
        "Pelota","Paleta","Bicicleta","Monopatín","Patineta y Skate","Repuesto de Bicicleta","Pesas","Accesorio de Fitness",
        "Kayak y Bote","Casco","Equipamiento Deportivo"
    );

    private static final Set<String> CATEGORIAS_JUGUETES = Set.of(
        "Juguete","Cama Elástica",
        "Figura Coleccionable","Peluche","Juego de Mesa","Rompecabezas","LEGO","TCG","Artículo de Bebé"
    );

    private static final Set<String> CATEGORIAS_LIBROS = Set.of("Libro");

    private static final Set<String> CATEGORIAS_OFICINA = Set.of(
        "Silla", "Escritorio", "Soporte Monitor", "Soporte Laptop",
        "Iluminación", "Mousepad y Mat", "Organización", "Librería"
    );

    private static final Set<String> CATEGORIAS_CONSTRUCCION = Set.of(
        "Placa Decorativa", "Wall Panel", "Vinilo Decorativo", "Piso", "Césped Sintético",
        "Adhesivo", "Moldura", "Planta Artificial",
        "Cemento", "Ladrillo", "Árido", "Hierro", "Impermeabilizante", "Madera", "Tablero",
        "Chapa", "Aislante", "Placa de Yeso", "Perfilería", "Pintura", "Enduido", "Diluyente",
        "Accesorio de Pintura", "Empapelado", "Puerta", "Ventana", "Portón", "Mosquitero",
        "Toldo", "Cerámico", "Porcelanato", "Pastina", "Revestimiento", "Escalera",
        "Caño", "Accesorio de Caño", "Llave de Paso", "Flexible", "Tanque de Agua", "Bomba de Agua",
        "Canaleta", "Regulador de Gas", "Cable Eléctrico", "Llave de Luz", "Térmica", "Caja Eléctrica",
        "Cablecanal", "Ficha y Prolongador", "Iluminación",
        "Lámpara y Aplique", "Lamparita", "Reflector", "Iluminación de Exterior", "Tira LED y Accesorio de Iluminación",
        "Taladro", "Amoladora", "Sierra", "Soldadora", "Hidrolavadora", "Herramienta Eléctrica",
        "Herramienta Manual", "Accesorio de Herramienta", "Lija", "Caja de Herramientas", "Tornillo",
        "Tarugo", "Clavo", "Fijación", "Bisagra", "Cerradura", "Candado", "Herraje", "Cinta Adhesiva",
        "Guante de Trabajo", "Protección Personal",
        "Soga y Cadena", "Burlete", "Rejilla y Desagüe"
    );

    private static final Set<String> CATEGORIAS_HOGAR = Set.of(
        "Almohadón", "Funda", "Manta", "Mantel", "Alfombra", "Respaldo",
        "Sanitario", "Grifería", "Ducha", "Bañera", "Mampara", "Vanitory", "Bacha", "Accesorio de Baño",
        "Mueble", "Placard", "Cama", "Colchón", "Mesa", "Sillón", "Estantería", "Caja y Canasto", "Basurero",
        "Tendedero", "Colgador", "Artículo de Limpieza", "Sistema Modular", "Espejo", "Cortina", "Ropa de Cama",
        "Toalla", "Decoración", "Bazar", "Mate", "Pila",
        "Planta", "Semilla", "Tierra y Fertilizante", "Maceta", "Riego", "Pulverizador", "Cerco y Media Sombra",
        "Decoración de Jardín", "Herramienta de Jardín", "Máquina de Jardín", "Gazebo y Sombrilla", "Reposera y Hamaca", "Mueble de Exterior", "Depósito de Jardín",
        "Mesa de Exterior", "Silla de Exterior", "Sillón de Exterior", "Juego de Jardín", "Juego de Comedor",
        "Mueble de Cocina", "Rack de TV", "Mesa de Luz", "Cómoda y Chifonier", "Biblioteca", "Vajillero y Aparador", "Zapatero",
        "Parrilla", "Accesorio de Parrilla", "Carbón y Leña", "Pileta", "Inflable", "Químico de Pileta", "Accesorio de Pileta",
        "Carpa", "Bolsa de Dormir", "Conservadora", "Termo y Botella", "Artículo de Camping", "Alimento para Mascota", "Cama para Mascota",
        "Higiene de Mascota", "Accesorio para Mascota", "Lubricante", "Líquido Automotor", "Batería de Auto", "Escobilla de Auto", "Limpieza de Auto",
        "Accesorio de Auto", "Herramienta de Auto", "Seguridad Vial", "Neumático", "Seguridad del Hogar"
    );

    private static final Set<String> CATEGORIAS_ELECTRODOMESTICOS = Set.of(
        "Termotanque", "Calefón", "Calefactor", "Ventilador", "Aire Acondicionado", "Heladera", "Lavarropas",
        "Cocina y Horno", "Campana y Extractor", "Aspiradora", "Pequeño Electrodoméstico",
        "Cafetera", "Licuadora y Procesadora", "Batidora y Mixer", "Freidora de Aire", "Pava Eléctrica", "Tostadora y Sandwichera", "Plancha y Costura", "Balanza", "Cocina", "Horno", "Anafe", "Microondas", "Freezer", "Cava y Exhibidora", "Secarropas", "Lavavajillas", "Campana", "Purificador de Cocina", "Extractor",
        "Soporte TV", "Repuesto de Electrodoméstico"
    );

    private static final Set<String> CATEGORIAS_OTRAS = Set.of("Conjunto","Otros");

    private static final Set<String> CATEGORIAS_SIN_RUBRO = Set.of("Llavero");

    private static final Set<String> CATEGORIAS_BELLEZA = Set.of("Perfume","Desodorante","Maquillaje","Cuidado de la Piel","Cuidado del Cabello","Salud","Cuidado Personal","Higiene Personal");

    public static Set<String> canonicalCategories() {
        Set<String> all = new java.util.HashSet<>();
        all.addAll(INDUMENTARIA_O_CALZADO_EXTRA);
        all.addAll(CATEGORIAS_SUPLEMENTO);
        all.addAll(CATEGORIAS_CALZADO);
        all.addAll(CATEGORIAS_TECH);
        all.addAll(CATEGORIAS_CELULARES);
        all.addAll(CATEGORIAS_DEPORTE);
        all.addAll(CATEGORIAS_JUGUETES);
        all.addAll(CATEGORIAS_LIBROS);
        all.addAll(CATEGORIAS_OFICINA);
        all.addAll(CATEGORIAS_CONSTRUCCION);
        all.addAll(CATEGORIAS_HOGAR);
        all.addAll(CATEGORIAS_ELECTRODOMESTICOS);
        all.addAll(CATEGORIAS_BELLEZA);
        all.addAll(CATEGORIAS_OTRAS);
        all.addAll(CATEGORIAS_SIN_RUBRO);
        return java.util.Collections.unmodifiableSet(all);
    }

    public static boolean esCalzado(String cat) {
        if (cat == null) return false;
        return cat.startsWith("Zapatilla") || cat.equals("Botines") || cat.equals("Borcego")
            || cat.equals("Botas") || cat.equals("Ojotas") || cat.equals("Sneaker")
            || cat.equals("Sandalia") || cat.equals("Mocasin") || cat.equals("Zapato")
            || cat.equals("Pantufla");
    }

    public static boolean esIndumentariaOCalzado(String cat) {
        if (StringUtils.isBlank(cat)) return false;
        return esCalzado(cat) || INDUMENTARIA_O_CALZADO_EXTRA.contains(cat);
    }

    public static boolean esCategoriaOtras(String cat) {
        return cat != null && CATEGORIAS_OTRAS.contains(cat);
    }

    public static boolean esCategoriaSuplemento(String cat) {
        return cat != null && CATEGORIAS_SUPLEMENTO.contains(cat);
    }

    public static boolean esCategoriaConstruccion(String cat) {
        return cat != null && CATEGORIAS_CONSTRUCCION.contains(cat);
    }

    public static boolean esCategoriaDeporte(String cat) {
        return cat != null && CATEGORIAS_DEPORTE.contains(cat);
    }

    public static boolean esCategoriaJuguetes(String cat) {
        return cat != null && CATEGORIAS_JUGUETES.contains(cat);
    }

    public static boolean esCategoriaLibros(String cat) {
        return cat != null && CATEGORIAS_LIBROS.contains(cat);
    }

    public static boolean esCategoriaBelleza(String cat) {
        return cat != null && CATEGORIAS_BELLEZA.contains(cat);
    }

    public static boolean esCategoriaTech(String cat) {
        return cat != null && CATEGORIAS_TECH.contains(cat);
    }

    public static boolean esCategoriaCelulares(String cat) {
        return cat != null && CATEGORIAS_CELULARES.contains(cat);
    }

    public static boolean esCategoriaHogar(String cat) {
        return cat != null && CATEGORIAS_HOGAR.contains(cat);
    }

    public static boolean esCategoriaElectrodomesticos(String cat) {
        return cat != null && CATEGORIAS_ELECTRODOMESTICOS.contains(cat);
    }

    public static Set<String> categoriasConstruccion() {
        return CATEGORIAS_CONSTRUCCION;
    }

    public static Set<String> categoriasHogar() {
        return CATEGORIAS_HOGAR;
    }

    public static Set<String> categoriasElectrodomesticos() {
        return CATEGORIAS_ELECTRODOMESTICOS;
    }

    public static Set<String> categoriasOficina() {
        return CATEGORIAS_OFICINA;
    }
}
