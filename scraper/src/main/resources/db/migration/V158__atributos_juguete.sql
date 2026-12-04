CREATE TABLE franquicia_juguete (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE
);
INSERT INTO franquicia_juguete (nombre) VALUES ('Pokémon'), ('Dragon Ball'), ('Magic: The Gathering'), ('Lorcana'), ('Yu-Gi-Oh!'), ('One Piece'), ('Digimon'), ('Marvel'), ('DC Comics'), ('Star Wars'), ('Disney'), ('Super Mario'), ('Zelda'), ('Kirby'), ('Animal Crossing'), ('Splatoon'), ('Pikmin'), ('Sonic'), ('Sanrio'), ('Paw Patrol'), ('Peppa Pig'), ('Bluey'), ('Harry Potter'), ('Minecraft'), ('Fortnite'), ('Jurassic World'), ('Transformers'), ('Tortugas Ninja'), ('Stranger Things'), ('Five Nights at Freddy''s'), ('El Señor de los Anillos'), ('Naruto'), ('Demon Slayer'), ('Jujutsu Kaisen'), ('Godzilla'), ('Los Simpson'), ('Power Rangers'), ('Final Fantasy'), ('Kingdom Hearts');

CREATE TABLE producto_attr_juguete (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    franquicia_id  smallint REFERENCES franquicia_juguete(id),
    actualizado_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_producto_attr_juguete_franquicia ON producto_attr_juguete (franquicia_id);
