CREATE TABLE suplemento_subtipo (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_suplemento_subtipo_nombre_domain
        CHECK (nombre IN ('Proteína en Polvo', 'Barra Proteica', 'Pancake / Waffle', 'Snack Proteico', 'Creatina', 'BCAA', 'Pre-Workout', 'Gainer', 'Colágeno', 'Quemador', 'Vitamina C', 'Multivitamínico', 'Vitamina D', 'Omega 3', 'Complejo B', 'Zinc', 'Magnesio', 'Mayonesa', 'Ketchup / Salsa', 'Mostaza', 'Maple / Sirope', 'Mermelada / Dulce', 'Miel / Endulzante', 'Postre Proteico', 'Bebida Proteica', 'Infusiones', 'Pasta de Maní', 'Avena / Harina', 'Granola / Cereal', 'Galletas / Tostadas', 'Fideos / Arroz', 'Snack Salado', 'Frutos Secos'))
);
INSERT INTO suplemento_subtipo (nombre) VALUES ('Proteína en Polvo'), ('Barra Proteica'), ('Pancake / Waffle'), ('Snack Proteico'), ('Creatina'), ('BCAA'), ('Pre-Workout'), ('Gainer'), ('Colágeno'), ('Quemador'), ('Vitamina C'), ('Multivitamínico'), ('Vitamina D'), ('Omega 3'), ('Complejo B'), ('Zinc'), ('Magnesio'), ('Mayonesa'), ('Ketchup / Salsa'), ('Mostaza'), ('Maple / Sirope'), ('Mermelada / Dulce'), ('Miel / Endulzante'), ('Postre Proteico'), ('Bebida Proteica'), ('Infusiones'), ('Pasta de Maní'), ('Avena / Harina'), ('Granola / Cereal'), ('Galletas / Tostadas'), ('Fideos / Arroz'), ('Snack Salado'), ('Frutos Secos');

CREATE TABLE producto_attr_suplemento (
    url             text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    subtipo_id      smallint REFERENCES suplemento_subtipo(id),
    tamanio_familia text,
    tamanio_valor   double precision,
    actualizado_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_suplemento_familia
        CHECK (tamanio_familia IS NULL OR tamanio_familia IN ('MASA', 'VOLUMEN', 'CONTEO')),
    CONSTRAINT chk_producto_attr_suplemento_tamanio_par
        CHECK ((tamanio_familia IS NULL) = (tamanio_valor IS NULL)),
    CONSTRAINT chk_producto_attr_suplemento_valor_positivo
        CHECK (tamanio_valor IS NULL OR tamanio_valor > 0)
);

CREATE INDEX idx_producto_attr_suplemento_subtipo ON producto_attr_suplemento (subtipo_id);
