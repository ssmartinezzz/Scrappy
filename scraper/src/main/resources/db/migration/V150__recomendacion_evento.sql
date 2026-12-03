CREATE TABLE recomendacion_evento (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id   UUID        NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
    producto_url TEXT        NOT NULL,
    tipo         TEXT        NOT NULL CHECK (tipo IN ('impresion', 'detalle', 'ver', 'favorito', 'like', 'dislike')),
    dwell_ms     INTEGER     CHECK (dwell_ms >= 0),
    posicion     INTEGER     CHECK (posicion >= 0),
    ocurrido_en  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_recomendacion_evento_usuario ON recomendacion_evento (usuario_id, ocurrido_en DESC);
