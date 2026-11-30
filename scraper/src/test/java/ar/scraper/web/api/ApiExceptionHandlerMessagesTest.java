package ar.scraper.web.api;

import ar.scraper.api.ApiError;
import org.junit.jupiter.api.Test;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.beans.PropertyChangeEvent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ApiExceptionHandlerMessagesTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    private ApiError.Detail answer(Exception ex, HttpStatusCode status) {
        ResponseEntity<Object> r = handler.handleExceptionInternal(ex, null, new HttpHeaders(), status, null);
        assertThat(r.getStatusCode()).isEqualTo(status);
        return ((ApiError) r.getBody()).getError();
    }

    @Test
    void fieldErrorsAreListedAsFieldColonMessage() throws Exception {
        BeanPropertyBindingResult br = new BeanPropertyBindingResult(new Object(), "t");
        br.addError(new FieldError("t", "nombre", "no puede estar vacío"));
        br.addError(new FieldError("t", "precio", "debe ser positivo"));
        var ex = new MethodArgumentNotValidException(new MethodParameter(Object.class.getMethod("toString"), -1), br);

        ApiError.Detail d = answer(ex, HttpStatus.BAD_REQUEST);

        assertThat(d.getCode()).isEqualTo("solicitud_invalida");
        assertThat(d.getMessage()).isEqualTo("nombre: no puede estar vacío; precio: debe ser positivo");
    }

    @Test
    void uploadTooLargeHasItsOwnText() {
        ApiError.Detail d = answer(new MaxUploadSizeExceededException(10), HttpStatus.CONTENT_TOO_LARGE);
        assertThat(d.getCode()).isEqualTo("payload_demasiado_grande");
        assertThat(d.getMessage()).isEqualTo("El archivo supera el tamaño máximo permitido.");
    }

    @Test
    void unreadableBodyHasAFixedText() {
        ApiError.Detail d = answer(new HttpMessageNotReadableException("jackson internals", mock(HttpInputMessage.class)),
                HttpStatus.BAD_REQUEST);
        assertThat(d.getMessage()).isEqualTo("El cuerpo de la solicitud falta o no es un JSON válido.");
        assertThat(d.getMessage()).doesNotContain("jackson");
    }

    @Test
    void missingParameterNamesIt() {
        ApiError.Detail d = answer(new MissingServletRequestParameterException("page", "int"), HttpStatus.BAD_REQUEST);
        assertThat(d.getMessage()).isEqualTo("Falta el parámetro requerido 'page'.");
    }

    @Test
    void typeMismatchNamesTheProperty() {
        var ex = new TypeMismatchException(new PropertyChangeEvent(this, "page", "1", "x"), Integer.class);
        ApiError.Detail d = answer(ex, HttpStatus.BAD_REQUEST);
        assertThat(d.getMessage()).isEqualTo("El parámetro 'page' tiene un valor inválido.");
    }

    @Test
    void otherClientErrorsUseTheStatusReasonPhrase() {
        ApiError.Detail d = answer(new IllegalStateException("internal"), HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(d.getCode()).isEqualTo("metodo_no_permitido");
        assertThat(d.getMessage()).isEqualTo("Method Not Allowed");
    }

    @Test
    void anUnknownClientStatusFallsBackToAFixedText() {
        ApiError.Detail d = answer(new IllegalStateException("x"), HttpStatusCode.valueOf(499));
        assertThat(d.getCode()).isEqualTo("solicitud_invalida");
        assertThat(d.getMessage()).isEqualTo("Solicitud inválida.");
    }

    @Test
    void serverErrorsNeverLeakTheirReason() {
        ApiError.Detail d = answer(new IllegalStateException("password=hunter2"), HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(d.getCode()).isEqualTo("servicio_no_disponible");
        assertThat(d.getMessage()).isEqualTo("Error interno del servidor.");

        ApiError.Detail other = answer(new IllegalStateException("x"), HttpStatus.BAD_GATEWAY);
        assertThat(other.getCode()).isEqualTo("error_interno");
    }
}
