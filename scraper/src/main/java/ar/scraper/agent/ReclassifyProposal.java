package ar.scraper.agent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ReclassifyProposal(
        String url,
        String nombreProducto,
        String categoriaActual,
        String categoriaPropuesta,
        String subCategoriaPropuesta,
        String marcaPropuesta,
        String generoPropuesto
) {}
