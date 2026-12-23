package ar.scraper.pcs;

import org.apache.commons.lang3.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public record CambioDeParte(Map<String, String> fijar, String excluirSocket) {

    public static final CambioDeParte NINGUNO = new CambioDeParte(Map.of(), "");

    private static final Set<String> SLOTS = Set.of("mother", "cpu", "cooler", "ram", "gabinete", "fuente", "gpu",
            "almacenamiento", "sistema", "datos", "minipc");
    private static final Pattern SOCKET = Pattern.compile("[A-Z0-9-]{2,12}");

    public static CambioDeParte parse(List<String> fijar, String excluirSocket) {
        Map<String, String> fijas = new LinkedHashMap<>();
        for (String par : fijar) {
            String slot = StringUtils.substringBefore(par, ":").strip();
            String url = StringUtils.substringAfter(par, ":").strip();
            if (!SLOTS.contains(slot) || url.isEmpty()) {
                throw new IllegalArgumentException("fijar inválido, se espera slot:url: " + par);
            }
            if (fijas.put(slot, url) != null) {
                throw new IllegalArgumentException("fijar repite el slot " + slot);
            }
        }
        String socket = StringUtils.defaultString(excluirSocket).strip().toUpperCase(Locale.ROOT);
        if (!socket.isEmpty() && !SOCKET.matcher(socket).matches()) {
            throw new IllegalArgumentException("excluirSocket inválido: " + excluirSocket);
        }
        return fijas.isEmpty() && socket.isEmpty() ? NINGUNO : new CambioDeParte(fijas, socket);
    }

    public boolean pedido() {
        return !fijar.isEmpty() || !excluirSocket.isEmpty();
    }

    boolean fija(String slot) {
        return fijar.containsKey(slot);
    }
}
