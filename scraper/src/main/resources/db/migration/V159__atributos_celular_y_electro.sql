CREATE TABLE producto_attr_celular (
    url               text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    almacenamiento_gb integer,
    ram_gb            integer,
    pulgadas          numeric(5,2),
    actualizado_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_celular_almacenamiento_positivo CHECK (almacenamiento_gb IS NULL OR almacenamiento_gb > 0),
    CONSTRAINT chk_producto_attr_celular_ram_positiva CHECK (ram_gb IS NULL OR ram_gb > 0),
    CONSTRAINT chk_producto_attr_celular_pulgadas_positivas CHECK (pulgadas IS NULL OR pulgadas > 0)
);

CREATE TABLE producto_attr_televisor (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    pulgadas       numeric(5,2),
    actualizado_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_televisor_pulgadas_positivas CHECK (pulgadas IS NULL OR pulgadas > 0)
);

CREATE TABLE producto_attr_heladera (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    litros         integer,
    actualizado_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_heladera_litros_positivos CHECK (litros IS NULL OR litros > 0)
);

CREATE TABLE producto_attr_lavarropas (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    carga_kg       numeric(5,2),
    actualizado_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_lavarropas_carga_positiva CHECK (carga_kg IS NULL OR carga_kg > 0)
);

CREATE TABLE producto_attr_electro (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    watts          integer,
    litros         numeric(7,3),
    actualizado_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_electro_watts_positivos CHECK (watts IS NULL OR watts > 0),
    CONSTRAINT chk_producto_attr_electro_litros_positivos CHECK (litros IS NULL OR litros > 0)
);
