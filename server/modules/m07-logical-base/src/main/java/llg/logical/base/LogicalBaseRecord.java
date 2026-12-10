package llg.logical.base;

/** Opaque record owned by this module; its content is not interpreted by persistence. */
public record LogicalBaseRecord(String id, String content) {
    public LogicalBaseRecord {
        if (id == null || id.isEmpty()) throw new IllegalArgumentException("id must not be empty");
        if (content == null) throw new IllegalArgumentException("content must not be null");
    }
}
