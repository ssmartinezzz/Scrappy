package ar.scraper.aggregator.normalize;

import java.util.Map;

final class ArticuloDeBebeSubcategoryResolver {

    private static final String VOCABULARIO =
        "ab|Cochecito y Coche| cochecito , cochecitos , coche , coches , travel system , trio , jogger ||;" +
        "ab|Accesorio de Cochecito| capota , parasol , adaptadores , adaptador , bolsa , mosquitero , cubrepiernas , protector de lluvia , organizador , portavasos , correa , clip , funda | cochecito , cochecitos , coche , coches , silla , huevito , maxi cosi |;" +
        "ab|Mamadera y Alimentación| booster | comer , foods ||;" +
        "ab|Huevito y Silla de Auto| huevito , base para auto , funda para butaca , funda rodifix , funda para huevito , booster , butaca , silla , asiento , base isofix , portabebe ||;" +
        "ab|Andador y Caminador| andador , andadores , caminador , caminadores , pata pata ||;" +
        "ab|Cuna y Corralito| cuna , cunas , corral , practicuna , practicunas , corralito , corralitos , moises , colecho , cunero ||;" +
        "ab|Mecedora y Hamaca| mecedora , mecedor , hamaca , reposera , sillita , silla mecedora ||;" +
        "ab|Chupete y Tetina| chupete , chupetes , chup , tetina , tetinas , mordillo , mordillos , clip para chupete , clips para chupete , porta chupete , porta chupetes , portachupete , esterilizador de chupete ||;" +
        "ab|Mamadera y Alimentación| mamadera , mamaderas , calienta , calentador , esterilizador , babero , baberos , vaso , vasos , biberon , papilla , plato , cubiertos , cuchara , termo ||;" +
        "ab|Lactancia| sacaleche , sacaleches , protector de pezones , pezonera , protector pezonera , bolsas de almacenamiento , bolsas para leche , extractor , pads , protectores , protector de lactancia , lactancia , almohada de lactancia , repuestos para sacaleches ||;" +
        "ab|Pañales y Cambiador| panal , panales , cambiador , toallitas ||;" +
        "ab|Monitor y Baby Call| monitor , baby monitor , baby call , camara , camaras , video monitor ||;" +
        "ab|Seguridad del Hogar| seguro , reja , traba , trabas , puerta , protector , protectores , correa , barrera , cierre , bloqueo , cerradura | seguridad , safety , esquinas , puertas , cajones , muebles |;" +
        "ab|Gimnasio y Juego| piso encastrable , piso , gimnasio , gimnasios , alfombra , manta , piano , tira , sonajero , movil , sensorial , actividades ||;" +
        "ab|Higiene y Cuidado| aspirador , cortaunas , humidificador , reductor , cepillo , banera , banadera , jeringa , set completo higiene , completo higiene , termometro , peine , tijera , kit de higiene , set de higiene ||";

    static final LeadingNounRules REGLAS = new LeadingNounRules(VOCABULARIO, Map.of(
        "Artículo de Bebé", "ab"), "");
}
