package ar.scraper.mercado;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MercadoPort {

    Optional<LocalDate> primeraFechaDePrecios();

    Optional<LocalDate> ultimaFechaDePrecios();

    List<GrupoMovimiento> movimiento(LocalDate hoy, int dias);

    List<GrupoSemana> semanas(LocalDate hoy);

    List<ActivosDeRubro> activosPorRubro();

    List<Rango> rangos();

    List<GrupoDescuento> descuentos();

    Optional<PrecioDeCategoria> precioDeCategoria(String categoria, double precio);
}
