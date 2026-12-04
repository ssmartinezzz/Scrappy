package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.AtributosCalzado;
import ar.scraper.model.atributos.AtributosCelular;
import ar.scraper.model.atributos.AtributosColchon;
import ar.scraper.model.atributos.AtributosCooler;
import ar.scraper.model.atributos.AtributosCpu;
import ar.scraper.model.atributos.AtributosDesodorante;
import ar.scraper.model.atributos.AtributosElectro;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.AtributosGabinete;
import ar.scraper.model.atributos.AtributosGpu;
import ar.scraper.model.atributos.AtributosHeladera;
import ar.scraper.model.atributos.AtributosIluminacion;
import ar.scraper.model.atributos.AtributosJuguete;
import ar.scraper.model.atributos.AtributosLavarropas;
import ar.scraper.model.atributos.AtributosMiniPc;
import ar.scraper.model.atributos.AtributosMotherboard;
import ar.scraper.model.atributos.AtributosPerfume;
import ar.scraper.model.atributos.AtributosPintura;
import ar.scraper.model.atributos.AtributosRam;
import ar.scraper.model.atributos.AtributosSuplemento;
import ar.scraper.model.atributos.AtributosTelevisor;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.model.atributos.belleza.Concentracion;
import ar.scraper.model.atributos.calzado.UsoDeCalzado;
import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.ClaseDisipador;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TamanioGabinete;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Per-family trait extractors: exact traits, abstention and no double counting")
class RasgosPorFamiliaTest {

    private static List<String> rasgos(String categoria, Atributos atributos) {
        Product p = Product.builder().sitio("tienda").nombre("Producto").precio(1).url("u").categoria(categoria)
                .atributos(atributos).build();
        List<String> salida = new ArrayList<>();
        new RasgosDeAtributos().agregar(p, salida::add);
        return salida;
    }

    @Test
    @DisplayName("every typed family has an extractor registered by record class")
    void todasLasFamiliasEstanRegistradas() {
        var registrados = RasgosTipados.porDefecto().keySet();
        List<Class<? extends Atributos>> esperadas = List.of(AtributosCpu.class, AtributosMotherboard.class, AtributosRam.class,
                AtributosGpu.class, AtributosFuente.class, AtributosGabinete.class, AtributosCooler.class,
                AtributosAlmacenamiento.class, AtributosMiniPc.class, AtributosSuplemento.class,
                AtributosPerfume.class, AtributosDesodorante.class, AtributosCalzado.class, AtributosJuguete.class,
                AtributosCelular.class, AtributosTelevisor.class, AtributosHeladera.class,
                AtributosLavarropas.class, AtributosElectro.class, AtributosColchon.class, AtributosPintura.class,
                AtributosIluminacion.class);
        assertThat(registrados).containsExactlyInAnyOrderElementsOf(esperadas);
        assertThat(registrados).doesNotContain(SinAtributos.class);
    }

    @Test
    @DisplayName("an empty family record abstains: no trait at all")
    void atributosVaciosNoEmitenNada() {
        assertThat(rasgos("Perfume", new AtributosPerfume(0, Concentracion.DESCONOCIDA))).isEmpty();
        assertThat(rasgos("Desodorante", new AtributosDesodorante(0))).isEmpty();
        assertThat(rasgos("Proteína", AtributosSuplemento.SIN_DATOS)).isEmpty();
        assertThat(rasgos("Zapatilla Urbana", new AtributosCalzado(UsoDeCalzado.DESCONOCIDO, ""))).isEmpty();
        assertThat(rasgos("Juguete", new AtributosJuguete(""))).isEmpty();
        assertThat(rasgos("Celular", new AtributosCelular(0, 0, 0))).isEmpty();
        assertThat(rasgos("TV y Audio", new AtributosTelevisor(0))).isEmpty();
        assertThat(rasgos("Heladera", new AtributosHeladera(0))).isEmpty();
        assertThat(rasgos("Lavarropas", new AtributosLavarropas(0))).isEmpty();
        assertThat(rasgos("Calefactor", new AtributosElectro(0, 0))).isEmpty();
        assertThat(rasgos("Colchón", new AtributosColchon(0, 0, 0))).isEmpty();
        assertThat(rasgos("Pintura", new AtributosPintura(0))).isEmpty();
        assertThat(rasgos("Iluminación", new AtributosIluminacion(0))).isEmpty();
    }

    @Test
    @DisplayName("a blank categoria emits nothing: the key would not be a key")
    void sinCategoriaNoHayRasgo() {
        assertThat(rasgos("", new AtributosJuguete("Star Wars"))).isEmpty();
        assertThat(rasgos(null, new AtributosCelular(256, 8, 6.7))).isEmpty();
    }

