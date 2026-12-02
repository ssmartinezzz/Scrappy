package ar.scraper.pcs;

import ar.scraper.model.Product;

import java.util.List;

public interface CriterioDeSeleccion {

    Product elegir(List<Product> candidatos, ContextoDeArmado contexto);
}
