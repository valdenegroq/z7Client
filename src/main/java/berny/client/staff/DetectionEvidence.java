package berny.client.staff;

import java.util.List;

/** confidence = numero de fuentes independientes (0 a 3), no una probabilidad. */
public record DetectionEvidence(String player, List<Type> types, List<Source> sources, long time,
                                int confidence, Status previous, Status current) {
    public enum Source { TAB, ENTITY, CHAT }
    public enum Type {
        TAB_UNLISTED(Source.TAB), ENTITY_PRESENT(Source.ENTITY), LEFT_WITHOUT_MESSAGE(Source.CHAT);
        public final Source source;
        Type(Source s) { source = s; }
    }
}
