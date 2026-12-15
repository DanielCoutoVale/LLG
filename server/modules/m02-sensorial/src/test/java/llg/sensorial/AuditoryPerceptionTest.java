package llg.sensorial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class AuditoryPerceptionTest {
    private static final String WORDING = "spoken words";

    @Test
    void listenersReceiveOnlyWhatTheyCanHear() {
        var near = perceive(0, 0, 0, 1, 0, 0, 30);
        var distant = perceive(0, 0, 0, 20, 0, 0, 30);
        var outOfRange = perceive(0, 0, 0, 40, 0, 0, 30);

        assertEquals(Optional.of(WORDING), near.orElseThrow().wording());
        var unrecognisable = distant.orElseThrow();
        assertEquals(Optional.empty(), unrecognisable.wording());
        assertFalse(unrecognisable.toString().contains(WORDING));
        assertTrue(outOfRange.isEmpty());
    }

    @Test
    void thresholdsFollowEquationsAtQuietEnvironmentExtremesAndDefault() {
        for (double noise : new double[] {20, 30, 40}) {
            double margin = 22 - 0.4 * noise;
            double wordingLimit = Math.pow(10, (60 - noise - margin) / 20);
            double hearingLimit = Math.pow(10, (60 - noise) / 20);

            assertEquals(Optional.of(WORDING), atDistance(wordingLimit - 0.001, noise).orElseThrow().wording());
            assertEquals(Optional.of(WORDING), atDistance(wordingLimit, noise).orElseThrow().wording());
            assertEquals(Optional.empty(), atDistance(wordingLimit + 0.001, noise).orElseThrow().wording());
            assertTrue(atDistance(hearingLimit - 0.001, noise).isPresent());
            assertTrue(atDistance(hearingLimit, noise).isPresent());
            assertTrue(atDistance(hearingLimit + 0.001, noise).isEmpty());
        }
    }

    @Test
    void usesThreeDimensionalMetreDistancesAndMillimetreDifferences() {
        assertEquals(Optional.of(WORDING), perceive(1, 2, 3, 7, 10, 3, 30).orElseThrow().wording());
        assertEquals(Optional.empty(), perceive(1, 2, 3, 7, 10, 3.001, 30).orElseThrow().wording());
        assertEquals(Optional.of(WORDING), atDistance(9.999, 30).orElseThrow().wording());
        assertEquals(Optional.empty(), atDistance(10.001, 30).orElseThrow().wording());
    }

    @Test
    void coincidentAndSubmillimetrePositionsRemainAudible() {
        assertEquals(Optional.of(WORDING), atDistance(0, 30).orElseThrow().wording());
        assertEquals(Optional.of(WORDING), atDistance(0.0005, 30).orElseThrow().wording());
    }

    @Test
    void defaultNoiseIsThirtyAndInvalidInputsAreRejected() {
        assertEquals(atDistance(20, 30), AuditoryPerception.perceive(
                WORDING, 0, 0, 0, 20, 0, 0));
        for (double noise : new double[] {19.999, 40.001, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> atDistance(1, noise));
        }
        assertThrows(IllegalArgumentException.class, () -> perceive(0, 0, 0, Double.NaN, 0, 0, 30));
        assertThrows(NullPointerException.class, () -> AuditoryPerception.perceive(null, 0, 0, 0, 1, 0, 0));
    }

    private static Optional<HeardSpeech> atDistance(double distance, double noise) {
        return perceive(0, 0, 0, distance, 0, 0, noise);
    }

    private static Optional<HeardSpeech> perceive(
            double sx, double sy, double sz, double lx, double ly, double lz, double noise) {
        return AuditoryPerception.perceive(WORDING, sx, sy, sz, lx, ly, lz, noise);
    }
}
