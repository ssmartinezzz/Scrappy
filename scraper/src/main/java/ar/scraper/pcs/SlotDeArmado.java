package ar.scraper.pcs;

import ar.scraper.pcs.reglas.ReglaCompatibilidad;

import java.util.List;

public record SlotDeArmado(String nombre, String categoria, List<ReglaCompatibilidad> reglas,
        CriterioDeSeleccion criterio) {
}
