package ar.scraper.model.atributos;

public sealed interface Atributos permits SinAtributos, AtributosTecnologia, AtributosSuplemento,
                                AtributosPerfume, AtributosDesodorante, AtributosCalzado,
                                AtributosJuguete, AtributosCelular, AtributosTelevisor, AtributosHeladera,
                                AtributosLavarropas, AtributosElectro, AtributosColchon, AtributosPintura,
                                AtributosIluminacion {
}
