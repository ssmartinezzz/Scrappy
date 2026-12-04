CREATE TABLE concentracion_perfume (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_concentracion_perfume_nombre_domain
        CHECK (nombre IN ('Extracto', 'Eau de Parfum', 'Eau de Toilette', 'Colonia', 'Body Splash'))
);
INSERT INTO concentracion_perfume (nombre) VALUES
    ('Extracto'), ('Eau de Parfum'), ('Eau de Toilette'), ('Colonia'), ('Body Splash');

CREATE TABLE producto_attr_perfume (
    url              text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    volumen_ml       integer,
    concentracion_id smallint REFERENCES concentracion_perfume(id),
    actualizado_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_perfume_volumen_positivo CHECK (volumen_ml IS NULL OR volumen_ml > 0)
);

CREATE INDEX idx_producto_attr_perfume_concentracion ON producto_attr_perfume (concentracion_id);

CREATE TABLE producto_attr_desodorante (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    volumen_ml     integer,
    actualizado_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_desodorante_volumen_positivo CHECK (volumen_ml IS NULL OR volumen_ml > 0)
);
