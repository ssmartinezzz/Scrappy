package ar.scraper.ml;

import ar.scraper.financiacion.Preset;
import ar.scraper.financiacion.PresetPort;
import ar.scraper.indices.Indice;
import ar.scraper.indices.IndiceService;
import ar.scraper.model.Product;
import ar.scraper.model.Product.SenalFinanciacion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;

@Component
@RequiredArgsConstructor
public class FinanciacionEnricher {

    private static final Logger LOG = LoggerFactory.getLogger(FinanciacionEnricher.class);

    private final PresetPort presets;
    private final IndiceService indiceService;

    public List<Product> enriquecer(List<Product> productos) {
        if (productos == null || productos.isEmpty()) return productos;

        Optional<Preset> activo = presets.cargarPresetActivo();
        if (activo.isEmpty()) {
            LOG.info("[FINAN] Sin preset activo — señal de financiación queda en sin_preset_activo para {} productos", productos.size());
            return withEmptyFinanciacion(productos);
        }

        Preset preset = activo.get();
        double iMensual = indiceService.variacionMensual(Indice.IPC).orElse(0.0) / 100.0;

        List<Product> result = new ArrayList<>(productos.size());
        int enriquecidos = 0;
        for (Product p : productos) {
            SenalFinanciacion finan = FinanciacionCalculator.compute(
                    p.precio(), preset.recargoPct(), preset.cuotas(), iMensual);
            result.add(withFinan(p, finan));
            if (!"sin_datos".equals(finan.senal())) enriquecidos++;
        }

        LOG.info("[FINAN] {} productos con señal de financiación calculada (de {}, preset \"{}\")",
                enriquecidos, productos.size(), preset.label());
        return result;
    }

    private List<Product> withEmptyFinanciacion(List<Product> productos) {
        List<Product> result = new ArrayList<>(productos.size());
        for (Product p : productos) {
            result.add(withFinan(p, SIN_PRESET_ACTIVO));
        }
        return result;
    }

    private static final SenalFinanciacion SIN_PRESET_ACTIVO =
            new SenalFinanciacion("sin_preset_activo", 0, 0, 0, 0, 0);

    private static Product withFinan(Product p, SenalFinanciacion finan) {
        return p.toBuilder()
                .rubro(p.rubro() != null ? p.rubro() : "indumentaria")
                .finan(finan)
                .subCategoria(StringUtils.defaultString(p.subCategoria()))
                .build();
    }
}
