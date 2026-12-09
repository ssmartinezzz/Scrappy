package ar.scraper.aggregator.normalize;

import java.util.Map;

final class MenajeSubcategoryResolver {

    private static final String VOCABULARIO =
        "bz|Taza y Jarro| dallas , quartier , mini quartier , conico , recto , bialetti , unni , ryo | jarro , jarros , tazas , taza | vajilla , platos , plato ;" +
        "bz|Vajilla y Servicio| unni , ryo , mandala , folk , bon appetit , cuadrado , quartier , mini quartier , conico , recto , dallas | vajilla , platos , plato , bowls , bowl | jarro , jarros ;" +
        "bz|Sartén y Wok| la planchetta , nueva , nuevo , la planchetitta , la plancheta , professional , nouvelle cuisine | planchetta , planchetitta , sarten , bifera , panquequera , wok ||;" +
        "bz|Olla y Cacerola| nueva , nuevo , professional , nouvelle cuisine | olla , ollas , cacerola , cacerolas ||;" +
        "bz|Vaso y Copa| vaso , vasos , copa , copas , copon , copones , copetinero , copetineros , chop , chops , chopp , shot , whisky , juego de vasos , juego de copas , juego vasos , juego copas , jarrito , jarritos ||;" +
        "bz|Taza y Jarro| taza , tazas , jarro , jarros , mug , mugs , tazon , tazones , pocillo , pocillos , juego de tazas , juego de jarros , juego de te , juego de cafe , juego de pocillos ||;" +
        "bz|Jarra y Botella| jarra , jarras , botella , botellas , botellon , decantador , decanter , licorera , sifon , petaca , juego de jarra , juego jarra ||;" +
        "bz|Mate y Accesorios| mate , mates , porta termo , porta termos , porta mate , portatermo , big mate , bolso matero , bombilla , bombillas , yerbera , matero , matera , portamate , despolvillador , despolvilladores , set matero , juego de mate , juego matero , sorbetes , sorbete ||;" +
        "bz|Cubiertos| cubiertos , cubierto , tenedor , tenedores , cuchara , cucharas , cucharita , cucharitas , portacubiertos , juego de cubiertos , juego de cubierto , juego cubiertos , juego de cuchara ||;" +
        "bz|Cuchillo| cuchillo , cuchillos , cuchilla , cuchillas , afilador , afiladores , chaira , chairas , juego de cuchillos , juego cuchillos , machete , taco de cuchillos ||;" +
        "bz|Sartén y Wok| sarten , sartenes , wok , woks , planchetta , plancheta , planchetita , planchetitta , bifera , biferita , panquequera , crepera , paellera , provoletera , grill , juego de sartenes , juego sartenes , plancha  ||;" +
        "bz|Olla y Cacerola| olla , ollas , cacerola , cacerolas , bateria , baterias , cazuela , cazuelas , olla a presion , juego de ollas , juego de cacerolas , juego ollas  ||;" +
        "bz|Molde y Asadera| molde , moldes , asadera , asaderas , pizzera , pizzeras , budinera , budinero , flanera , flaneras , tartera , tarteras , tortera , tartaletas , tarteletas , juego de moldes , juego moldes , bandeja , bandejas ||;" +
        "bz|Vajilla y Servicio| plato , platos , vajilla , vajillas , individual , individuales , bowl , bowls , fuente , fuentes , ensaladera , juego de vajilla , juego de vajillas , juego de platos , juego vajilla , juego de bowls , juego de fuentes , juego de plato , panera , paneras , frutera , frutero , juego de cena , cena ||;" +
        "bz|Contenedor y Frasco| contenedor , contenedores , frasco , frascos , canister , canisters , tupper , tapers , taper , tuppers , recipiente , recipientes , hermetico , lunchera , pote , envases , azucarera , salero , pimentero , aceitero , especiero , juego de contenedores , juego de frascos ||;" +
        "bz|Utensilio de Cocina| espatula , espatulas , cucharon , cucharones , batidor , rallador , ralladores , colador , coladores , escurridor , escurridores , pinza , pinzas , pelador , peladores , mandolina , molinillo , molinillos , espumadera , abrelatas , abrelata , sacacorcho , descarozador , picador , prensa , cortador , cortadores , pincel , pinceles , utensilio , utensilios , utensillos , utensillo , rodillo , embudo , tabla , tablas , mortero , pelapapas , pela , embutidora , servilletero , soplete , termometro , centrifugador , rociador , dispenser , cernidor , decorador , manga , ensaladera , juego de utensilios , juego utensilios , portaplato , secaplatos , secaplato , rejilla  ||;" +
        "dc|Vela y Difusor| vela , velas , velon , veloncito , velones , mundo velas , portavela , portavelas , porta vela , porta velas , candelabro , candelabros , difusor , difusores , repuesto difusor , repuesto para difusor , sahumerio , sahumerios , aromatizador , aromatizadores , aromatizante , aromatizantes , aceite , aceites , t light , hornito ||;" +
        "dc|Cuadro y Lámina| cuadro , cuadros , canvas , canva , lamina , laminas , cartel , carteles , mapamundi , letrero , placas , chapa ||;" +
        "dc|Portarretrato y Marco| portarretrato , portarretratos , portaretrato , portaretratos , potrarretratos , marco , marcos , mfotos ||;" +
        "dc|Florero y Jarrón| florero , floreros , jarron , jarrones , vasija , vasijas , maceteros , fanal , fanales , flor , centro de mesa ||;" +
        "dc|Reloj| reloj , relojes , despertador , pendulo ||;" +
        "dc|Adorno Navideño| adorno navideno , adornos navidenos , adorno colgante , adornos colgantes , esfera , esferas , arbol , arboles , guirnalda , guirnaldas , pesebre , bota , punta , puntal , corona , cascanuez , pick , cubrearbol , santa , reno , bombitas , pino , tren , colgante , colgantes , cubre arbol , muneco navideno , globo de nieve ||;" +
        "dc|Adorno Navideño| globo , luces , muneco , calendario , estaca , tumba | nav, navid, santa, arbol, hal25, halloween, pascua, cascanuez, luces, hal2 ||;" +
        "dc|Adorno y Figura| adorno , adornos , figura , figuras , estatua , escultura , decorativa , decorativo , gato , perro , deco , calavera , telarana , biombo , percha , perchero ||;" +
        "tb|Termo| termo , termos , termico , termica , mate termico , mate stanley , mate system , mate mug ||;" +
        "tb|Botella| botella , botellas , botellla , bot , botellon , botellones , nike , salomon , sport bottle ||;" +
        "tb|Bidón y Cantimplora| bidon , bidones , cantimplora , cantimploras ||;" +
        "tb|Vaso y Taza| vaso , vasos , taza , tazas , mug , mugs , jarro , jarros , jarra , jarras , tumbler , copa , tarro , uefa , hudson , sevilma , infantil ||;" +
        "ms|Mesa Infantil| mesa didactica , mesa de juegos , mesa infantil , kit mesa y sillas infantil , mesa de actividades , mesa de estudio infantil , mesa sensory , mesa de arte , mesa chica infantil ||;" +
        "ms|Juego de Comedor| juego de comedor , juego comedor , juego de mesa , juego mesa , juego de cocina , mesa + , mesa sillas , mesa silla , mesa bancos , set mesa , mesa y , mesa y silla , mesa con silla , conjunto de comedor , comedor ||;" +
        "ms|Mesa Ratona| mesa ratona , ratona , mesa de living , mesa centro , mesa baja , mesa de centro , mesa living , multimesa , mesa ratona ||;" +
        "ms|Mesa Auxiliar| mesa auxiliar , mesa de arrime , mesa arrime , mesa recibidora , mesa lateral , mesa de apoyo , mesa de luz , mesa consola , mesa de noche , consola , mesa recibidor ||;" +
        "ms|Mesa Plegable y de Exterior| mesa plegable , mesa bistro , mesa de exterior , mesa exterior , mesa de jardin , mesa de camping , mesa rattan , mesa ratan , mesa de playa , mesa de plastico , mesa polipropileno , mesa camping , mesa outdoors , mesa matera , mesa jardin , mesa waterdog , mesa gardenlife , mesa hdpe , mesa plastico , mesa acero , mesa enrollable ||;" +
        "ms|Mesa de Comedor| mesa comedor , mesa de comedor , mesa redonda , mesa rectangular , mesa cuadrada , mesa extensible , mesa de cocina , mesa nordica , mesa de madera , mesa madera , mesa de hierro , mesa de vidrio , mesa de trabajo , mesa de , mesa , mesa patria , mesa aimaretti , mesa eucalipto , mesa metal , mesa hierro , mesa silcar , mesa tapa , mesa de pino , mesa pino , mesa melamina , mesa de melamina , mesa ovalada , mesa bar , mesa alta , mesa desplegable , mesa desayunador , mesa desayunadora , mesa barra , mesa herencia || tv , rack , escritorio , pizarra , musical , cervecera , inteligente , didactica , juguete , sensory , mini , pop , infantil , matera , camping , manicura , peluqueria , maquillaje , quincho , baja ;" +
        "ms|Mesada| mesada , mesadas ||;" +
        "ct|Cortina de Baño| cortina , cortinas , juego de cortina | bano ||;" +
        "ct|Cortina Roller| cortina , cortinas | roller , sunscreen ||;" +
        "ct|Cortina Roller| roller , cortina roller , cortinas roller , cortina enrollable , cortina blackout roller , cortina sunscreen , cortina de enrollar ||;" +
        "ct|Persiana| persiana , persianas , cortina americana , cortina veneciana , cortina de madera , cortina bambu ||;" +
        "ct|Barral y Accesorio| barral , barrales , barra , barras , riel , rieles , soporte , terminal , terminales , argolla , argollas , varilla , angulo , tope , freno , eje , polea , correa , extensor , pasacinta , grampa , taco , cubre , blister , repuesto , ganchos , gancho , kit riel , armado , cadena , caño ||;" +
        "ct|Cortina de Tela| cortina , cortinas , cort , juego de cortinas , juego cortinas , juego de cortina , 2cort , velo , velos , panel japones , cortina blackout , cortina de tela || metalizada , metalizadas , maquillaje , bandera , vuvuzela , mosquitero;" +
        "cc|Cesto y Tacho| cesto , cestos , tacho , tachos , basurero , basureros , hamper , laundry , cubo , papelero , cesto de , tacho de ||;" +
        "cc|Canasto| canasto , canastos , canasta , canastas , cesta , cestas , organizador canasto , organizador cesto || bomba , valvula ;" +
        "cc|Caja Organizadora| organizadora , organizadoras , org , plastica , plas , plast , pl , rigida , alta , baja , plana , modular , acrilica , promocional , pleg , decorativa , carton , tela , gardenlife , cajas , cajon , cajones , baul , baules , contenedor , contenedores , tapa , bolsa , porta ||;" +
        "cc|Organizador y Carro| organizador , organizadores , carro , carros , carrito , carritos , cajonera , cajoneras , estanteria , mueble , huevera ||;" +
        "sl|| huevito , huevitos , base para auto , base auto , booster , reductor , silla de auto , silla para auto , butaca de seguridad , butaca rodifix , butaca para auto , butaca infantil , butaca para auto , asiento elevador , asiento de auto ||;" +
        "sl|Futón y Sofá Cama| futon , futones , divan , sofa cama , sillon cama , sofa-cama , sillon futon , cama sillon ||;" +
        "sl|Sillón de Exterior| sillon director , sillon aluminio , sillon polipropileno , sillon columpio , sillon rafia , sillon gardenlife , sillon waterdog , sillon coleman , sillon samova , sillon hierro ||;" +
        "sl|Sillón de Exterior| sillon | exterior , plegable , playero , playa , jardin , garden , resina , ratan , plastico , keter , camping , reposera , outdoors , hamaca paraguaya ||;" +
        "sl|Puff| puff , puffs , otomana , otomanas , set 2 otomanas , pouf , puf , pufs , sillon puff , sillon pera , pera ||;" +
        "sl|Butaca y Sillón Individual| butaca , butacas , sitial , sitiales , poltrona , poltronas , berger , sillon poltrona , sillon mecedor , sillon hamaca , sillon relax , sillon butaca , mecedora , silla sillon , sillon individual , sillon fijo , sillon 1 cuerpo , sillon 1 plaza , sillon de amamantar , sillon en caja individual , sillon reclinable , sillon gamer , sillon masajeador , sillon de masaje ||;" +
        "sl|Sillón Esquinero| esquinero , esquineros , rinconero , rinconeros , sillon esquinero , sillon esquina , sillon en l , sillon modular , sillon chaise , sillon rinconero  ||;" +
        "sl|Butaca y Sillón Individual| sillon | 1 cuerpo , 1 plaza , 1c ||;" +
        "sl|Sofá| sillon | 2 cuerpos , 3 cuerpos , 4 cuerpos , 2c , 3c ||;" +
        "sl|Sofá| sofa , sofas , sillon 2 cuerpos , sillon 3 cuerpos , sillon 4 cuerpos , sillon dos cuerpos , sillon tres cuerpos , sillon 2 , sillon 3 , sillon de 2 , sillon de 3 , juego de living , living , sillon chesterfield , sillon patria , sillon valencia , sillon descansar , sillon cuerpos ||;" +
        "cm|Cama Infantil| cama montessori , cama infantil , cucheta , cuchetas , cama marinera , litera , cama casita ||;" +
        "cm|Cama Nido y Box| cama box , cama cajon , cama baul , cama nido , cama con cajones , cama con baulera , cama carro , cama + carro , cama articulada , combo cama articulada ||;" +
        "cm|Sommier y Colchón| sommier y colchon , conjunto sommier , conjunto de sommier , conjunto colchon , combo sommier , sommier colchon , sommier con colchon , conj sommier , sommier , sommiers , set colchon , colchon sommier , colchon , conjunto , bicama ||;" +
        "cm|Base de Sommier| base sommier , base de sommier , base , bases , base unificado , sommier base , base cama ||;" +
        "cm|Cama y Plataforma| cama , camas , plataforma , plataformas , divan cama , divan , cuna ||;" +
        "gr|Canilla de Riego| canilla , canillas , griferia canilla , griferia/canilla | riego , lavar , mariposa , esferica , jardin , 1/2 , 3/4 , lavadero , pileta , exterior ||;" +
        "gr|| set accesorios , set de accesorios , accesorios , accesorio , jabonera , portarrollo , perchero | bano , piazza , sensus ||;" +
        "gr|Repuesto de Grifería| flexible , flexibles , mango , cartucho , vastago , aireador , repuesto , petalo , desagüe , desague , adaptador , extensor , brazo , flor , logos , cuerpo , transferencia , cupla , reparacion , kit reparacion ||;" +
        "gr|Ducha| ducha , duchador , duchas , soporte para duchador , soporte duchador , barra ducha , barra , columna ||;" +
        "gr|Ducha| griferia , grifo , monocomando , monomando , bimando , mezcladora , mezclador , juego , jg.p , jg , jgo , canilla , sensus , calyx , level , viva , praga , mind , mesada , plato , tubo , combo , pack , modulo , set , duc , bacha , mind | ducha , duchador , embutir , duc , tubo ducha ||;" +
        "gr|Bidet| griferia , grifo , monocomando , monomando , bimando , mezcladora , mezclador , juego , jg.p , jg , jgo , canilla , sensus , calyx , level , viva , praga , mind , mesada , plato , tubo , combo , pack , modulo , set , duc , bacha , mind , bide | bidet , bide ||;" +
        "gr|Lavatorio y Bañera| griferia , grifo , monocomando , monomando , bimando , mezcladora , mezclador , juego , jg.p , jg , jgo , canilla , sensus , calyx , level , viva , praga , mind , mesada , plato , tubo , combo , pack , modulo , set , duc , bacha , mind | lavatorio , lavabo , bacha , banera , bano , lavamanos , lav , ban , vanitory , ban ||;" +
        "gr|Lavatorio y Bañera| jg.p ban , jg.p lav ||;" +
        "gr|Cocina| griferia , grifo , monocomando , monomando , bimando , mezcladora , mezclador , juego , jg.p , jg , jgo , canilla , sensus , calyx , level , viva , praga , mind , mesada , plato , tubo , combo , pack , modulo , set , duc , bacha , mind | cocina , mesada , kitchen , pico alto , cuina ||;" +
        "mc|Fibra de Vidrio| maceta , macetas , porta maceta , porta macetas , portamaceta , portamacetas , macetero , maceteros , jardinera , jardineras , base porta maceta , soporte maceta , soporte para maceta , soporte porta maceta , cubre maceta , cubremaceta | fibra de vidrio, fibra vidrio, fiber clay, fiberclay, fibra de arcilla||;" +
        "mc|Fibrocemento| maceta , macetas , porta maceta , porta macetas , portamaceta , portamacetas , macetero , maceteros , jardinera , jardineras , base porta maceta , soporte maceta , soporte para maceta , soporte porta maceta , cubre maceta , cubremaceta | fibrocemento, cemento, hormigon, mgo , fc , magnesio||;" +
        "mc|Cerámica| maceta , macetas , porta maceta , porta macetas , portamaceta , portamacetas , macetero , maceteros , jardinera , jardineras , base porta maceta , soporte maceta , soporte para maceta , soporte porta maceta , cubre maceta , cubremaceta | ceramic, gres , porcelana, dolomita, dolomite, loza||;" +
        "mc|Barro y Terracota| maceta , macetas , porta maceta , porta macetas , portamaceta , portamacetas , macetero , maceteros , jardinera , jardineras , base porta maceta , soporte maceta , soporte para maceta , soporte porta maceta , cubre maceta , cubremaceta | barro, arcilla, terracota, terra cota||;" +
        "mc|Plástico| maceta , macetas , porta maceta , porta macetas , portamaceta , portamacetas , macetero , maceteros , jardinera , jardineras , base porta maceta , soporte maceta , soporte para maceta , soporte porta maceta , cubre maceta , cubremaceta | plastic, polipropileno, polietileno, rotomold, autorreg, autorrieg, pvc, pp , resina, acrilic, soplada||;" +
        "mc|Metal| maceta , macetas , porta maceta , porta macetas , portamaceta , portamacetas , macetero , maceteros , jardinera , jardineras , base porta maceta , soporte maceta , soporte para maceta , soporte porta maceta , cubre maceta , cubremaceta | metal, hierro, acero, chapa, alumin, zinc||;" +
        "mc|Madera| maceta , macetas , porta maceta , porta macetas , portamaceta , portamacetas , macetero , maceteros , jardinera , jardineras , base porta maceta , soporte maceta , soporte para maceta , soporte porta maceta , cubre maceta , cubremaceta | madera, bambu, eucalipto, pino , cajon||;" +
        "mc|Fibra Natural y Ratán| maceta , macetas , porta maceta , porta macetas , portamaceta , portamacetas , macetero , maceteros , jardinera , jardineras , base porta maceta , soporte maceta , soporte para maceta , soporte porta maceta , cubre maceta , cubremaceta | fibra natural, totora, mimbre, rattan, ratan, yute, hierba, canasto, soga, algodon, sisal, palma ||";

    static final LeadingNounRules REGLAS = new LeadingNounRules(VOCABULARIO, Map.of(
        "Bazar", "bz",
        "Decoración", "dc",
        "Termo y Botella", "tb",
        "Mesa", "ms",
        "Cortina", "ct",
        "Caja y Canasto", "cc",
        "Sillón", "sl",
        "Cama", "cm",
        "Grifería", "gr",
        "Maceta", "mc"), "");
}