    @Test
    @DisplayName("perfume: concentration plus a volume bucket, accent-free and lowercase")
    void perfume() {
        assertThat(rasgos("Perfume", new AtributosPerfume(100, Concentracion.EAU_DE_PARFUM)))
                .containsExactly("a:perfume:concentracion:eau-de-parfum", "a:perfume:volumen:100");
        assertThat(rasgos("Perfume", new AtributosPerfume(0, Concentracion.BODY_SPLASH)))
                .containsExactly("a:perfume:concentracion:body-splash");
        assertThat(rasgos("Perfume", new AtributosPerfume(75, Concentracion.DESCONOCIDA)))
                .containsExactly("a:perfume:volumen:75-80");
    }

    @Test
    @DisplayName("deodorant: volume bucket only")
    void desodorante() {
        assertThat(rasgos("Desodorante", new AtributosDesodorante(150)))
                .containsExactly("a:desodorante:volumen:140-200");
    }

    @Test
    @DisplayName("supplement: subtype plus a size ladder in the right family")
    void suplemento() {
        assertThat(rasgos("Proteína Isolada", new AtributosSuplemento("isolate", FamiliaDeTamanio.MASA, 2000)))
                .containsExactly("a:proteina-isolada:subtipo:isolate", "a:proteina-isolada:tamanio:2kg",
                        "a:proteina-isolada:tamanio:>=hasta-200g", "a:proteina-isolada:tamanio:>=250-300g",
                        "a:proteina-isolada:tamanio:>=500g", "a:proteina-isolada:tamanio:>=1kg",
                        "a:proteina-isolada:tamanio:>=2kg");
        assertThat(rasgos("Creatina", new AtributosSuplemento("", FamiliaDeTamanio.CONTEO, 60)))
                .containsExactly("a:creatina:tamanio:60", "a:creatina:tamanio:>=hasta-15",
                        "a:creatina:tamanio:>=30", "a:creatina:tamanio:>=60");
        assertThat(rasgos("Pre-Workout", new AtributosSuplemento("pre", FamiliaDeTamanio.DESCONOCIDA, 0)))
                .containsExactly("a:pre-workout:subtipo:pre");
    }

    @Test
    @DisplayName("footwear: the model, nothing else (use is already the categoria trait)")
    void calzado() {
        assertThat(rasgos("Zapatilla Urbana", new AtributosCalzado(UsoDeCalzado.URBANA, "Air Force 1")))
                .containsExactly("a:zapatilla-urbana:modelo:air-force-1");
    }

    @Test
    @DisplayName("toy: the franchise")
    void juguete() {
        assertThat(rasgos("Juguete", new AtributosJuguete("Star Wars")))
                .containsExactly("a:juguete:franquicia:star-wars");
    }

    @Test
    @DisplayName("phone: storage and RAM ladders, screen buckets")
    void celular() {
        assertThat(rasgos("Celular", new AtributosCelular(256, 8, 6.7)))
                .containsExactly("a:celular:almacenamiento:256gb", "a:celular:almacenamiento:>=64gb",
                        "a:celular:almacenamiento:>=128gb", "a:celular:almacenamiento:>=256gb",
                        "a:celular:ram:8gb", "a:celular:ram:>=4gb", "a:celular:ram:>=8gb",
                        "a:celular:pulgadas:6-7");
    }

    @Test
    @DisplayName("television, fridge, washer: one ladder each")
    void electro() {
        assertThat(rasgos("TV y Audio", new AtributosTelevisor(55)))
                .containsExactly("a:tv-y-audio:pulgadas:55", "a:tv-y-audio:pulgadas:>=hasta-32",
                        "a:tv-y-audio:pulgadas:>=40-43", "a:tv-y-audio:pulgadas:>=50", "a:tv-y-audio:pulgadas:>=55");
        assertThat(rasgos("Heladera", new AtributosHeladera(340)))
                .containsExactly("a:heladera:litros:250-350", "a:heladera:litros:>=hasta-150",
                        "a:heladera:litros:>=150-250", "a:heladera:litros:>=250-350");
        assertThat(rasgos("Lavarropas", new AtributosLavarropas(8)))
                .containsExactly("a:lavarropas:carga:8kg", "a:lavarropas:carga:>=6kg", "a:lavarropas:carga:>=8kg");
    }

    @Test
    @DisplayName("small appliance: power as plain buckets, litres as a ladder")
    void electrodomestico() {
        assertThat(rasgos("Calefactor", new AtributosElectro(2000, 0)))
                .containsExactly("a:calefactor:watts:1800-2100");
        assertThat(rasgos("Cocina y Horno", new AtributosElectro(0, 30)))
                .containsExactly("a:cocina-y-horno:litros:25-50", "a:cocina-y-horno:litros:>=hasta-1",
                        "a:cocina-y-horno:litros:>=1-3", "a:cocina-y-horno:litros:>=3-10",
                        "a:cocina-y-horno:litros:>=10-25", "a:cocina-y-horno:litros:>=25-50");
    }

