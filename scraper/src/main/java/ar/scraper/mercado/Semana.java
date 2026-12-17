package ar.scraper.mercado;

import java.time.LocalDate;

public record Semana(LocalDate fin, int comparables, double subenPct, double bajanPct) {}
