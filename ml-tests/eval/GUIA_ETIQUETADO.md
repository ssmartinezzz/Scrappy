# Guía de etiquetado de categorías

Se etiqueta **qué es el producto**, con una categoría de la tabla `categoria`. No se etiqueta qué haría el clasificador.

## Reglas

1. **Manda el objeto que se vende**, no la palabra que aparece. "Funda para Notebook" no es `Notebook`; "Olla para cocina" no es `Cocina`.
2. **La ruta del sitio es una pista, no la respuesta.** Si contradice al nombre, gana el nombre.
3. **La más específica que sea segura.** Si el nombre no alcanza para la específica, va la general y la específica como alternativa.
4. **`alternativas`** lleva sólo categorías que una persona razonable aceptaría como correctas para ese producto. No es un lugar para dudas: máximo dos, y vacío en la mayoría.
5. **`Otros`** es una etiqueta válida: el objeto se entiende y ninguna categoría le sirve.
6. **`null`** cuando no se puede saber qué es el producto ni con la ruta. Sale de la métrica.
7. **Combos:** el objeto principal. Mother + procesador es `Combo de Actualización`.

## Fronteras

| Entre | Criterio |
|---|---|
| `Zapatilla` y sus variantes | Running, Trekking, Skate y Entrenamiento sólo si el nombre, el modelo o la ruta lo dicen. Modelo de calle conocido: `Zapatilla Urbana`. Modelo coleccionable o retro (Air Max, Jordan, Dunk): `Sneaker`, alternativa `Zapatilla Urbana`. En los dos casos `Zapatilla` también vale si el nombre no dice el tipo. Sin señal: `Zapatilla` |
| `Ojotas` / `Sandalia` | Slide, ojota y clog: `Ojotas`. Sandalia de vestir o con tiras: `Sandalia`. Si dice "sandalia" en una marca deportiva, valen las dos |
| `Campera` / `Puffer` / `Piloto` / `Camisaco` | La específica sólo si el nombre la dice; `Campera` como alternativa |
| `Pantalón` / `Jogging` / `Baggy` / `Jean` | Denim: `Jean`. Jogger o friza: `Jogging`. `Baggy` si el nombre lo dice, con el tipo de prenda como alternativa. Wide leg, barrel, balloon y carpintero: valen las dos |
| `Top` / `Top Deportivo` / `Corpino` | De entrenamiento: `Top Deportivo`. De moda: `Top`. "Top seamless" sin más señal: valen las dos. Ropa interior: `Corpino` |
| `Remera` / `Casaca` / `Musculosa` | Camiseta de equipo o selección: `Casaca`. Sin mangas: `Musculosa`, también si dice "muscle tee" |
| `Conjunto` / `Traje Deportivo` | Dos o más prendas vendidas juntas: `Conjunto`. Tracksuit: valen las dos |
| `Celular` / `Accesorio de Celular` | Funda, vidrio, cargador, power bank, soporte: accesorio |
| `Cable` / `Networking` | Cable de red: valen las dos |
| `Accesorio Gaming` / `Joystick` / `Consola` | Control: `Joystick`. Equipo: `Consola`. El resto: `Accesorio Gaming` |
| `Cocina` / `Horno` / `Cocina y Horno`, `Campana` / `Extractor` / `Campana y Extractor` | Va la específica; la combinada como alternativa |
| `Iluminación` y específicas | Va la específica (`Lamparita`, `Reflector`, `Lámpara y Aplique`, `Iluminación de Exterior`, `Tira LED y Accesorio de Iluminación`) |
| `Mueble` y específicas | Va la específica (`Mesa`, `Placard`, `Rack de TV`…); `Mueble` sólo si ninguna le sirve |
| `Organización` / `Caja y Canasto` | Caja, canasto, cesto: `Caja y Canasto`. Escritorio, cajón, escurridor: `Organización`. Organizador genérico: valen las dos |
| `Equipamiento Deportivo` / `Accesorio Deportivo` / `Accesorio de Fitness` | Material de juego de un deporte: `Equipamiento Deportivo`. Lo que se lleva puesto (canillera, tobillera): `Accesorio Deportivo`. Gimnasio, yoga, bandas: `Accesorio de Fitness` |
| `Cuidado Personal` / `Higiene Personal` / `Salud` | Aparato eléctrico de belleza: `Cuidado Personal`. Jabón, bucal, papel: `Higiene Personal`. Masajeador, tensiómetro, barbijo: `Salud` |
| `Suplemento` y específicas | Va la específica; `Suplemento` si ninguna le sirve |
| `Pequeño Electrodoméstico` y específicas | Va la específica (`Cafetera`, `Licuadora y Procesadora`…) |
| `Juguete` y específicas | `LEGO`, `TCG`, `Juego de Mesa`, `Rompecabezas`, `Peluche`, `Figura Coleccionable` si corresponde; juego de construcción de otra marca: `Juguete` |

## Decisiones de producto

Convenciones ya tomadas en el catálogo. Mandan sobre las fronteras de arriba.

| Producto | Categoría |
|---|---|
| Funko | `Juguete` (alternativa `Figura Coleccionable`) |
| Funda, bolso o morral de notebook | `Mochila` |
| Tapacanto, felpas y topes de mueble | `Herraje` |
| Repuesto de un aparato (cuchilla, filtro) | `Repuesto de Electrodoméstico` |
| Cable USB o Lightning | `Cable` (alternativa `Accesorio de Celular`) |
| Glutamina, electrolitos | `Suplemento` |
| Omega 3 | `Suplemento` (alternativa `Vitaminas`) |
| Álbum de fotos | `Librería` |
| Bebida lista para tomar (lata o botella) | `Bebida`, con `Bebidas Proteicas` como sub de las proteicas; el polvo sigue en suplementos |
| Jabón de tocador | `Higiene Personal` (alternativa `Cuidado de la Piel`) |
| Camiseta de club o selección | `Casaca` |
| Caja o canasto | `Caja y Canasto`, no `Organización` |
| Patineta o skate | `Patineta y Skate`; hoverboard eléctrico en `Monopatín`, skate de dedo en `Juguete` |
| Pin, réplica u otro coleccionable que no es figura | `Otros` (alternativa `Figura Coleccionable`) |
| Mate, bombilla, yerbera, matera, bolso matero | `Mate`; almohadón matero en `Almohadón`, termo en `Termo y Botella` |
| Valija de viaje | `Valija`; la de juguete, en `Juguete` |
| Casco de moto, bici o nieve | `Casco`; el de obra en `Protección Personal`, el de rugby o boxeo en `Accesorio Deportivo` |
| Dock, hub USB, adaptador multipuerto | `Dock y Hub`; dock de disco en `Almacenamiento`, de consola en `Accesorio Gaming`, hub domótico en `Networking` |
| Combo de suplementos | El producto principal (proteína + creatina: `Proteína`); si no dice qué trae, `Suplemento` |
| Apoyapiés | `Otros` |
| Sommier con colchón | `Colchón` o `Cama` |
| Shaker | `Termo y Botella` |
| Correa para Apple Watch, funda para MacBook | `Accesorio Apple`, también vale la categoría genérica |
| Placa, azulejo o mosaico autoadhesivo | `Revestimiento` o `Placa Decorativa` |
