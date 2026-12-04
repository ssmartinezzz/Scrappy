ALTER TABLE socket DROP CONSTRAINT chk_socket_nombre_domain;
ALTER TABLE socket ADD CONSTRAINT chk_socket_nombre_domain
    CHECK (nombre IN ('AM3', 'AM4', 'AM5', 'LGA1151', 'LGA1200', 'LGA1700', 'LGA1851', 'LGA2011-3'));
INSERT INTO socket (nombre) VALUES ('AM3'), ('LGA1151'), ('LGA1200'), ('LGA2011-3');

ALTER TABLE ddr DROP CONSTRAINT chk_ddr_nombre_domain;
ALTER TABLE ddr ADD CONSTRAINT chk_ddr_nombre_domain
    CHECK (nombre IN ('DDR2', 'DDR3', 'DDR4', 'DDR5'));
INSERT INTO ddr (nombre) VALUES ('DDR2');

CREATE TABLE clase_disipador (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_clase_disipador_nombre_domain
        CHECK (nombre IN ('DOBLE_TORRE', 'TORRE'))
);
INSERT INTO clase_disipador (nombre) VALUES ('DOBLE_TORRE'), ('TORRE');

CREATE TABLE producto_attr_cpu (
    url                text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    socket_id          smallint REFERENCES socket(id),
    gama_id            smallint REFERENCES gama(id),
    marca_chip_id      smallint REFERENCES marca_chip(id),
    generacion         smallint,
    nivel              smallint,
    modelo             text,
    rendimiento        integer,
    rendimiento_gaming integer,
    actualizado_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_cpu_positivos CHECK (
        (generacion IS NULL OR generacion > 0)
        AND (nivel IS NULL OR nivel > 0)
        AND (rendimiento IS NULL OR rendimiento > 0)
        AND (rendimiento_gaming IS NULL OR rendimiento_gaming > 0)
        AND (modelo IS NULL OR length(btrim(modelo)) > 0)
    )
);

CREATE TABLE producto_attr_motherboard (
    url             text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    socket_id       smallint REFERENCES socket(id),
    ddr_id          smallint REFERENCES ddr(id),
    form_factor_id  smallint REFERENCES form_factor(id),
    marca_chip_id   smallint REFERENCES marca_chip(id),
    chipset_tier_id smallint REFERENCES chipset_tier(id),
    wifi            boolean NOT NULL,
    anio_chipset    smallint,
    actualizado_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_motherboard_positivos CHECK (anio_chipset IS NULL OR anio_chipset > 0)
);

CREATE TABLE producto_attr_ram (
    url             text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    ddr_id          smallint REFERENCES ddr(id),
    capacidad_gb    integer,
    tipo_memoria_id smallint REFERENCES tipo_memoria(id),
    velocidad_mhz   integer,
    modulos         smallint,
    latencia_cl     smallint,
    actualizado_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_ram_positivos CHECK (
        (capacidad_gb IS NULL OR capacidad_gb > 0)
        AND (velocidad_mhz IS NULL OR velocidad_mhz > 0)
        AND (modulos IS NULL OR modulos > 0)
        AND (latencia_cl IS NULL OR latencia_cl > 0)
    )
);

CREATE TABLE producto_attr_gpu (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    marca_chip_id  smallint REFERENCES marca_chip(id),
    gama_id        smallint REFERENCES gama(id),
    generacion     smallint,
    capacidad_gb   integer,
    nivel          smallint,
    modelo         text,
    rendimiento    integer,
    actualizado_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_gpu_positivos CHECK (
        (generacion IS NULL OR generacion > 0)
        AND (capacidad_gb IS NULL OR capacidad_gb > 0)
        AND (nivel IS NULL OR nivel > 0)
        AND (rendimiento IS NULL OR rendimiento > 0)
        AND (modelo IS NULL OR length(btrim(modelo)) > 0)
    )
);

CREATE TABLE producto_attr_fuente (
    url              text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    watts            integer,
    certificacion_id smallint REFERENCES certificacion(id),
    actualizado_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_fuente_positivos CHECK (watts IS NULL OR watts > 0)
);

CREATE TABLE producto_attr_gabinete (
    url                 text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    form_factor_id      smallint REFERENCES form_factor(id),
    tamanio_gabinete_id smallint REFERENCES tamanio_gabinete(id),
    actualizado_at      timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE producto_attr_cooler (
    url                text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    tipo_cooler_id     smallint REFERENCES tipo_cooler(id),
    radiador_mm        integer,
    clase_disipador_id smallint REFERENCES clase_disipador(id),
    heatpipes          smallint,
    actualizado_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_cooler_positivos CHECK (
        (radiador_mm IS NULL OR radiador_mm > 0)
        AND (heatpipes IS NULL OR heatpipes > 0)
    )
);

CREATE TABLE producto_attr_cooler_socket (
    url       text NOT NULL REFERENCES producto_attr_cooler(url) ON DELETE CASCADE,
    socket_id smallint NOT NULL REFERENCES socket(id),
    PRIMARY KEY (url, socket_id)
);

CREATE TABLE producto_attr_almacenamiento (
    url                    text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    capacidad_gb           integer,
    tipo_almacenamiento_id smallint REFERENCES tipo_almacenamiento(id),
    actualizado_at         timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_almacenamiento_positivos CHECK (capacidad_gb IS NULL OR capacidad_gb > 0)
);

CREATE TABLE producto_attr_minipc (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    gama_id        smallint REFERENCES gama(id),
    marca_chip_id  smallint REFERENCES marca_chip(id),
    nivel          smallint,
    capacidad_gb   integer,
    actualizado_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_producto_attr_minipc_positivos CHECK (
        (nivel IS NULL OR nivel > 0)
        AND (capacidad_gb IS NULL OR capacidad_gb > 0)
    )
);

DROP TABLE producto_tech_specs;
