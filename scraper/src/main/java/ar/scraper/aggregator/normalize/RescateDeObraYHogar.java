package ar.scraper.aggregator.normalize;

import java.util.List;
import java.util.regex.Pattern;

final class RescateDeObraYHogar {

    private static final String VENTA = "^(?:(?:pack|set|kit|combo|juego|x?[0-9]+|x|de|completo) )*";

    private record Regla(String categoria, Pattern patron) {
    }

    private static final List<Regla> REGLAS = List.of(
            regla("Accesorio de Pintura", "(?:repuesto aplicador|film (?:para )?enmascarar|tela p pintor|rodillo (?!saca)|filtro descartable para pintura|balde plastico para pintura|boquillas 3m|pico de pistola de pintar|plaqueta plastico)"),
            regla("Revestimiento", "(?:(?:completo |pasos )?microcemento|micropiso|base plastica para revestimiento)"),
            regla("Cemento", "(?:repara baches|base niveladora)"),
            regla("Pintura", "(?:fondo aerosol|albalatex|albacryl|ecolatex|latex|pintura|laca|piso laca|rust oleum|tersuave latex|aceite (?:para madera|de lino)|catalizador rapido|floresta)\\b"),
            regla("Accesorio de Herramienta", "(?:pano (?:para lustrar|lana|al cromo|con abrojo|doble)|plato goma|boquilla (?:para )?termofusion|disco de sierra|cargador .*herramientas|soporte 3m)"),
            regla("Fijación", "grampas? para engrampadora"),
            regla("Tarugo", "tornillos y tarugos"),
            regla("Herramienta Manual", "(?:plato yesero|pinza (?:pico|cocodrilo)|espatulas|repuesto (?:refilador|hoja)|laminas metalicas|minicepillos|engrapadora|prensa tipo|tester|buscapolos|pistola aplicadora)"),
            regla("Hidrolavadora", "hidrolavadora\\b"),
            regla("Amoladora", "amoladora\\b"),
            regla("Sierra", "sierra ingleteadora"),
            regla("Soldadora", "cortadora de plasma"),
            regla("Aspiradora", "lava aspiradora"),
            regla("Herramienta Eléctrica", "(?:acanaladora|lustralijadora|cepillo electrico|mini torno|afilador electrico|elevador de placa|pistola (?:encoladora|soplete)|sacabollos|(?:micro )?soldador\\b|her+amientas multiproposito inalambrica)"),
            regla("Herramienta de Auto", "(?:compresor doble cilindro|embudo para lubricantes|calibre digital de presion)"),
            regla("Guante de Trabajo", "guantes? (?:mapa|de nitrilo)"),
            regla("Protección Personal", "(?:mascarilla|semi ?mascara|mascara (?:para soldar|fotosensible)|traje de proteccion|par respirador|cartucho 3m)"),
            regla("Cinta Adhesiva", "(?:cinta (?:azul|pvc|de pvc|refrigeracion|para ducto|de ducto|tela|reparadora|multiproposito|antiderrapante|peligro)|cintas (?:pvc|adhesivas)|tiras (?:de montaje|adhesivas)|placa adhesiva doble)"),
            regla("Herraje", "(?:felpas?\\b|fieltros?\\b|protector (?:de )?fieltro|base para mesa)"),
            regla("Plancha y Costura", "(?:tablas? (?:de |para )?planch|funda (?:para )?tabla (?:de )?plan)"),
            regla("Artículo de Limpieza", "(?:limpiador (?!a vapor|nasa|facial|lingual|de lengua)|quita sarro|gel (?:quita|limpia) |destapador|(?:cinta|cepillo|disco|tirabuzon|fleje) (?:\\w+ )?destapa|acido limpiador|soporte escobero|rodillo saca|balde plastico)"),
            regla("Limpieza de Auto", "(?:liquido limpia parabrisas|pulidor 3m|pulido lustre|(?:m10 |renovador de )silicona aromatizada)"),
            regla("Organización", "(?:broches para ropa|bolsas (?:de lavado|lavanderia)|dispensador lavanderia|especiero|portacubiertos|cajonera\\b|org escritorio)"),
            regla("Estantería", "modulo organizador"),
            regla("Mueble de Cocina", "organizador despensero"),
            regla("Librería", "(?:pizarra|planner|caballete pizarra|bolsa (?:de )?regalo|papel de regalo)\\b"),
            regla("Madera", "(?:escalon (?:pino|madera)|contrahuella|pasamanos|balaustre (?!metalico)|descanso panel madera)"),
            regla("Hierro", "(?:hierro (?:angulo|cuadrado|planchuela)|angulo hierro|barra (?:en rollo )?b[0-9]+)"),
            regla("Chapa", "chapa perforada"),
            regla("Perfilería", "(?:perfil|solera|larguero para cielorraso|angulo (?:perfileria|cantonera|de ajuste)|tapa de perfil|suspension para panel)\\b"),
            regla("Adhesivo", "(?:sella ?rosca|sellador|fischer sellador|unipox|la gotita|sika sellador|sikalatex|fastix|aerosol adhesivo|ligante adhesivo)\\b"),
            regla("Impermeabilizante", "(?:tapagoteras|banda selladora)"),
            regla("Bomba de Agua", "(?:presurizador bomba|controlador electronico para presurizacion)"),
            regla("Accesorio de Caño", "(?:union para cano|conector (?:reglamentario )?pvc)"),
            regla("Iluminación", "(?:fotocontrol|fotocelula|luz de emergencia)"),
            regla("Lámpara y Aplique", "liston tubo led"),
            regla("Accesorio de Parrilla", "(?:(?:utensilios )?para asado|lenero parrilla|base para parrilla)"),
            regla("Bazar", "(?:vasos|cubiertos|(?:x )?[0-9]* ?(?:cuchillos|tenedores)|chef tramontina|pzs con tabla)\\b"),
            regla("Silla de Exterior", "(?:banquetas? plegables?|banquito plegable)"),
            regla("Silla", "banquetas? (?:altas?|tapizadas?)"),
            regla("Reposera y Hamaca", "reposeras?\\b"),
            regla("Gazebo y Sombrilla", "sombrilla\\b"),
            regla("Mesa de Exterior", "mesa plegable de camping"),
            regla("Artículo de Camping", "(?:colchon inflable|carro playero)"),
            regla("Colchón", "(?:conjunto )?colchon sommier"),
            regla("Mampara", "box cabina de ducha"),
            regla("Escritorio", "escritorio\\b"),
            regla("Juego de Comedor", "barra .*\\bbanquetas\\b"),
            regla("Seguridad del Hogar", "caja porta valores"),
            regla("Termo y Botella", "(?:stanley )?termo\\b"),
            regla("Lubricante", "wd ?40\\b"),
            regla("Químico de Pileta", "(?:clorotec pastillas|regulador corrector de ph)"),
            regla("Accesorio de Pileta", "(?:clorotec saca ?hojas|robot limpiafondo)"),
            regla("Aislante", "rollo lana de vidrio"),
            regla("Equipamiento Deportivo", "tabla barrenador"),
            regla("Accesorio de Fitness", "(?:pilates|aro fibra de vidrio)\\b"),
            regla("Heladera", "minibar\\b"),
            regla("Accesorio de Auto", "alfombras pvc"),
            regla("Cama para Mascota", "colchoneta lassie"),
            regla("Accesorio de Celular", "(?:porta celular|soporte tablet)"),
            regla("Vinilo Decorativo", "papel vinilico"),
            regla("Soga y Cadena", "cadena decorativa"));

    private RescateDeObraYHogar() {
    }

    static String aplicar(String texto) {
        return REGLAS.stream().filter(r -> r.patron().matcher(texto).find()).map(Regla::categoria).findFirst().orElse("Otros");
    }

    private static Regla regla(String categoria, String patron) {
        return new Regla(categoria, Pattern.compile(VENTA + patron));
    }
}
