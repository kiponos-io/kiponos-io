package io.kiponos.examples.hierarchy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FeatureCheckoutTest {
    @Test
    void featureProfileReadsFlattenedParents() {
        FeatureCheckout view = FeatureCheckout.of(
                FeatureCheckout.FEATURE_HOST,
                Integer.toString(FeatureCheckout.FEATURE_PORT),
                FeatureCheckout.FEATURE_LEVEL);
        assertEquals("stage.db", view.host());
        assertEquals(5433, view.port());
        assertEquals("debug", view.logLevel());
    }

    @Test
    void blankValuesUseFallbacks() {
        FeatureCheckout view = FeatureCheckout.of("  ", null, "");
        assertEquals("localhost", view.host());
        assertEquals(5432, view.port());
        assertEquals("info", view.logLevel());
    }

    @Test
    void surroundingSpaceIsTrimmed() {
        FeatureCheckout view = FeatureCheckout.of(" stage.db ", " 5433 ", " debug ");
        assertEquals("stage.db", view.host());
        assertEquals(5433, view.port());
        assertEquals("debug", view.logLevel());
    }

    @Test
    void aNonNumericPortFailsClosed() {
        assertThrows(NumberFormatException.class,
                () -> FeatureCheckout.of("stage.db", "stage-port", "debug"));
    }
}
