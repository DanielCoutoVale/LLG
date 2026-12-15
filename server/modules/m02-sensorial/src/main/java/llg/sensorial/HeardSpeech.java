package llg.sensorial;

import java.util.Objects;
import java.util.Optional;

/** An auditory perception; recognisable wording is not necessarily understood. */
public record HeardSpeech(Optional<String> wording) {
    public HeardSpeech {
        Objects.requireNonNull(wording, "wording");
    }
}
