package ar.scraper.ml;

import ar.scraper.catalog.HistorialEntry;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

final class HistorialDensificador {

    private HistorialDensificador() {}

    static List<HistorialEntry> densificar(List<HistorialEntry> cambios, LocalDate hoy, int dias) {
        var out = new ArrayList<HistorialEntry>(dias);
        int i = 0;
        HistorialEntry vigente = null;
        for (LocalDate dia = hoy.minusDays(dias - 1L); !dia.isAfter(hoy); dia = dia.plusDays(1)) {
            String iso = dia.toString();
            while (i < cambios.size() && cambios.get(i).fecha().compareTo(iso) <= 0) {
                vigente = cambios.get(i++);
            }
            if (vigente != null) out.add(new HistorialEntry(iso, vigente.precio()));
        }
        return out;
    }
}
