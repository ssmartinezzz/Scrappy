package ar.scraper.aggregator.normalize;

final class GamingClassifier implements FamiliaClassifier {

    @Override
    public String clasificar(TextoClasificable texto) {
        String tokens = GamingReglas.tokens(texto.normalizado());
        String categoria = candidata(texto, tokens);
        return categoria.isEmpty() || GamingReglas.esFueraDeGaming(tokens) ? "" : categoria;
    }

    private String candidata(TextoClasificable texto, String tokens) {
        boolean plataforma = GamingReglas.puedeNombrarPlataforma(tokens);
        if (plataforma && GamingReglas.esAccesorio(texto.normalizado(), tokens)) return "Accesorio Gaming";
        if (GamingReglas.esConsola(tokens)) return "Consola";
        if (esConsolaPorModelo(texto)) return "Consola";
        if (esControl(texto)) return "Joystick";
        if (esConsolaPorNombre(texto)) return "Consola";
        if (plataforma && (GamingReglas.esControl(tokens) || GamingReglas.esVolante(tokens))) return "Joystick";
        if (esVideojuego(texto)) return "Videojuego";
        if (plataforma && GamingReglas.esVideojuego(tokens)) return "Videojuego";
        return "";
    }

    private boolean esControl(TextoClasificable texto) {
        return texto.contiene(GarmentTaxonomy.KW_CONTROL_GAMING)
                && (texto.contiene(GarmentTaxonomy.KW_PLATAFORMA) || texto.contiene(GarmentTaxonomy.KW_MARCA_GAMING))
                && !esAccesorio(texto);
    }

    private boolean esConsolaPorModelo(TextoClasificable texto) {
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_CONSOLA_ARCADE_LIDER)) return true;
        return !texto.contiene(GarmentTaxonomy.KW_ACCESORIO_CONSOLA)
                && texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_CONSOLA_LIDER);
    }

    private boolean esConsolaPorNombre(TextoClasificable texto) {
        if (texto.contiene(GarmentTaxonomy.KW_ACCESORIO_CONSOLA)) return false;
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_CONSOLA_MODELO_LIDER)) return true;
        boolean lideraNombre = texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_CONSOLA_NOMBRE_LIDER);
        if (lideraNombre && texto.contiene(GarmentTaxonomy.KW_CONSOLA_CALIFICADOR)) return true;
        return texto.contiene(GarmentTaxonomy.KW_CONSOLA_PALABRA)
                && texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_PLATAFORMA);
    }

    private boolean esVideojuego(TextoClasificable texto) {
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_VIDEOJUEGO_LIDER)) return true;
        if (esAccesorio(texto) || texto.contiene(GarmentTaxonomy.KW_CONTROL_GAMING)) return false;
        return texto.contiene(GarmentTaxonomy.KW_PLATAFORMA) || terminaEnSwitchDeJuego(texto);
    }

    private boolean terminaEnSwitchDeJuego(TextoClasificable texto) {
        return texto.normalizado().endsWith(" switch ") && !texto.contiene(GarmentTaxonomy.KW_SWITCH_DE_RED);
    }

    private boolean esAccesorio(TextoClasificable texto) {
        return texto.contiene(GarmentTaxonomy.KW_ACCESORIO_GAMING);
    }
}
