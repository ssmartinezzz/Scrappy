package ar.scraper.tipoproducto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.Predicate;

public record ClaveDeTipo(String marca, SortedSet<String> palabras, List<String> facetas) {

    private static final String SEPARADOR_DE_PARTES = "|";
    private static final String SEPARADOR_DE_PALABRAS = ",";
    private static final double MINIMO_DE_SOLAPAMIENTO = 0.66;

    public ClaveDeTipo {
        palabras = Collections.unmodifiableSortedSet(new TreeSet<>(palabras));
        facetas = List.copyOf(facetas);
    }

    public static ClaveDeTipo parsear(String clave) {
        String[] partes = clave.split("\\|", -1);
        SortedSet<String> palabras = new TreeSet<>();
        if (partes.length > 1) {
            for (String w : partes[1].split(SEPARADOR_DE_PALABRAS)) {
                if (!w.isEmpty()) palabras.add(w);
            }
        }
        List<String> facetas = new ArrayList<>();
        for (int i = 2; i < partes.length; i++) facetas.add(partes[i]);
        return new ClaveDeTipo(partes[0], palabras, facetas);
    }

    public String texto() {
        List<String> partes = new ArrayList<>();
        partes.add(marca);
        partes.add(String.join(SEPARADOR_DE_PALABRAS, palabras));
        partes.addAll(facetas);
        return String.join(SEPARADOR_DE_PARTES, partes);
    }

    public int riqueza() {
        return palabras.size() + (int) facetas.stream().filter(f -> !f.isEmpty()).count();
    }

    public boolean compatible(ClaveDeTipo otra, Predicate<String> esVariante) {
        if (!Objects.equals(marca, otra.marca) || facetas.size() != otra.facetas.size()) return false;
        for (int i = 0; i < facetas.size(); i++) {
            String a = facetas.get(i);
            String b = otra.facetas.get(i);
            if (!a.isEmpty() && !b.isEmpty() && !a.equals(b)) return false;
        }
        SortedSet<String> diferencia = new TreeSet<>(palabras);
        diferencia.addAll(otra.palabras);
        diferencia.removeAll(interseccion(otra));
        if (!palabras.isEmpty() && !otra.palabras.isEmpty() && !ancla(interseccion(otra), esVariante)) return false;
        boolean contenida = palabras.containsAll(otra.palabras) || otra.palabras.containsAll(palabras);
        if (!contenida && (diferencia.stream().anyMatch(ClaveDeTipo::conDigito) || !solapamientoSuficiente(otra))) return false;
        return diferencia.stream().noneMatch(esVariante);
    }

    public ClaveDeTipo fusionar(ClaveDeTipo otra) {
        SortedSet<String> union = new TreeSet<>(palabras);
        union.addAll(otra.palabras);
        List<String> rellenas = new ArrayList<>();
        for (int i = 0; i < facetas.size(); i++) {
            rellenas.add(facetas.get(i).isEmpty() ? otra.facetas.get(i) : facetas.get(i));
        }
        return new ClaveDeTipo(marca, union, rellenas);
    }

    private static boolean ancla(SortedSet<String> comun, Predicate<String> esVariante) {
        return comun.size() >= 2 || comun.stream().anyMatch(w -> conDigito(w) && !esVariante.test(w));
    }

    private boolean solapamientoSuficiente(ClaveDeTipo otra) {
        int menor = Math.min(palabras.size(), otra.palabras.size());
        return interseccion(otra).size() >= MINIMO_DE_SOLAPAMIENTO * menor;
    }

    private static boolean conDigito(String palabra) {
        return palabra.chars().anyMatch(Character::isDigit);
    }

    private SortedSet<String> interseccion(ClaveDeTipo otra) {
        SortedSet<String> comun = new TreeSet<>(palabras);
        comun.retainAll(otra.palabras);
        return comun;
    }
}