    @Test
    @DisplayName("home: mattress width bucket, paint litres ladder, lamp watts buckets")
    void hogar() {
        assertThat(rasgos("Colchón", new AtributosColchon(160, 190, 25)))
                .containsExactly("a:colchon:ancho:160");
        assertThat(rasgos("Pintura", new AtributosPintura(4)))
                .containsExactly("a:pintura:litros:4l", "a:pintura:litros:>=hasta-500ml", "a:pintura:litros:>=1l",
                        "a:pintura:litros:>=2l", "a:pintura:litros:>=4l");
        assertThat(rasgos("Iluminación", new AtributosIluminacion(9)))
                .containsExactly("a:iluminacion:watts:9-15");
    }

    @Test
    @DisplayName("technology: categorical traits only, abstentions skipped")
    void tecnologiaCategorica() {
        assertThat(rasgos("CPU", new AtributosCpu("AM5", Gama.ALTA, 9, "AMD", 7, "Ryzen 7 7800X3D")))
                .containsExactly("a:cpu:socket:am5", "a:cpu:gama:alta", "a:cpu:chip:amd", "a:cpu:modelo:ryzen-7-7800x3d");
        assertThat(rasgos("CPU", new AtributosCpu("", Gama.DESCONOCIDA, 0, "", 0, ""))).isEmpty();
        assertThat(rasgos("Motherboard", new AtributosMotherboard("AM5", "DDR5", "ATX", "AMD", 6, true, 2022)))
                .containsExactly("a:motherboard:socket:am5", "a:motherboard:ddr:ddr5", "a:motherboard:formato:atx",
                        "a:motherboard:chip:amd", "a:motherboard:wifi:si");
        assertThat(rasgos("Motherboard", new AtributosMotherboard("", "", "", "", 0, false, 0))).isEmpty();
        assertThat(rasgos("GPU", new AtributosGpu("NVIDIA", Gama.MEDIA, 4, 12, 6, "RTX 4070")))
                .containsExactly("a:gpu:chip:nvidia", "a:gpu:gama:media", "a:gpu:modelo:rtx-4070");
        assertThat(rasgos("Fuente", new AtributosFuente(750, Certificacion.GOLD)))
                .containsExactly("a:fuente:certificacion:gold");
        assertThat(rasgos("Fuente", new AtributosFuente(750, Certificacion.NINGUNA))).isEmpty();
        assertThat(rasgos("Gabinete", new AtributosGabinete("ATX", TamanioGabinete.MID)))
                .containsExactly("a:gabinete:formato:atx", "a:gabinete:tamanio:mid");
        assertThat(rasgos("Cooler", new AtributosCooler(TipoCooler.AIRE, 0, ClaseDisipador.DOBLE_TORRE, 6,
                List.of("AM5", "LGA1700"))))
                .containsExactly("a:cooler:tipo:aire", "a:cooler:disipador:doble-torre", "a:cooler:socket:am5",
                        "a:cooler:socket:lga1700");
        assertThat(rasgos("Almacenamiento", new AtributosAlmacenamiento(1000, TipoAlmacenamiento.NVME)))
                .containsExactly("a:almacenamiento:tipo:nvme");
        assertThat(rasgos("Mini PC", new AtributosMiniPc(Gama.BAJA, "Intel", 3, 256)))
                .containsExactly("a:mini-pc:gama:baja", "a:mini-pc:chip:intel");
    }

    @Test
    @DisplayName("technology: RAM speed is a ladder; capacity is left to RasgosCapacidad, so nothing is counted twice")
    void tecnologiaNoDuplicaLaCapacidad() {
        List<String> ram = rasgos("RAM", new AtributosRam("DDR5", 32, "DIMM", 6000, 2, 36));
        assertThat(ram).contains("a:ram:ddr:ddr5", "a:ram:memoria:dimm", "a:ram:velocidad:5600-6000",
                "a:ram:velocidad:>=5600-6000");
        assertThat(ram).noneMatch(t -> t.startsWith("k:") || t.contains(":capacidad"));
        assertThat(rasgos("GPU", new AtributosGpu("NVIDIA", Gama.ALTA, 4, 16, 6, ""))).noneMatch(t -> t.contains("16"));
        assertThat(rasgos("Fuente", new AtributosFuente(850, Certificacion.NINGUNA))).isEmpty();
        assertThat(rasgos("Cooler", new AtributosCooler(TipoCooler.LIQUIDO, 360, ClaseDisipador.DESCONOCIDA, 0,
                List.of()))).containsExactly("a:cooler:tipo:liquido");
    }

    @Test
    @DisplayName("the default index keeps the capacity traits byte-identical next to the typed ones")
    void elIndiceMantieneLosRasgosDeCapacidad() {
        Product ssd = Product.builder().sitio("tienda").nombre("Disco").precio(1).url("u").categoria("Almacenamiento")
                .atributos(new AtributosAlmacenamiento(1000, TipoAlmacenamiento.NVME)).build();
        var vector = new TextSimilarityIndex(List.of(ssd)).vectorDe("u").keySet();
        assertThat(vector).contains("k:almacenamiento:1tb", "k:almacenamiento:>=128gb", "k:almacenamiento:>=1tb",
                "a:almacenamiento:tipo:nvme");
    }
}
