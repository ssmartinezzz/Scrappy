package ar.scraper.tipoproducto;

import org.apache.commons.lang3.StringUtils;

public record TipoProducto(String categoria, String marca, String modelo, String clave, String etiqueta) {

    public TipoProducto {
        categoria = StringUtils.trimToNull(categoria);
        marca = StringUtils.trimToNull(marca);
        modelo = StringUtils.trimToNull(modelo);
        clave = StringUtils.trimToNull(clave);
        etiqueta = StringUtils.trimToNull(etiqueta);
        if (categoria == null || clave == null || etiqueta == null) {
            throw new IllegalArgumentException("categoria, clave y etiqueta son obligatorias");
        }
    }

    public String identidad() {
        return categoria + "/" + clave;
    }
}
