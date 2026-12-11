package llg.world;

import java.util.Objects;
import java.util.UUID;

public record MaterialBeing(UUID id) {
    public MaterialBeing {
        Objects.requireNonNull(id, "id");
    }

    public MaterialBeing() {
        this(UUID.randomUUID());
    }
}
