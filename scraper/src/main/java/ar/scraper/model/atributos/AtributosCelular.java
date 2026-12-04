package ar.scraper.model.atributos;

public record AtributosCelular(int almacenamientoGb, int ramGb, double pulgadas, int bateriaMah) implements Atributos {

    public static final String CATEGORIA = "Celular";
    public static final String SUB_SMARTPHONE = "Smartphone";

    public AtributosCelular {
        if (almacenamientoGb < 0) almacenamientoGb = 0;
        if (ramGb < 0) ramGb = 0;
        if (pulgadas < 0.0) pulgadas = 0.0;
        if (bateriaMah < 0) bateriaMah = 0;
    }
}
