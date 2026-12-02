package ar.scraper.perf;

import static us.abstracta.jmeter.javadsl.JmeterDsl.httpSampler;
import static us.abstracta.jmeter.javadsl.JmeterDsl.uniformRandomTimer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import us.abstracta.jmeter.javadsl.core.threadgroups.BaseThreadGroup.ThreadGroupChild;

public final class Config {

  public static final String HOST =
      System.getenv().getOrDefault("PERF_API_BASE_URL", "http://localhost:3000");

  public record Endpoint(String nombre, String path, int peso, Duration presupuestoP95) {

    static Endpoint de(String nombre, String path, int peso, long p95Ms) {
      return new Endpoint(nombre, path, peso, Duration.ofMillis(p95Ms));
    }
  }

  public static final List<Endpoint> ENDPOINTS = List.of(
      Endpoint.de("status", "/api/status", 1, 30),
      Endpoint.de("indices", "/api/indices", 1, 30),
      Endpoint.de("marcas", "/api/marcas-browser", 1, 30),
      Endpoint.de("data", "/api/data?page=0&size=24", 5, 50),
      Endpoint.de("data_filtrado", "/api/data?page=0&size=24&rubro=tecnologia&orden=precio_asc", 3, 90),
      Endpoint.de("facets", "/api/facets", 2, 30),
      Endpoint.de("grupos", "/api/grupos?minSitios=2&page=0&size=20", 2, 30),
      Endpoint.de("mejores", "/api/mejores", 1, 40),
      Endpoint.de("recomendados", "/api/recomendados?page=0&size=24", 2, 140),
      Endpoint.de("outfits_builder", "/api/outfits/builder?categorias=Remera,Jean,Zapatilla&presupuesto=150000&estilo=gym", 1, 40),
      Endpoint.de("suplementos_builder", "/api/suplementos/builder?tipos=Prote%C3%ADna%20en%20Polvo,Creatina&presupuesto=100000", 1, 40),
      Endpoint.de("pcs_builder", "/api/pcs/builder?presupuesto=2000000&conGpu=true&gama=alta", 1, 80));

  public static final Duration PRESUPUESTO_LOGIN = Duration.ofMillis(280);

  private Config() {}

  public static ThreadGroupChild[] mix(String token) {
    List<ThreadGroupChild> hijos = new ArrayList<>();
    for (Endpoint e : ENDPOINTS) {
      for (int i = 0; i < e.peso(); i++) {
        hijos.add(httpSampler(e.nombre(), HOST + e.path())
            .header("Authorization", "Bearer " + token));
      }
    }
    return hijos.toArray(new ThreadGroupChild[0]);
  }

  public static ThreadGroupChild[] mixConPausa(String token) {
    List<ThreadGroupChild> hijos = new ArrayList<>();
    hijos.add(uniformRandomTimer(Duration.ofMillis(500), Duration.ofMillis(2000)));
    hijos.addAll(List.of(mix(token)));
    return hijos.toArray(new ThreadGroupChild[0]);
  }

  public static String token() throws Exception {
    String usuario = System.getenv("PERF_USERNAME");
    String password = System.getenv("PERF_PASSWORD");
    if (usuario == null || password == null || usuario.isBlank() || password.isBlank()) {
      throw new IllegalStateException("faltan PERF_USERNAME / PERF_PASSWORD (ver README.md)");
    }

    String cuerpo = "{\"username\":\"" + usuario + "\",\"password\":\"" + password + "\"}";
    HttpResponse<String> r = HttpClient.newHttpClient().send(
        HttpRequest.newBuilder(URI.create(HOST + "/api/auth/login"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
            .build(),
        HttpResponse.BodyHandlers.ofString());

    if (r.statusCode() != 200) {
      throw new IllegalStateException(
          "login respondió " + r.statusCode() + " — sin token no hay nada que medir");
    }
    int desde = r.body().indexOf("\"accessToken\":\"") + 15;
    return r.body().substring(desde, r.body().indexOf('"', desde));
  }
}
