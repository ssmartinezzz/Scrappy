package ar.scraper.aggregator.normalize;

import java.util.Map;

final class ConstruccionSubcategoryResolver {

    private static final String VOCABULARIO =
        "pt|Fondo y Sellador| impregnante , impregnate | ladrillo , ladrillos , ceramico , teja , tejas , cemento , piedra |;" +
        "pt|Aerosol| aerosol , spray , aerosoles , sintespray ||;" +
        "pt|Aerosol| esmalte , laca , barniz , pintura , convertidor , antioxido , fondo , removedor | aerosol , 440 cc , 440 cm3 , 400 cc , 340 g , 340 gr , 250 cm3 , 360 cc , 300 cc |;" +
        "pt|Pintura para Pisos y Demarcación| pintura , pinturas , esmalte , recufloor , pisos , piso | pisos , piso , demarcacion , transito , vial , recufloor |;" +
        "pt|Acrílico Decorativo| acrilico decorativo , pintura , pinturas | decorativa , decorativo , 50 cc , 50cc |;" +
        "pt|Pintura para Pileta| pintura , pinturas | pileta , piletas , piscina , piscinas |;" +
        "pt|Diluyente y Removedor| removedor , removedores , diluyente , diluyentes , thinner , catalizador , catalizadores , solvente , aguarras , reparador , decapante , plastificador , baslac | removedor , diluyente , catalizador , solvente , decapante |;" +
        "pt|Impregnante y Protector de Madera| impregnante , impregnate , cetol , protector , preservador , lasur , plastificante , lasures , tratamiento , aceite , cera , realis , revestimiento , recubrimiento | impregnante , cetol , danzke , protector , preservador , lasur , plastificante , madera |;" +
        "pt|Impregnante y Protector de Madera| simil | madera |;" +
        "pt|Barniz y Laca| baslac | barniz , laca |;" +
        "pt|Barniz y Laca| barniz , barnices , laca , lacas , foresta , varnish , cristalba , campbell , clear , hidrolaca , recufloor hidrolaca ||;" +
        "pt|Esmalte al Agua| hidroesmalte , hidroesmaltes , kem aqua ||;" +
        "pt|Esmalte al Agua| esmalte , albalux , recuplast , vitrolux , pintura | al agua , acuoso , base agua , aqua , agua | solvente , piletas;" +
        "pt|Esmalte al Agua| esmalte | acrilico | sintetico , solvente;" +
        "pt|Esmalte Sintético| esmalte , esmaltes , albalux , vitrolux , brilloplast , tersilux , baslac , titanio , doctor ox , kem lustral , ferrobet , rust oleum , polacrin , satinplast , satinado , sintetico , recuplast , ferroxin , satinol , simultaneo , ferro , albatros , sintesplast , chapacril | esmalte , sintetico |;" +
        "pt|Esmalte Sintético| pintura , pinturas | esmalte , sintetico , chapas , chapa , metalica , epoxi , reflectiva , vial , tizada , tiza |;" +
        "pt|Látex| latex , albalatex , albacryl , loxon , cielorraso , cielorrasos , cielos , cielo , tersen , z10 , acrilplast , colorin , interior , exterior , casablanca , satinplast , constructor , profesional , king , recublock , albafrent , acrilico , recuplast ||;" +
        "pt|Látex| pintura , pinturas | latex , interior , exterior , acrilica , acrilico , lavable , cielorraso , antihumedad , antihongo , anticondensante , emulsion |;" +
        "pt|Antióxido y Convertidor| convertidor , convertidores , antioxido , antioxidos , formulazinc , corroless , proterox , zincromato , fondo | oxido , antioxido , convertidor , zinc |;" +
        "pt|Fondo y Sellador| fondo , fondos , fijador , fijadores , sellador , selladores , imprimacion , bulls , primer , imprimante , recubrimiento , probase , acondicionador , trimas , baslac , bloqueador , revesta ||;" +
        "pt|Entonador y Tinta| entonador , entonadores , tinta , tintas , colorante , colorantes , pigmento , tinte ||;" +
        "pt|Enduido y Masilla| enduido , enduidos , masilla , masillas , yeso , enduplast , recumix , plaste ||;" +
        "im|Membrana Asfáltica| membrana , megaflex | asfaltica , autoadhesiva , aluminio , rollo , geotextil , mts , metros , polietileno , hoja , mt |;" +
        "im|Membrana Líquida y Acrílico| membrana , membranas | liquida , liquido , pasta , techos , fibrado , fibrada , poliuretanica , poliuretanico , caucho , transitable , gel , techo , tradicional , multisuperficie , impermeabilizante , ultracapa , supercapa , satin , mate , antigoteras , colorin , kg |;" +
        "im|Impermeabilizante de Frentes y Ladrillo| impermeabilizante , albafrent , duralba , recubrick , impregnante , hidrorepelente , recuplast , protector , liquitech , ladrik , rakodray , sellagres , plavicon , emulsion , sikafrentes , recubrimiento , pintura , profesional , supercapa , thermocontrol , sikafill | ladrillo , ladrillos , frentes , frente , muros , tejas , siliconado , hidrorepelente , siliconada , tanques , terrazas , balcones | techos , techo , tapagoteras , tapa goteras , cementicio , cimientos , humedad;" +
        "im|Membrana Líquida y Acrílico| recuplast , sikalastic , thermocontrol , tersitech , megaflex , techesco , anclaflex , liquitech , sikafill , impermeabilizante , pintura , profesional , pasta , albafrent , duralba , plavicon | liquida , liquido , pasta , techos , fibrado , fibrada , poliuretanica , poliuretanico , caucho , cauchogoma , transitable , gel , techo , thermocontrol , tradicional , multisuperficie , elastico , flex , performance , tapagoteras , tapa goteras , antigotera , sikafill , prinz , loxon , multiuso , impermeable , atermico , fibrado , perdura | asfaltica , autoadhesiva , ladrillo , ladrillos , cementicio , cimientos;" +
        "im|Pintura Asfáltica y Emulsión| pintura , emulsion , imprimante , asfalto | asfaltica , asfaltico , imprimante , koverprimer |;" +
        "im|Hidrófugo y Cementicio| hidrofugo , hidrofugos , impermeabilizante , bloqueador , antihumedad , mezcla , sika , weber , sikatop , inertol , plavicon , ligante , adherente , puente , acelerante , mortero , tratamiento , crema , pasta | cementicio , cementicia , hidrofugo , cimientos , humedad , polvo , sikatop , seal , mortero , bloqueador , antihumedad , adherencia , ligante , acelerante , capilar , antigotera | lavanda , grs;" +
        "im|Impermeabilizante de Frentes y Ladrillo| impermeabilizante , plavicon , sikafrentes , supercapa | frentes , frente , muros , acrilico , duralba , sinteplast , plavicon | techos , techo;" +
        "im|Venda y Manta| venda , vendas , manta , mantas , geotextil , tela , refuerzo , malla ||;" +
        "ac|Codo y Curva| codo , codos , curva , curvas , curva tubo , codos ||;" +
        "ac|Cupla y Unión| cupla , cuplas , union , uniones , manguito , empalme , conexion , conector , adaptador , montura ||;" +
        "ac|Tee y Ramal| tee , te , tees , ramal , ramales , cruz , colector , derivacion , empalme ||;" +
        "ac|Buje y Reducción| buje , bujes , reduccion , reducciones , reductor , reductores ||;" +
        "ac|Niple| niple , niples ||;" +
        "ac|Tapa y Tapón| tapa , tapas , tapon , tapones , tapa ciega , sombrerete , sombreretes ||;" +
        "ac|Grampa y Soporte| grampa , grampas , soporte , soportes , abrazadera , abrazaderas , vaina , vainas , brida ||;" +
        "ac|Pileta y Rejilla| pileta , piletas , rejilla , rejillas , embudo , embudos , porta , portarrejilla , boca , sopapa , sifon , receptaculo , marco ||;" +
        "ac|Rosca, Tuerca y Teflón| rosca , tuerca , teflon , tuercas , cinta ||;" +
        "hr|Tirador y Manija| tirador , tiradores , manija , manijas , manijon , manijones , pomo , pomos , perilla , perillas , agarradera ||;" +
        "hr|Tapacanto y Perfil| tapacanto , tapacantos , perfil , perfiles , terminal , cubrecanto , cantonera , canto || led;" +
        "hr|Corredera y Riel| corredera , correderas , riel , rieles , guia , guias , corredizo , frente , telescopica ||;" +
        "hr|Ménsula y Soporte| mensula , mensulas , soporte , soportes , escuadra , escuadras , esquineros , angulo , pilar , repisa ||;" +
        "hr|Pata y Rueda| pata , patas , rueda , ruedas , regaton , regatones , fieltro , fieltros , paragolpe , tope , topes , felpa , rodamiento ||;" +
        "hr|Pasador y Cierre| pasador , pasadores , cierre , cierres , traba , trabas , aldaba , reten , piston , cadena , broche , imán , iman , bisagra ||;" +
        "hr|Número y Letrero| numero , numeros , letra , letras , placa ||;" +
        "hl|Lijadora y Pulidora| lijadora , lijadoras , lustralijadora , lustralijadoras , pulidora , pulidoras , lustradora , rotorbital , rotoorbital ||;" +
        "hl|Compresor| compresor , compresores , motocompresor , motocompresores , minicompresor ||;" +
        "hl|Pistola de Pintar| pistola , pistolas , equipo , soplete , pulverizador , aerografo | pintar , pintura , airless , hvlp , pulverizar , soplete , aerografo , pintor |;" +
        "hl|Pistola de Calor| pistola , pistolas , decapador | calor , termica , soplete , termo |;" +
        "hl|Generador y Grupo Electrógeno| generador , generadores , grupo , grupos , motogenerador , inversor | electrogeno , generador , nafta , diesel , gasolina , kva , kw , inverter |;" +
        "hl|Fresadora y Minitorno| fresadora , fresadoras , minitorno , minitornos , rectificador , rectificadora , router , tupi , roedora , torno | minitorno , torno , fresadora , fresas , router , rectificador , dremel , tupi |;" +
        "hl|Cepilladora y Garlopa| cepillo , cepillos , cepilladora , cepilladoras , garlopa | electrico , garlopa , cepilladora , inalambrico , carpintero |;" +
        "hl|Termofusora| termofusora , termofusoras , termofusion , fusora ||;" +
        "hl|Aparejo y Polipasto| aparejo , aparejos , polipasto , polipastos , guinche , cabrestante ||;" +
        "hl|Engrampadora y Clavadora| engrampadora , engrampadoras , engrapadora , clavadora , clavadoras , grapadora , clavadora , remachadora ||;" +
        "hl|Mezclador y Hormigonera| mezclador , mezcladora , hormigonera , hormigoneras , batidor , mezclador ||;" +
        "hl|Martillo y Rotomartillo| martillo , martillos , rotomartillo , rotomartillos ||;" +
        "hl|Atornillador y Llave de Impacto| llave , llaves , atornillador , atornilladores , destornillador , taladro | impacto , percutora , atornillador , inalambrica , electrico , trinquete , crique |;" +
        "hl|Detector y Medidor| detector , detectores , tester , medidor , multimetro , telemetro , nivel ||;" +
        "hl|Amoladora y Cortadora| cortadora , cortadoras , amoladora , tijera , sierra , caladora , sensitiva , ingletadora , afilador , afiladora ||;" +
        "hl|Pistola Encoladora y de Silicona| pistola , pistolas | encoladora , silicona , pegar , pegamento , espuma , aplicadora |;" +
        "rv|Texturado y Acrílico| revestimiento , revestimientos , vadex , tarfiato , revex , revear , agreste , polacrin , poximix , recumix , shertex , textura , texturado , acrilico , recuplast , enduplast , simplisima , albaplast , weber , pietra , marble | texturado , texturable , grano , fino , medio , grueso , acrilico , acrilica , textura , rodillable , marble , 25 kg , 30 kg , 6 kg , 5 kg , mediano , tarfiato , vadex , revex |;" +
        "rv|Efecto Piedra y Decorativo| revestimiento , simplisima , pietra , piedra , microcemento , acento | piedra , marmol , microcemento , simil madera , metalizado , travertino , gold , efecto , azteca , pietra , madera |;" +
        "rv|Placa y Panel| placa , placas , panel , paneles , siding , lambriz | pvc , madera , 3d , siding , lambriz , mts , polipropileno , melamina , fibrocemento , cemento , cementicia , antihumedad |;" +
        "rv|Acústico y Varillado| revestimiento | acustico , varillado , varillas , alistonado , autoadhesivo , baldara |;" +
        "rv|Guarda y Cenefa| guarda , guardas , cenefa , cenefas ||;" +
        "rv|Base para Revestimiento| base , fondo | color , revestimiento , fondoflex , coat , texturada , tarquini |;" +
        "tn|Bulón y Perno| bulon , bulones , perno , pernos ||;" +
        "tn|Tirafondo| tirafondo , tirafondos ||;" +
        "tn|Kit de Tornillos y Tarugos| juego , tornillo , tornillos , tarugo , tarugos | tarugo , tarugos |;" +
        "tn|Tornillo para Drywall y Steel Framing| tornillo , tornillos | aguja , drywall , durlock , steel framing , mecha , autoperforante , t1 , t2 , t3 , t4 , yeso , tabique | madera , maderas , carpinteria;" +
        "tn|Tornillo para Madera| tornillo , tornillos , tapa | madera , carpinteria , deck , aglomerado , mdf , maderas |;" +
        "tn|Tornillo para Chapa| tornillo , tornillos | chapa , parker , cabeza tanque , tanque , techo , metal |;" +
        "ll|Línea Armada| linea , l , llave armada , llave | arm , armada , semiarmado , armado , armadas |;" +
        "ll|Línea Armada| linea , l | interruptor , toma , tomas , modulos , modulo , llave |;" +
        "ll|Tomacorriente| toma , tomas , tomacorriente , tomacorrientes , enchufe , modulo , placa civil | toma , tomacorriente , enchufe , usb , perno , civil |;" +
        "pz|Stencil| stencil , stencils , plantilla , plantillas ||;" +
        "pz|Pincel y Pinceleta| pincel , pinceles , pinceleta , brocha , brochas ||;" +
        "pz|Rodillo| rodillo , rodillos , rodillin , minirodillo , repuesto rodillo , repuesto de rodillo , pad , extensor , porta mini , porta rodillo ||;" +
        "pz|Bandeja y Kit| bandeja , cubeta , tineta , balde , recipiente , pintor , accesorios , pintura rodillos , rodillos ||;" +
        "pz|Cinta y Protección| cinta , carton , plastico , protector de superficie , cobertura , lona , film , manta ||;" +
        "ll|Interruptor y Pulsador| interruptor , interruptores , pulsador , pulsadores , tecla , teclas , modulo , llave | interruptor , pulsador , tecla , combinado , simple , luz , llave de luz , 10a , 16a |;" +
        "ll|Tapa y Placa| tapa , tapas , placa , placas , marco , marcos , tapon , tapones , casquete , bastidor , bastidores , modulo | tapa , placa , ciego , ciega , tapon , bastidor , marco , casquete |;" +
        "fj|Pitón y Gancho| piton , pitones , gancho , ganchos , argolla , argollas , escarpia , escarpias , cancamo , cancamos , grillete , grilletes ||;" +
        "fj|Precinto y Abrazadera| precinto , precintos , abrazadera , abrazaderas , amarra , amarras , cinta gancho , fleje , flejes , sujeta ||;" +
        "fj|Tuerca y Arandela| tuerca , tuercas , arandela , arandelas ||;" +
        "fj|Remache| remache , remaches ||;" +
        "fj|Alambre y Cable| alambre , alambres , cable , cables , varilla , varillas , cuerda ||;" +
        "fj|Soporte, Grampa y Caja| soporte , soportes , grampa , grampas , angulo , escuadra , mensula , fijacion , fijaciones ||";

    static final LeadingNounRules REGLAS = new LeadingNounRules(VOCABULARIO, Map.ofEntries(
        Map.entry("Pintura", "pt"),
        Map.entry("Impermeabilizante", "im"),
        Map.entry("Accesorio de Caño", "ac"),
        Map.entry("Herraje", "hr"),
        Map.entry("Herramienta Eléctrica", "hl"),
        Map.entry("Revestimiento", "rv"),
        Map.entry("Tornillo", "tn"),
        Map.entry("Llave de Luz", "ll"),
        Map.entry("Fijación", "fj"),
        Map.entry("Accesorio de Pintura", "pz")), "");
}
