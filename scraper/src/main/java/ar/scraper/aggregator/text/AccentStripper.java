package ar.scraper.aggregator.text;

public final class AccentStripper {

    private AccentStripper() {}

    public static String strip(String s) {
        int n = s.length();

        int i = 0;
        while (i < n && sinAcento(s.charAt(i)) == SIN_MAPEO) i++;
        if (i == n) return s;

        StringBuilder sb = new StringBuilder(n);
        sb.append(s, 0, i);
        for (; i < n; i++) {
            char c = s.charAt(i);
            char base = sinAcento(c);
            sb.append(base == SIN_MAPEO ? c : base);
        }
        return sb.toString();
    }

    private static final char SIN_MAPEO = '\0';

    private static char sinAcento(char c) {
        return switch (c) {
            case 'á', 'à', 'ä' -> 'a';
            case 'é', 'è', 'ë' -> 'e';
            case 'í', 'ì', 'ï' -> 'i';
            case 'ó', 'ò', 'ö' -> 'o';
            case 'ú', 'ù', 'ü' -> 'u';
            case 'ñ'           -> 'n';
            default            -> SIN_MAPEO;
        };
    }
}
