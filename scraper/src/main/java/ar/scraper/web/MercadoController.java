package ar.scraper.web;

import ar.scraper.api.ApiException;
import ar.scraper.api.ApiResponse;
import ar.scraper.mercado.MercadoService;
import ar.scraper.web.dto.MercadoDtos.MercadoDto;
import ar.scraper.web.dto.MercadoDtos.PrecioDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mercado")
@RequiredArgsConstructor
public class MercadoController {

    private static final String SOLICITUD_INVALIDA = "solicitud_invalida";

    private final MercadoService service;

    @GetMapping
    public ResponseEntity<ApiResponse<MercadoDto>> mercado(@RequestParam(defaultValue = "30") int dias) {
        if (!MercadoService.PERIODOS.contains(dias)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, SOLICITUD_INVALIDA,
                    "dias debe ser uno de " + MercadoService.PERIODOS);
        }
        return service.vigente(dias)
                .map(m -> ResponseEntity.ok(ApiResponse.ok(MercadoDto.de(m))))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/precio")
    public ResponseEntity<ApiResponse<PrecioDto>> precio(@RequestParam String categoria, @RequestParam double precio) {
        if (!Double.isFinite(precio) || precio <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, SOLICITUD_INVALIDA, "precio debe ser un número positivo");
        }
        return service.precioDeCategoria(categoria, precio)
                .map(p -> ResponseEntity.ok(ApiResponse.ok(PrecioDto.de(p, precio))))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, SOLICITUD_INVALIDA,
                        "categoria desconocida: " + categoria));
    }
}
