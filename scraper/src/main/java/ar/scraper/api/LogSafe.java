package ar.scraper.api;

public final class LogSafe {

    private static final int MAX = 120;

    private LogSafe() {
    }

    public static String of(String valor) {
        if (valor == null) {
            return "null";
        }
        String recortado = valor.length() > MAX ? valor.substring(0, MAX) + "…" : valor;
        StringBuilder sb = new StringBuilder(recortado.length());
        for (int i = 0; i < recortado.length(); i++) {
            char c = recortado.charAt(i);
            sb.append(c < 0x20 || c == 0x7f ? '␢' : c);
        }
        return sb.toString();
    }
}
