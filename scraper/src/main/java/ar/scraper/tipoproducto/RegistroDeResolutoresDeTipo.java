package ar.scraper.tipoproducto;

import ar.scraper.model.Product;
import ar.scraper.model.TipoRef;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class RegistroDeResolutoresDeTipo {

    private final Map<String, ResolutorDeTipo> porCategoria = new HashMap<>();

    public RegistroDeResolutoresDeTipo(List<ResolutorDeTipo> resolutores) {
        for (ResolutorDeTipo resolutor : resolutores) {
            if (resolutor.categorias().isEmpty()) {
                throw new IllegalArgumentException("sin categorias en " + resolutor.getClass().getName());
            }
            for (String categoria : resolutor.categorias()) {
                String clave = clave(categoria);
                if (clave.isEmpty()) {
                    throw new IllegalArgumentException("categoria vacia en " + resolutor.getClass().getName());
                }
                if (porCategoria.putIfAbsent(clave, resolutor) != null) {
                    throw new IllegalArgumentException("categoria duplicada: " + clave);
                }
            }
        }
    }

    public static RegistroDeResolutoresDeTipo porDefecto() {
        return new RegistroDeResolutoresDeTipo(List.of(
                new TipoDeAlmacenamiento(), new TipoDeRam(), new TipoDeGpu(), new TipoDeCpu(),
                new TipoDeMotherboard(), new TipoDeFuente(), new TipoDeMonitor(), new TipoDeCooler(),
                new TipoDeGabinete(), new TipoDeMouse(), new TipoDeTeclado(), new TipoDeAuricular(),
                new TipoDeNotebook(), new TipoDeCelular(), new TipoDeNetworking(), new TipoDeJoystick(),
                new TipoDeCalzado(), new TipoDeSuplemento()));
    }

    public Set<String> categorias() {
        return Set.copyOf(porCategoria.keySet());
    }

    public Optional<TipoProducto> resolver(Product p) {
        ResolutorDeTipo resolutor = porCategoria.get(clave(p.categoria()));
        if (resolutor == null) return Optional.empty();
        return resolutor.resolver(p);
    }

    public Product conTipo(Product p) {
        TipoRef tipo = resolver(p).map(t -> new TipoRef(t.identidad(), t.etiqueta())).orElse(null);
        return p.toBuilder().tipo(tipo).build();
    }

    private static String clave(String categoria) {
        return StringUtils.trimToEmpty(categoria);
    }
}
