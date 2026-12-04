CREATE TABLE producto_attr_colchon (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    ancho_cm       integer,
    largo_cm       integer,
    alto_cm        integer,
    actualizado_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_colchon_ancho_positivo CHECK (ancho_cm IS NULL OR ancho_cm > 0),
    CONSTRAINT chk_producto_attr_colchon_largo_positivo CHECK (largo_cm IS NULL OR largo_cm > 0),
    CONSTRAINT chk_producto_attr_colchon_alto_positivo CHECK (alto_cm IS NULL OR alto_cm > 0)
);

CREATE TABLE producto_attr_pintura (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    litros         numeric(7,3),
    actualizado_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_pintura_litros_positivos CHECK (litros IS NULL OR litros > 0)
);

CREATE TABLE producto_attr_iluminacion (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    watts          numeric(7,2),
    actualizado_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_iluminacion_watts_positivos CHECK (watts IS NULL OR watts > 0)
);
