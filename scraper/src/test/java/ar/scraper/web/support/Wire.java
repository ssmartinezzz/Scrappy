package ar.scraper.web.support;

import ar.scraper.api.ApiException;
import ar.scraper.web.api.ApiExceptionHandler;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.springframework.http.ResponseEntity;

import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

public final class Wire {

    private static final ObjectMapper MAPPER = new ObjectMapper().findAndRegisterModules();

    private Wire() {}

    public static JsonNode body(ResponseEntity<?> resp) {
        return resp.getBody() == null ? MissingNode.getInstance() : MAPPER.valueToTree(resp.getBody());
    }

    public static JsonNode data(ResponseEntity<?> resp) {
        return body(resp).path("data");
    }

    public static JsonNode page(ResponseEntity<?> resp) {
        return body(resp).path("page");
    }

    public static JsonNode error(ResponseEntity<?> resp) {
        return body(resp).path("error");
    }

    public static ResponseEntity<?> answer(Supplier<ResponseEntity<?>> call) {
        try {
            return call.get();
        } catch (ApiException e) {
            return new ApiExceptionHandler().apiException(e);
        } catch (RuntimeException e) {
            return new ApiExceptionHandler().inesperada(e);
        }
    }

    public static ApiException apiError(ThrowingCallable call) {
        Throwable t = catchThrowable(call);
        assertThat(t).as("handler should throw an ApiException").isInstanceOf(ApiException.class);
        return (ApiException) t;
    }

    public static JsonNode data(Object envelope) {
        return envelope == null ? MissingNode.getInstance() : MAPPER.valueToTree(envelope).path("data");
    }
}
