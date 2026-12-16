package ar.scraper.tipoproducto;

public final class TipoDeGabinete extends ResolutorDePeriferico {

    public TipoDeGabinete() {
        super("Gabinete",
                palabras("gabinete case atx matx mid tower full vidrio templado tg coolers cooler fans fan vertical fuente ventiladores paneles panel panoramic panoramico pano"),
                palabras("pedal"));
    }

    @Override
    protected boolean descarta(String palabra) {
        return super.descarta(palabra) || palabra.matches("\\d+fan|x\\d|tg|mid|tower");
    }
}
