package ar.scraper.web.cache;

import ar.scraper.catalog.CatalogoActualizado;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.Supplier;
import java.util.zip.GZIPOutputStream;

@Component
public class CuerposGzip {

    private static final int MAX_VISTAS = 16;

    private final Cache<List<?>, byte[]> cuerpos = Caffeine.newBuilder()
            .weakKeys()
            .maximumSize(MAX_VISTAS)
            .build();

    public byte[] de(List<?> vista, Supplier<byte[]> serializador) {
        return cuerpos.get(vista, v -> comprimir(serializador.get()));
    }

    @EventListener
    void alCambiarElCatalogo(CatalogoActualizado evento) {
        cuerpos.invalidateAll();
    }

    private static byte[] comprimir(byte[] plano) {
        var salida = new ByteArrayOutputStream(plano.length / 8 + 64);
        try (var gzip = new GZIPOutputStream(salida)) {
            gzip.write(plano);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return salida.toByteArray();
    }
}
