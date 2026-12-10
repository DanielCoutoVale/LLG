package llg.experiential.base;

/** Opaque record owned by this module; its content is not interpreted by persistence. */
public record ExperientialBaseRecord(String id, String content) {
    public ExperientialBaseRecord {
        if (id == null || id.isEmpty()) throw new IllegalArgumentException("id must not be empty");
        if (content == null) throw new IllegalArgumentException("content must not be null");
    }
}
