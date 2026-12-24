package berny.client.staff;

import java.util.Optional;
import java.util.regex.*;

/** Estrategia por servidor. Fuentes: TAB, entidades cargadas y mensajes de sistema. */
public class ServerAdapter {
    static final String DEFAULT_LEAVE = "^(?<name>\\w{1,16}) left the game$";
    private static final Pattern OTHER_LEAVES =
        Pattern.compile("^(?<name>\\w{1,16}) (has left( the game)?|quit|disconnected|logged out)\\.?$", Pattern.CASE_INSENSITIVE);
    public String leaveRegex = DEFAULT_LEAVE;
    public boolean sendsLeave = false;      // se activa solo al ver un mensaje de salida
    public boolean unlistedCounts = true;   // desactivar si el servidor usa entradas ocultas para otras cosas

    public Optional<String> leftPlayer(String message) {
        Pattern p;
        try { p = Pattern.compile(leaveRegex); } catch (PatternSyntaxException e) { p = Pattern.compile(DEFAULT_LEAVE); }
        String text = TextNormalizer.clean(message);
        Matcher m = p.matcher(text);
        if (!m.matches() && leaveRegex.equals(DEFAULT_LEAVE)) m = OTHER_LEAVES.matcher(text);
        if (!m.matches()) return Optional.empty();
        try { return Optional.ofNullable(m.group("name")); } catch (IllegalArgumentException e) { return Optional.empty(); }
    }

    public String limitations() {
        return "No detecta un vanish que quite TAB y entidad y envie una salida falsa. Los NPC pueden dar falsos positivos.";
    }
}
