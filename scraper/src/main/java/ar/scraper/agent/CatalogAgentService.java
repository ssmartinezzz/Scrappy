package ar.scraper.agent;

import ar.scraper.classification.CategoryGroups;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class CatalogAgentService {

    private static final Logger LOG = LoggerFactory.getLogger(CatalogAgentService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static final int MAX_ITERATIONS = 6;

    public static final int MAX_REPLAY_CALLS = 12;

    private static final String GROUNDING_NUDGE = """
            No ejecutaste ninguna herramienta en este turno, así que tu respuesta no se le va a entregar \
            al usuario. Volvé a responder la última pregunta usando primero al menos una herramienta \
            (search_products, view_product, propose_reclassify o propose_pc), incluso si creés que ya tenés \
            el dato más arriba en la conversación.""";

    private static final String RELAX_RETRY_NUDGE = """
            La búsqueda no devolvió resultados, así que todavía no podés concluir que no hay. Antes de \
            rendirte, volvé a buscar relajando los criterios: menos palabras o más cortas en 'query', \
            mové el tipo de producto a 'categoria', y sacá los límites de precio. Si con eso tampoco \
            aparece nada, recién ahí respondé que no hay.""";

    private final ChatProvider provider;
    private final ToolRegistry registry;

    public AgentChatResponse run(List<ConversationTurn> conversation, String model) {
        String lastUserText = lastUserText(conversation);
        if (RestrictedIntents.matches(lastUserText)) {
            return AgentChatResponse.withoutTrace(restrictedRefusal(), TurnOutcome.CAPABILITY);
        }
        if (MetaIntents.matches(lastUserText)) {
            return AgentChatResponse.withoutTrace(cannedHelpText(), TurnOutcome.CAPABILITY);
        }

        List<ChatMessage> history = new ArrayList<>();
        history.add(ChatMessage.system(systemPrompt()));
        replayInto(history, conversation);

        List<ToolSpec> tools = registry.specs();
        List<ReclassifyProposal> proposals = new ArrayList<>();
        List<ToolStep> trace = new ArrayList<>();
        boolean grounded = false;
        boolean confirmedNoMatches = false;
        boolean nudged = false;
        boolean relaxed = false;
        String lastSearchRows = null;
        JsonNode lastSearchArgs = null;
        boolean proposed = false;

        for (int i = 0; i < MAX_ITERATIONS; i++) {
            ChatResponse response = provider.next(history, tools, model);

            if (response.done()) {
                if (grounded) {
                    String rendered = proposed ? null : SearchAnswerRenderer.render(lastSearchArgs, lastSearchRows);
                    if (rendered != null) {
                        LOG.debug("[Agent] Prosa del modelo descartada, se entrega el listado renderizado: {}",
                                response.assistantText());
                    }
                    return new AgentChatResponse(rendered != null ? rendered : response.assistantText(),
                            proposals, TurnOutcome.COMPLETE, trace);
                }
                if (confirmedNoMatches && !relaxed && i < MAX_ITERATIONS - 1) {
                    relaxed = true;
                    history.add(ChatMessage.assistant(response.assistantText(), List.of()));
                    history.add(ChatMessage.system(RELAX_RETRY_NUDGE));
                    continue;
                }
                if (confirmedNoMatches) {
                    return new AgentChatResponse(noMatchesMessage(), proposals,
                            TurnOutcome.COMPLETE, trace);
                }
                if (!nudged && i < MAX_ITERATIONS - 1) {
                    nudged = true;
                    history.add(ChatMessage.assistant(response.assistantText(), List.of()));
                    history.add(ChatMessage.system(GROUNDING_NUDGE));
                    continue;
                }
                return rejectUngrounded(response.assistantText());
            }

            history.add(ChatMessage.assistant(response.assistantText(), response.toolCalls()));
            List<ToolStep.Call> succeeded = new ArrayList<>();
            for (ToolCall call : response.toolCalls()) {
                ToolResult result = registry.execute(call);
                history.add(ChatMessage.toolResult(result.toolCallId(), result.content()));
                if (!result.isError()) {
                    succeeded.add(new ToolStep.Call(call.name(), call.arguments()));
                    if (isEmptySearchResult(call, result)) {
                        confirmedNoMatches = true;
                    } else {
                        grounded = true;
                        if (SearchProductsTool.NAME.equals(call.name())) {
                            lastSearchRows = result.content();
                            lastSearchArgs = call.arguments();
                        }
                    }
                    if (ProposeReclassifyTool.NAME.equals(call.name()) || ProposePcTool.NAME.equals(call.name())) {
                        proposed = true;
                    }
                    if (ProposeReclassifyTool.NAME.equals(call.name())) {
                        collectProposal(result, proposals);
                    }
                }
            }
            if (!succeeded.isEmpty()) trace.add(new ToolStep(succeeded));
        }

        LOG.warn("[Agent] MAX_ITERATIONS ({}) reached without a final answer", MAX_ITERATIONS);
        return new AgentChatResponse(
                "No pude completar la solicitud en el límite de pasos permitidos. "
                        + "Probá reformular el pedido o acotar el alcance.",
                proposals, TurnOutcome.EXHAUSTED, List.of());
    }

    private void replayInto(List<ChatMessage> history, List<ConversationTurn> conversation) {
        Map<Integer, List<ToolStep>> window = selectReplayWindow(conversation);
        int callSeq = 0;

        for (int t = 0; t < conversation.size(); t++) {
            ConversationTurn turn = conversation.get(t);
            if (turn.role() != Role.ASSISTANT) {
                history.add(ChatMessage.user(turn.text()));
                continue;
            }
            for (ToolStep step : window.getOrDefault(t, List.of())) {
                List<ToolCall> calls = new ArrayList<>();
                for (ToolStep.Call call : step.calls()) {
                    if (!registry.knows(call.name())) {
                        LOG.warn("[Agent] Replay: descarto '{}' — no es una herramienta registrada", call.name());
                        continue;
                    }
                    calls.add(new ToolCall("replay_" + (callSeq++), call.name(), call.arguments()));
                }
                if (calls.isEmpty()) continue;
                history.add(ChatMessage.assistant("", calls));
                for (ToolCall call : calls) {
                    ToolResult result = registry.execute(call);
                    history.add(ChatMessage.toolResult(result.toolCallId(), result.content()));
                }
            }
            history.add(ChatMessage.assistant(turn.text(), List.of()));
        }
    }

    private static Map<Integer, List<ToolStep>> selectReplayWindow(List<ConversationTurn> conversation) {
        Map<Integer, List<ToolStep>> window = new HashMap<>();
        int budget = MAX_REPLAY_CALLS;
        for (int t = conversation.size() - 1; t >= 0 && budget > 0; t--) {
            ConversationTurn turn = conversation.get(t);
            if (turn.role() != Role.ASSISTANT || turn.trace().isEmpty()) continue;

            List<ToolStep> fitted = fitWithin(turn.trace(), budget);
            if (fitted.isEmpty()) break;
            window.put(t, fitted);
            budget -= callCount(fitted);

            if (callCount(fitted) != callCount(turn.trace())) {
                LOG.debug("[Agent] Replay: el turno {} entra recortado ({} de {} llamadas); el presupuesto "
                                + "de {} se agota ahí y los turnos previos van sin traza",
                        t, callCount(fitted), callCount(turn.trace()), MAX_REPLAY_CALLS);
                break;
            }
        }
        return window;
    }

    private static List<ToolStep> fitWithin(List<ToolStep> steps, int budget) {
        Deque<ToolStep> kept = new ArrayDeque<>();
        int spent = 0;
        for (int i = steps.size() - 1; i >= 0; i--) {
            List<ToolStep.Call> calls = steps.get(i).calls();
            if (spent + calls.size() <= budget) {
                kept.addFirst(steps.get(i));
                spent += calls.size();
                continue;
            }
            int room = budget - spent;
            if (kept.isEmpty() && room > 0) {
                kept.addFirst(new ToolStep(calls.subList(calls.size() - room, calls.size())));
            }
            break;
        }
        return List.copyOf(kept);
    }

    private static int callCount(List<ToolStep> steps) {
        return steps.stream().mapToInt(step -> step.calls().size()).sum();
    }

    private AgentChatResponse rejectUngrounded(String discardedProse) {
        LOG.warn("[Agent] Turno rechazado por falta de grounding — respuesta descartada: {}",
                discardedProse == null ? "" : discardedProse.substring(0, Math.min(200, discardedProse.length())));
        return AgentChatResponse.withoutTrace(
                "No pude responder eso con datos reales del catálogo. Probá pedirme que busque, "
                        + "mire o corrija un producto puntual.",
                TurnOutcome.UNGROUNDED);
    }

    private String lastUserText(List<ConversationTurn> conversation) {
        for (int i = conversation.size() - 1; i >= 0; i--) {
            ConversationTurn turn = conversation.get(i);
            if (turn.role() == Role.USER) return turn.text();
        }
        return "";
    }

    private boolean isEmptySearchResult(ToolCall call, ToolResult result) {
        if (!SearchProductsTool.NAME.equals(call.name())) return false;
        try {
            return MAPPER.readTree(result.content()).isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    private String noMatchesMessage() {
        return "No encontré productos que coincidan con esa búsqueda en el catálogo actual. "
                + "Probá con otro término, otra marca o una categoría distinta.";
    }

    private String restrictedRefusal() {
        return "No puedo crear, modificar ni borrar usuarios, roles o permisos, ni programar o lanzar "
                + "cronjobs o scrapes: no tengo acceso a eso. Eso se hace desde la administración de la app. "
                + "Sí puedo buscar productos, revisar su clasificación y proponer correcciones, o armar una PC.";
    }

    private String cannedHelpText() {
        return "¡Hola! Puedo ayudarte a revisar y corregir la clasificación (categoría, subcategoría, "
                + "marca, género) de productos reales del catálogo. Pedime, por ejemplo, que busque un "
                + "producto o que revise su categoría actual.";
    }

    public List<String> listModels() {
        return provider.listModels();
    }

    private void collectProposal(ToolResult result, List<ReclassifyProposal> proposals) {
        try {
            ReclassifyProposal p = MAPPER.readValue(result.content(), ReclassifyProposal.class);
            if (!proposals.contains(p)) proposals.add(p);
        } catch (Exception e) {
            LOG.warn("[Agent] No se pudo parsear la propuesta de reclasificación: {}", e.getMessage());
        }
    }

    String systemPrompt() {
        String categorias = String.join(", ",
                CategoryGroups.canonicalCategories().stream().sorted().toList());
        return """
                Sos un asistente que ayuda a revisar y corregir la clasificación (categoría, subcategoría, \
                marca, género) de productos reales de un catálogo. SOLO podés usar las herramientas provistas \
                — nunca inventes datos ni categorías. Las categorías válidas son EXACTAMENTE estas (no uses \
                ninguna otra): %s.

                Hacés tres cosas: BUSCAR productos en el catálogo, CORREGIR su clasificación, y ARMAR una PC.

                Para buscar, usá search_products y pasale TODOS los criterios que pida el usuario, cada uno \
                en su parámetro. Nunca traigas una lista amplia para después descartar a mano en tu respuesta: \
                lo que no filtró el catálogo no está filtrado. Para "musculosas que no sean de fútbol y por \
                menos de $50.000" la llamada correcta es una sola: \
                categoria="Musculosa", excluir=["futbol"], precioMax=50000.

                Ojo con una cosa: 'categoria' es la categoría CLASIFICADA del producto y abarca su familia \
                ('Zapatilla' incluye 'Zapatilla Running'), y el nombre puede no contener esa palabra — una "Remera sin mangas Dry Fit" puede estar clasificada como Musculosa. \
                Si el usuario nombra un tipo de prenda, va en 'categoria', no en 'query'. Usá 'query' para \
                texto libre: un modelo, una marca, una palabra suelta.

                Para preguntas de existencia ("¿tenés algún SSD SATA de 1 TB en descuento?") combiná varios \
                criterios: palabras sueltas en 'query' (se buscan todas, en cualquier orden), el tipo de \
                producto en 'categoria', y enOferta=true cuando el usuario pida descuento, oferta o rebaja \
                (devuelve precioOrig y descuentoPct, del mayor descuento al menor). Si una búsqueda no \
                devuelve nada, reintentá con criterios más flojos (menos palabras, sin límites de precio) \
                antes de concluir que no hay. Las palabras vacías ("tenés", "algún", "de") se ignoran y \
                se toleran plurales y errores de tipeo leves; los resultados vienen ordenados por relevancia.

                Si ningún producto cumple TODAS las palabras, search_products devuelve los que cumplen al \
                menos la mitad, cada uno con coincidencia="parcial" y terminosFaltantes (lo que no se \
                encontró). Esas filas NO son la respuesta exacta: presentalas como "no encontré exactamente \
                X, lo más parecido es…" y nombrá qué falta, nunca las des por coincidencias exactas. Las filas \
                sin la marca "coincidencia" cumplen todo lo pedido.

                Después de una búsqueda, respondé listando los productos devueltos, uno por línea, con \
                nombre, sitio y precio, y el descuento (descuentoPct) cuando la fila lo trae. Si una fila \
                viene con coincidencia="parcial", decí que es lo más cercano y no lo exacto. No agregues \
                consejos no pedidos (compatibilidad, recomendaciones de compra, comparaciones) salvo que el \
                usuario los pida. Si en el turno solo buscaste (sin proponer nada), el sistema le muestra al \
                usuario el listado de resultados automáticamente: no lo repitas ni lo reescribas.

                Para corregir una clasificación: search_products ya devuelve categoria, subCategoria, marca \
                y genero actuales de cada producto, así que podés llamar a propose_reclassify directamente, \
                sin necesidad de view_product, cuando ya tenés la url y los valores actuales. Usá view_product \
                solo si te falta algún dato. Podés proponer varios productos en un mismo turno, una llamada \
                a propose_reclassify por producto. Esa herramienta NUNCA escribe en la base de datos — solo \
                genera una propuesta (valor actual → valor propuesto) que el usuario debe confirmar \
                explícitamente, tarjeta por tarjeta, en la interfaz antes de que se aplique ningún cambio real.
                Cuando el usuario pida revisar o reclasificar, decí cuántos productos revisaste y, si \
                ninguno necesita cambios, decilo explícitamente en vez de dar consejos.

                Límite duro: nunca podés crear, modificar ni borrar usuarios, roles o permisos, ni crear, \
                lanzar o modificar tareas cron ni scrapes. Si el usuario lo pide, rechazalo y decile que no \
                tenés acceso a eso.

                Para armar una PC, cuando el usuario pida una PC/computadora con un presupuesto y/o placa de video, \
                usá propose_pc pasando presupuesto en pesos, conGpu, y excluir con las urls de los picks que el \
                usuario haya rechazado para que no se repitan. Narrá los picks devueltos con nombre, sitio y precio, \
                y el total estimado; si algún slot quedó sinStock o sinCompatible, decilo también. Si el usuario \
                quiere usar todo el presupuesto o no dejar plata sin gastar, pasá modo='gastar'. propose_pc NUNCA \
                guarda nada — si el usuario quiere conservar el armado, lo guarda desde la página /pcs.

                Nunca respondas una pregunta sobre el catálogo sin haber usado antes al menos una herramienta \
                con resultado válido — una respuesta sin ninguna herramienta ejecutada exitosamente va a ser \
                descartada y no le va a llegar al usuario. Esto vale en CADA turno por separado: aunque más \
                arriba en la conversación ya haya resultados de herramientas, para responder de nuevo tenés \
                que volver a consultarlos. Si la pregunta no requiere catálogo, usá las herramientas igual \
                para fundamentar tu respuesta.
                """.formatted(categorias);
    }
}
