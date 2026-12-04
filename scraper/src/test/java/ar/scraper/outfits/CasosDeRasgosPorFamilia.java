package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.AtributosCalzado;
import ar.scraper.model.atributos.AtributosCelular;
import ar.scraper.model.atributos.AtributosColchon;
import ar.scraper.model.atributos.AtributosCpu;
import ar.scraper.model.atributos.AtributosDesodorante;
import ar.scraper.model.atributos.AtributosElectro;
import ar.scraper.model.atributos.AtributosHeladera;
import ar.scraper.model.atributos.AtributosIluminacion;
import ar.scraper.model.atributos.AtributosJuguete;
import ar.scraper.model.atributos.AtributosLavarropas;
import ar.scraper.model.atributos.AtributosPerfume;
import ar.scraper.model.atributos.AtributosPintura;
import ar.scraper.model.atributos.AtributosRam;
import ar.scraper.model.atributos.AtributosSuplemento;
import ar.scraper.model.atributos.AtributosTelevisor;
import ar.scraper.model.atributos.belleza.Concentracion;
import ar.scraper.model.atributos.calzado.UsoDeCalzado;
import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;

import java.util.List;

final class CasosDeRasgosPorFamilia {

    record Caso(String nombre, String categoria, String rubro, Atributos gustado, Atributos otro,
                boolean separaLaLineaBase) {
        @Override
        public String toString() {
            return nombre;
        }

        Product producto(Atributos atributos, String variante, int i) {
            return Product.builder().sitio("S" + i % 7).nombre("Articulo de prueba " + nombre).precio(1000)
                    .url(String.format("https://f/%s/%s/%03d", nombre, variante, i)).imagenUrl("f" + nombre + i)
                    .categoria(categoria).talles(List.of())
                    .ml(new Product.MlScore(50, List.of(), false, "estable", 50, 0.0, "standard"))
                    .rubro(rubro).atributos(atributos).build();
        }
    }

    private CasosDeRasgosPorFamilia() {}

    static List<Caso> todos() {
        return List.of(
                new Caso("ssd-1tb-contra-128gb", "Almacenamiento", "tecnologia",
                        new AtributosAlmacenamiento(1000, TipoAlmacenamiento.NVME),
                        new AtributosAlmacenamiento(128, TipoAlmacenamiento.NVME), false),
                new Caso("ssd-nvme-contra-hdd", "Almacenamiento", "tecnologia",
                        new AtributosAlmacenamiento(1000, TipoAlmacenamiento.NVME),
                        new AtributosAlmacenamiento(1000, TipoAlmacenamiento.HDD), true),
                new Caso("ram-ddr5-contra-ddr4", "RAM", "tecnologia",
                        new AtributosRam("DDR5", 16, "DIMM", 0, 2, 0),
                        new AtributosRam("DDR4", 16, "DIMM", 0, 2, 0), true),
                new Caso("ram-6000-contra-3200", "RAM", "tecnologia",
                        new AtributosRam("DDR5", 16, "DIMM", 6000, 2, 0),
                        new AtributosRam("DDR5", 16, "DIMM", 3200, 2, 0), true),
                new Caso("cpu-am5-contra-lga1700", "CPU", "tecnologia",
                        new AtributosCpu("AM5", Gama.ALTA, 0, "AMD", 0, ""),
                        new AtributosCpu("LGA1700", Gama.ALTA, 0, "AMD", 0, ""), true),
                new Caso("perfume-edp-contra-body-splash", "Perfume", "perfumeria",
                        new AtributosPerfume(100, Concentracion.EAU_DE_PARFUM),
                        new AtributosPerfume(100, Concentracion.BODY_SPLASH), true),
                new Caso("desodorante-150-contra-50", "Desodorante", "perfumeria",
                        new AtributosDesodorante(150), new AtributosDesodorante(50), true),
                new Caso("isolate-2kg-contra-1kg", "Proteína Isolada", "suplementos",
                        new AtributosSuplemento("isolate", FamiliaDeTamanio.MASA, 2000),
                        new AtributosSuplemento("isolate", FamiliaDeTamanio.MASA, 1000), true),
                new Caso("isolate-contra-concentrada", "Proteína", "suplementos",
                        new AtributosSuplemento("isolate", FamiliaDeTamanio.MASA, 1000),
                        new AtributosSuplemento("concentrada", FamiliaDeTamanio.MASA, 1000), true),
                new Caso("air-force-1-contra-dunk", "Zapatilla Urbana", "indumentaria",
                        new AtributosCalzado(UsoDeCalzado.URBANA, "Air Force 1"),
                        new AtributosCalzado(UsoDeCalzado.URBANA, "Dunk"), true),
                new Caso("franquicia-star-wars-contra-pokemon", "Juguete", "juguetes",
                        new AtributosJuguete("Star Wars"), new AtributosJuguete("Pokemon"), true),
                new Caso("celular-256gb-contra-64gb", "Celular", "celulares",
                        new AtributosCelular(256, 8, 6.7), new AtributosCelular(64, 8, 6.7), true),
                new Caso("celular-pantalla-grande-contra-compacta", "Celular", "celulares",
                        new AtributosCelular(128, 8, 6.9), new AtributosCelular(128, 8, 6.1), true),
                new Caso("televisor-65-contra-32", "TV y Audio", "electro",
                        new AtributosTelevisor(65), new AtributosTelevisor(32), true),
                new Caso("heladera-450-contra-150", "Heladera", "electro",
                        new AtributosHeladera(450), new AtributosHeladera(150), true),
                new Caso("lavarropas-10kg-contra-6kg", "Lavarropas", "electro",
                        new AtributosLavarropas(10), new AtributosLavarropas(6), true),
                new Caso("calefactor-2000w-contra-600w", "Calefactor", "electro",
                        new AtributosElectro(2000, 0), new AtributosElectro(600, 0), true),
                new Caso("colchon-160-contra-90", "Colchón", "hogar",
                        new AtributosColchon(160, 190, 0), new AtributosColchon(90, 190, 0), true),
                new Caso("pintura-20l-contra-1l", "Pintura", "construccion",
                        new AtributosPintura(20), new AtributosPintura(1), true),
                new Caso("lampara-9w-contra-60w", "Iluminación", "hogar",
                        new AtributosIluminacion(9), new AtributosIluminacion(60), true));
    }
}
