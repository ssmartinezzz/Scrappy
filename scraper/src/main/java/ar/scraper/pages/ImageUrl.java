package ar.scraper.pages;

import org.apache.commons.lang3.StringUtils;

import java.util.regex.Pattern;

final class ImageUrl {

    private ImageUrl() {}

    static String absolutize(String raw, String baseUrl) {
        if (raw == null) return "";
        String src = raw.trim();
        if (src.isEmpty()) return "";

        if (src.startsWith("http://") || src.startsWith("https://")) return src;
        if (src.startsWith("//")) return "https:" + src;

        if (StringUtils.isBlank(baseUrl)) return "";
        return baseUrl.replaceAll("/+$", "") + "/" + src.replaceAll("^/+", "");
    }

    static String primera(Pattern img, String card, String baseUrl) {
        var m = img.matcher(card);
        return m.find() ? absolutize(m.group(1), baseUrl) : "";
    }
}
