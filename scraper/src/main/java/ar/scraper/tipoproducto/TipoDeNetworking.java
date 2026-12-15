package ar.scraper.tipoproducto;

public final class TipoDeNetworking extends ResolutorDePeriferico {

    public TipoDeNetworking() {
        super("Networking",
                palabras("router access point switch repetidor wifi extensor adaptador red band banda doble dual tribanda triple placa antenas antena puertos gigabit latency low mimo rango gain ganancia alta high fluido streaming potencia giga pcie duan"),
                palabras("outlet"));
    }

    @Override
    protected boolean descarta(String palabra) {
        return super.descarta(palabra) || palabra.length() == 1 && Character.isDigit(palabra.charAt(0));
    }
}
