package llg.sensorial;

import java.util.Objects;
import java.util.Optional;

/** Stateless simulation-side calculation; only the returned perception is passed to the listener. */
public final class AuditoryPerception {
    private AuditoryPerception() {}

    public static Optional<HeardSpeech> perceive(
            String wording,
            double speakerX, double speakerY, double speakerZ,
            double listenerX, double listenerY, double listenerZ) {
        return perceive(wording, speakerX, speakerY, speakerZ, listenerX, listenerY, listenerZ, 30);
    }

    public static Optional<HeardSpeech> perceive(
            String wording,
            double speakerX, double speakerY, double speakerZ,
            double listenerX, double listenerY, double listenerZ,
            double ambientNoise) {
        Objects.requireNonNull(wording, "wording");
        if (!Double.isFinite(ambientNoise) || ambientNoise < 20 || ambientNoise > 40) {
            throw new IllegalArgumentException("Ambient noise must be between 20 and 40 dBA");
        }
        for (double coordinate : new double[] {speakerX, speakerY, speakerZ, listenerX, listenerY, listenerZ}) {
            if (!Double.isFinite(coordinate)) {
                throw new IllegalArgumentException("Coordinates must be finite");
            }
        }
        double distance = Math.max(0.001, Math.hypot(
                Math.hypot(speakerX - listenerX, speakerY - listenerY), speakerZ - listenerZ));
        double hearingLimit = Math.pow(10, (60 - ambientNoise) / 20);
        if (distance > Math.nextUp(hearingLimit)) {
            return Optional.empty();
        }
        double margin = 22 - 0.4 * ambientNoise;
        double wordingLimit = Math.pow(10, (60 - ambientNoise - margin) / 20);
        return Optional.of(new HeardSpeech(distance <= Math.nextUp(wordingLimit)
                ? Optional.of(wording) : Optional.empty()));
    }
}
