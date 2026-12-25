package berny.client.staff;

import java.text.Normalizer;

public final class TextNormalizer {
    /** Quita codigos de color y normaliza letras decorativas compatibles (NFKC). */
    public static String clean(String s) {
        return Normalizer.normalize(s.replaceAll("§.", ""), Normalizer.Form.NFKC).trim();
    }
}
