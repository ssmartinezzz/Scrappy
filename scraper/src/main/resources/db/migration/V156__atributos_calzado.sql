CREATE TABLE uso_calzado (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_uso_calzado_nombre_domain
        CHECK (nombre IN ('Running', 'Entrenamiento', 'Skate', 'Urbana', 'Trekking', 'Sneaker'))
);
INSERT INTO uso_calzado (nombre) VALUES ('Running'), ('Entrenamiento'), ('Skate'), ('Urbana'), ('Trekking'), ('Sneaker');

CREATE TABLE modelo_calzado (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE
);
INSERT INTO modelo_calzado (nombre) VALUES ('ultraboost'), ('adizero'), ('solarboost'), ('duramo'), ('pegasus'), ('vomero'), ('air zoom'), ('free run'), ('air max'), ('gel-kayano'), ('gel-nimbus'), ('gel-cumulus'), ('gel-pulse'), ('glycerin'), ('beast'), ('ghost'), ('adrenaline'), ('levitate'), ('triumph'), ('endorphin'), ('kinvara'), ('ride'), ('clifton'), ('bondi'), ('speedgoat'), ('hoka mach'), ('mach 4'), ('mach 5'), ('mach 6'), ('fresh foam'), ('1080'), ('1080v'), ('990'), ('880'), ('860'), ('wave rider'), ('wave inspire'), ('wave horizon'), ('speedcross'), ('sense'), ('x-ultra'), ('skyrocket'), ('flyer lite'), ('adistar'), ('strong pace'), ('runfalcon'), ('revolution'), ('run defy'), ('cloudrunner'), ('cloudmonster'), ('cloudsurfer'), ('cloudflyer'), ('cloudswift'), ('lightblaze'), ('galaxy'), ('response'), ('downshifter'), ('quest'), ('journey run'), ('ultrarun'), ('aero glide'), ('ultra flow'), ('alphaglide'), ('supernova'), ('nitro'), ('go run'), ('max cushioning'), ('wind 5'), ('wind iv'), ('tensaur run'), ('winflo'), ('gel-'), ('novablast'), ('metcon'), ('free metcon'), ('superrep'), ('adipower'), ('powerlift'), ('nano'), ('legacy lifter'), ('scend pro'), ('squat'), ('dropset'), ('mc trainer'), ('flex control'), ('disperse'), ('old skool'), ('sk8-hi'), ('era vans'), ('authentic vans'), ('pure dc'), ('dc court'), ('etnies'), ('emerica'), ('half cab'), ('full cab'), ('sb blazer'), ('sb zoom blazer'), ('dc shoes'), ('vans'), ('manteca'), ('court graffik'), ('pensford'), ('knu skool'), ('air force 1'), ('af1'), ('air force one'), ('stan smith'), ('superstar'), ('campus'), ('gazelle'), ('samba'), ('forum'), ('nmd'), ('continental'), ('ozweego'), ('chuck taylor'), ('all star'), ('converse'), ('suede puma'), ('basket puma'), ('cali puma'), ('rs-x'), ('classic leather'), ('aztrek'), ('cortez'), ('waffle'), ('blazer mid'), ('blazer low'), ('grand court'), ('gc alpha'), ('alpha sk8'), ('caven'), ('suede'), ('carina'), ('rebound'), ('court vision'), ('vl court'), ('court classic'), ('karmen'), ('ca pro'), ('club c'), ('segovia'), ('acd classic'), ('handball spezial'), ('renno'), ('break start'), ('advantage'), ('breaknet'), ('run 70s'), ('technochaos'), ('killshot'), ('initiator'), ('storm 96'), ('club ii'), ('shuffle'), ('court lally'), ('r78'), ('rickie'), ('ca match'), ('bb 4000'), ('disruptor'), ('court 80'), ('court 90'), ('uproot'), ('nova low'), ('john foos'), ('skechers uno'), ('bobs'), ('smash'), ('mayze'), ('palermo'), ('speedcat'), ('court royale'), ('park lifestyle'), ('hoops'), ('lacoste'), ('terrex'), ('x ultra'), ('anylander'), ('skychaser'), ('columbia'), ('merrell'), ('outdoor'), ('jordan 1'), ('jordan 4'), ('jordan 11'), ('jordan 3'), ('jordan 6'), ('jordan 5'), ('air jordan'), ('travis scott'), ('off-white'), ('fragment'), ('union la'), ('chicago'), ('bred'), ('university blue'), ('royal'), ('yeezy'), ('boost 350'), ('boost 700'), ('foam runner'), ('dunk low'), ('dunk high'), ('sb dunk'), ('panda dunk'), ('air max 1'), ('air max 90'), ('air max 95'), ('air max 97'), ('new balance 550'), ('new balance 990'), ('new balance 2002'), ('new balance 574'), ('new balance 327');

CREATE TABLE producto_attr_calzado (
    url            text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    uso_id         smallint REFERENCES uso_calzado(id),
    modelo_id      smallint REFERENCES modelo_calzado(id),
    actualizado_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_producto_attr_calzado_uso ON producto_attr_calzado (uso_id);
CREATE INDEX idx_producto_attr_calzado_modelo ON producto_attr_calzado (modelo_id);
