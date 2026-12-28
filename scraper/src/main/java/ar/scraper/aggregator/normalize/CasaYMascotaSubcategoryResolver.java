package ar.scraper.aggregator.normalize;

import java.util.Map;

final class CasaYMascotaSubcategoryResolver {

    private static final String VOCABULARIO =
        "to|Bata| bata , batas ||;" +
        "to|Poncho| poncho , ponchos ||;" +
        "to|Toalla de Mano y Rostro| toalla , toallas , toallon , toallita , toallitas | mano , rostro , bidet , cara , facial , toallita , visita ||;" +
        "to|Toalla de Piso y Alfombra de Baño| alfombra | bano ||;" +
        "to|Toalla de Piso y Alfombra de Baño| toalla , toallas , toallon | piso ||;" +
        "to|Toalla de Piso y Alfombra de Baño| pie | bano ||;" +
        "to|Juego de Toallas| juego , jgo , toallas , toallones | toalla,toallon ||;" +
        "to|Toalla de Playa y Microfibra| toalla , toallon , toallones | playa , playero , microfibra , secado rapido , travel , quick dry , arena , sand ||;" +
        "to|Toallón| toallon , toallones ||;" +
        "to|Toalla de Baño| toalla ||;" +
        "lm|Set de Limpieza| limpieza , clean , todo limpio , shoter , damn , juego , onebox , leifheit ||;" +
        "lm|Bolsas| bolsas , bolsa , rollo de bolsas , rollo bolsas ||;" +
        "lm|Mopa y Trapeador| mopa , mopas , trapeador , trapeadores , lampazo , lampazos , fregona , cabezal de mopa , cabezal mopa , repuesto mopa , repuesto de mopa , repuesto para mopa , repuesto funda de mopa , repuesto microfibra para mopa , repuesto fregona , cabezal trapeador , repuesto trapeador , mopa ||;" +
        "lm|Escoba y Cepillo| escoba , escobas , escobillon , escobillones , cepillo , cepillos , plumero , plumeros , recogedor , recogedores , pala , cabezal escoba , cabezal escobillon , cabezal plumero , repuesto plumero , repuesto escoba , repuesto escobillon , repuesto cepillo , cabezal cepillo , sacapelusas , sopapa , destapa , destapacanerias , limpia vidrios ||;" +
        "lm|Esponja y Paño| esponja , esponjas , pano , panos , trapo , trapos , fibra , fibras , estopa , gamuza , gamuzas , repasador , rejilla , rejillas , bayeta , bayetas , lana de acero , virulana , bollito ||;" +
        "lm|Guantes| guante , guantes ||;" +
        "lm|Papel y Descartables| papel , rollo , rollos , panuelos , toallitas , toallas de papel , servilletas , film , bobina , bobinas ||;" +
        "lm|Balde y Secador| balde , baldes , secador , secadores , carro , carros , palangana , escurridor , tender , exprimidor , cubo , canasta , canastas , cesto || inodoro , adhesiva , adhesivo ;" +
        "lm|Limpiador y Desinfectante| repuesto limpiador , repuesto limpia , repuestos limpiavidrios , repuesto limpiavidrios , limpiador , limpiadores , limpiavidrios , limpia , desinfectante , desinfectantes , lavandina , lustramuebles , lustra , desengrasante , detergente , jabon , cera , removedor , quita , suavizante , neutralizador , descalcificador , crema , antihongos , antigrasa , multiuso , sarro , acido , sanitizante , alcohol , lysoform , aerosol ||;" +
        "lm|Aromatizante y Ambiente| canasta adhesiva , canasta liquida , canasta inodoro , repuesto aromatizador , disco , aromatizador , aromatizadores , aromatizante , aromatizantes , difusor , desodorante , perfumina , sahumerio , odorizante , bloque , pastilla , pastillas , inodoro , colgante ||;" +
        "lm|Soporte y Organizador| portaescobilla , portaescobillas , escobero , organizador , mueble , toallero , dispensador , dispensadores , dispenser , soporte , soportes , percha , perchero , porta , portarrollo ||;" +
        "lm|Cabezal y Cabo| cabezal , cabezales , cabo , cabos , vara , varas , mango , mangos , extension , alargue , backing , repuesto quitapelusas , repuesto quita , repuestos quita ||;" +
        "au|Neumático y Rueda| neumatico , neumaticos , cubierta , cubiertas , r12 , r13 , r14 , r15 , r16 , r16c , r17 , r18 , r19 , r20 , r21 , r22 , tuerca , tuercas , llanta , llantas , cadena de nieve , valvula , tapa de valvula ||;" +
        "au|Accesorio de Moto| | moto , motos , motocross , motociclista , motocicleta , cuatri | auto , autos , bici , bicicleta , bicicletas , cubre moto , funda cubre moto , funda para moto , cubre motos ||;" +
        "au|Funda y Cubreasiento| cubre , cubreasiento , cubreasientos , funda , fundas , cubrevolante , cubre volante , cubrevolantes , cubre asiento , cubre asientos , apoyacabeza , apoyabrazo , asiento , volante , alfombra , alfombras , jgo alfombras , juego de alfombras , juego de alfombra , juego de fundas , juego fundas , juego alfombras , cubrecinturon , cubre cinturon , protector , realce , mat , cuellito , almohadon ||;" +
        "au|Soporte de Celular| soporte , soportes , porta celular , portacelular , portaceluar , holder || lumbar;" +
        "au|Inflador y Compresor| inflador , infladores , compresor , compresores , bomba , inflador portatil ||;" +
        "au|Herramienta y Taller| crique , banco , camilla , extractor , rampa , juego de cables , cables , bateria , bidon , pulverizador , gato , llave , herramienta , herramientas , caja de herramientas , cinta eslinga , eslinga , remolque , autoadhesivo ||;" +
        "au|Pulido y Carrocería| autopolish , practicapa , pasta , pulimento , polish , masilla , sellador , primer , barniz , catalizador , lamina , film , abrillantador , pulidor , restaurador , cera ||;" +
        "au|Limpieza y Aromatizante| aromatizante , aromatizantes , perfume , lata , bloque , renovador , limpiador , spray , shampoo , esponja , cepillo , lustra , desengrasante , limpia , liquido , aceite , lubricante , set limpieza , limpieza , de limpieza , kit limpieza , pano , panos , plumero , aerosol , foam ||;" +
        "au|Seguridad y Emergencia| alarma , matafuego , matafuegos , chaleco , linga , kit seguridad , seguridad , baliza , balizas , botiquin , triangulo , triangulos , cadena , tope , cierre , red , tensor , candado , cinta reflectiva , cono , conos , antirrobo , bloqueo , traba , trabavolante , antiasalto , sirena , vehicular , kit vehicular ||;" +
        "au|Electrónica e Iluminación| cargador , cargadores , transmisor , adaptador , toma , display , carpuride , intercomunicador , camara , gps , radio , parlante , bluetooth , mini gps , localizador , rastreador , ventilador , calienta , arrancador , cable , sensor , sensores , pantalla , usb , luces , led , cree , lamparas , barra led , auto estereo , conversor , velocimetro , radar , pava , refrigerador , vaso termico , calentador , kit boton , boton , tablet , base , antena ||;" +
        "au|Organizador y Portaequipaje| bolso , bolsos , baul , baules , porta , portaequipaje , portabicicletas , portabicicleta , portaesquies , organizador , organizadores , parasol , parasoles , cortina , jgo cortina , juego cortina , malla , gancho , ganchos , elasticos , bolsa , cuelga ||;" +
        "es|Perchero| perchero , percheros , percha , colgador ||;" +
        "es|Cubos| cubo , cubos , cubo colgante ||;" +
        "es|Repisa y Estante Flotante| repisa , repisas , estante , estantes , escuadra , escuadras , soporte , soportes ||;" +
        "es|Módulo y Rack| modulo , modulos , modular , rack , gabinete , mueble , vajillero , esquinero , mega , mesa , comoda , cajonera , bajo ||;" +
        "es|Estantería y Biblioteca| estanteria , estanterias , biblioteca , libreria , bibliotecas ||;" +
        "es|Organizador y Carro| organizador , org , carrito , carro , carros ||;" +
        "ab|Set de Baño| | set , juego de bano , jgo , juego bano | flexibles , alfombra , cortina ||;" +
        "ab|Toallero y Perchero| toallero , toalleros , aro toallero , percha , perchas , perchero , percheros , gancho , ganchos , colgador , barral , barra toallero , secamanos ||;" +
        "ab|Jabonera y Dispenser| jabonera , jaboneras , dispenser , dispensador , dosificador , dosificadores , portajabon , porta jabon , dispensers ||;" +
        "ab|Portacepillos y Vaso| portacepillo , portacepillos , porta cepillo , porta cepillos , vaso , vasos , portavaso , portavasos , porta vaso , cosme , cosmetiquero , neceser ||;" +
        "ab|Organizador y Repisa| organizador , organizadores , repisa , repisas , estante , estantes , banquito , cesto , canasto , porta , portarrollo , portarrollos , porta rollo , porta rollos , mueble , rejilla , rack , aro , esquinero , carrito ||;" +
        "ab|Escobilla y Sopapa| escobilla , escobillas , cepillo , cepillos , limpiainodoro , sopapa , destapa , escobillero || pvc , desague , codo ;" +
        "ab|Agarradera y Barra de Seguridad| agarradera , agarraderas , barra , barras , asiento , banco , banqueta , silla , antideslizante , piso ||;" +
        "pa|Kamado y Ahumador| kamado , kamados , ahumador , smoker , timbal , el kamado , sistema de coccion , elevador , ahumadora , campana , pampero , miin , horno kamado ||;" +
        "pa|Kamado y Ahumador| parrilla , parillas | kamado , ahumador ||;" +
        "pa|Fogón y Brasero| fogonero , fogoneros , fogon , fogones , brasero , braseros , fire pit , chulengo , chulenguito ||;" +
        "pa|Combustible y Ahumado| chips , astillas , pastillas , iniciador , carbon , lena , briquetas , pellets ||;" +
        "pa|Parrilla Eléctrica| parrilla , parrillas , asador | electrica , electrico , panini , grill electrica ||;" +
        "pa|Parrilla a Gas| parrilla , parrillas , asador | gas ||;" +
        "pa|Parrilla a Carbón y Leña| parrilla , parrillas , parilla , asador , performer , master touch , original , jumbo , go anywhere , master-touch , go-anywhere , smokey joe , chulenguito , chulengo , parrichetta , la planchetta ||;" +
        "pa|Accesorio de Asado| juego , jgo , set , kit , pala , espatula , tabla , cepillo , prensa , pinza , pinzas , funda , guantes , guante , atizador , smasher , disco , tenedor , soplador , provoletera , brocha , deflector , accesorio , accesorios , soporte , par , pack , combo , cubiertos , cuchillo , cuchara , tijera , delantal , termometro , raspador , garras , rastrillo , estaca , piedra , bandejas , bandeja , patas , porta lenas , contenedor , asado , parrillero , piezas , tablas , herramientas , cuchillos , para parrilla , para asado , para asador , hamburguesa , juegos , tapa , cucharon , pinchos , afilador , bolsa ||;" +
        "ap|Juguete| juguete , juguetes , pelota , pelotas , peluche , frisbee , raton , varita , lanza , muneco , pescado , lick , mecedora , tirador , hueso , palo , soga , mordillo , interactivo , rascador ||;" +
        "ap|Collar| collar , collares ||;" +
        "ap|Correa| correa , correas ||;" +
        "ap|Arnés y Pretal| arnes , pretal , pretales , arneses , petral ||;" +
        "ap|Ropa y Abrigo| chaleco , chalecos , buzo , chaqueta , abrigo , capa , impermeable , pijama , disfraz , remera , sweater , piloto , campera , polar , buso ||;" +
        "ap|Comedero y Bebedero| plato , platos , bebedero , bebederos , comedero , comederos , cuchara , fuente , alfombra , dispenser , dosificador , tazon , antivoracidad , lenta ||;" +
        "ap|Contenedor de Alimento| contenedor , contenedores , conservador , dosificador de alimento ||;" +
        "ap|Transportadora y Mochila| mochila , mochilas , transportadora , transportadoras , bolso , bolsos , jaula , corral , canasto , valija , cabina , cinturon de seguridad ||;" +
        "ap|Higiene y Limpieza| panos , bandeja , bandejas , piedra , piedras , rodillo , peine , limpiador , poruna , cepillo , bolsas , pala , cortaunas , corta unas , shampoo , sanitaria , arena , perfume , toallitas , guante , lampara ||;" +
        "ap|Adiestramiento y Seguridad| bozal , mat , estaca , rastreador , silbato , clicker , placa , chapita , localizador , gps , reflectivo , luz , led , repelente ||;" +
        "cp|Cucha y Casa| cucha , cuchas , casa , casas , casita , iglu , cueva , nido , carpita , tipi , carpa ||;" +
        "cp|Moisés y Catre| moises , catre , catres , cuna , hamaca , sillon , sofa ||;" +
        "cp|Colchoneta y Manta| colchoneta , colchonetas , manta , mantas , mantita , colchon , colchones , almohadon , alfombra , cobertor , cubrecama , frazada , funda ||;" +
        "cp|Cama y Almohadón| cama , camas , cojin , almohada , pet cover , lecho , canasto ||;" +
        "mj|Repuesto y Accesorio| tanza , carretel , boquilla , afilador , bolsa , cuchilla , cadena , espada , filtro , bujia , disco , repuesto , repuestos , cabezal , carrito , aceite , arnes , correa , tubo , manguera , combustible , pantalla , antiparras , guantes , carburador ||;" +
        "mj|Cortadora de Césped| cortadora , cortadoras , cortacesped , cortacespedes , cort cesped , cort , cort.cesped , cort. , corta. , corta , cesped , tractor , robot , minitractor , rider , cortadora de cesped ||;" +
        "mj|Bordeadora y Desmalezadora| bordeadora , bordeadoras , bord , bord. , desmalezadora , desmalezadoras , desmalezador , desbrozadora , motoguadana , guadana , orilladora , maquina , combo , mini , multiherramienta , multifuncion ||;" +
        "mj|Motosierra y Electrosierra| motosierra , motosierras , electrosierra , electrosierras , sierra , chipeadora , ahoyadora , ahoyador , barreno , hachas , hacha ||;" +
        "mj|Soplador y Aspiradora| soplador , sopladora , sopladores , soplaspirador , soploaspirador , sopla , aspiradora , aspiradores , aspirasoplador , barredora ||;" +
        "mj|Cortacerco y Podadora| cortacerco , cortacercos , cortasetos , tijera , tijeras , podadora , podadoras , cortasetos , podadores , poda || hojalatera;" +
        "sa|Repuesto de Depósito| conexion , boya , completo para deposito , completo deposito , automatizador , junta desplazadora , desplaza inodoro , herrajes inodoro , regatones , deposito , mochila , flotante , boton , pulsador , tecla , fuelle , flapper , obturador , palanca , descarga , accionamiento , herraje , desplazador , tapa deposito , tapa para deposito , tapa de deposito ||;" +
        "sa|Asiento y Tapa| asiento , asientos , tapa , sobretapa , aro ||;" +
        "sa|Inodoro y Bidet| abruzzo inodoro , padova inodoro , mingitorio , inodoro , inodoros , bidet , bide ||;" +
        "sa|Lavatorio| lavatorio , lavatorios , columna , pedestal ||;" +
        "sa|Válvula y Cabezal| valvula , valvulas , cabezal , cabezales , volante , cartucho , pico , picos , llave ||;" +
        "cm|Linterna| reflector linterna , linterna , linternas , farol , faroles , antorcha , lampara , luz ||;" +
        "cm|Colchón y Colchoneta| catre , colchon , colchones , colchoneta , colchonetas , aislante , inflador ||;" +
        "cm|Cocina de Camping| soplete , biocalentador , marmita , marmitas , ollas , utensilio , cubierto , quemador , anafe , cocina , hornalla , calentador , cartucho , garrafa , mechero , pava , olla , parrilla ||;" +
        "cm|Hamaca| hamaca , hamacas ||;" +
        "cm|Pesca| cebo , senuelos , de senuelos , red copo , accesorios de pesca , accesorios pesca , de pesca , caja organizadora de pesca , funda para cana , soporte vertical para canas , balde plegable pesca , carrete , completo de combinacion de carrete , reel , cana , wader , senuelo , anzuelo , pesca , sonda ||;" +
        "cm|Herramienta| estacas , cuerdas , mosqueton , mosquetones , cortaplumas , navaja , multiherramienta , multi , machete , pala , hacha , pinza , soga , cuchillo ||;" +
        "am|Gato| | gato , gatos , cat , cats , kitten , kiten , kittens , gatito , gatitos , felino , felinos , katze , whiskas , cat chow , vitalcat , sheba , felix , fancy feast , gati , fit 32 , feline , sterilised , indoor , persian , longhair , hairball | perro , perros , dog , dogs ||;" +
        "am|Perro| | perro , perros , dog , dogs , canino , cachorro , cachorros , puppy , caniche , pedigree , dog chow , ricocan , dogui , pointer , cocker , labrador , bulldog , golden , yorkshire , shih tzu , pug , razas , raza , mini , medium , maxi , giant , pastor , chihuahua , schnauzer , golocan , dachshund , ovejero , mediano , large , small bread , adult small | gato , gatos , cat , cats , kitten , kiten , gatito , felino , katze ||";

    static final LeadingNounRules REGLAS = new LeadingNounRules(VOCABULARIO, Map.ofEntries(
        Map.entry("Toalla", "to"),
        Map.entry("Artículo de Limpieza", "lm"),
        Map.entry("Accesorio de Auto", "au"),
        Map.entry("Estantería", "es"),
        Map.entry("Accesorio de Baño", "ab"),
        Map.entry("Parrilla", "pa"),
        Map.entry("Accesorio para Mascota", "ap"),
        Map.entry("Cama para Mascota", "cp"),
        Map.entry("Máquina de Jardín", "mj"),
        Map.entry("Alimento para Mascota", "am"),
        Map.entry("Sanitario", "sa"),
        Map.entry("Artículo de Camping", "cm")), "");
}
