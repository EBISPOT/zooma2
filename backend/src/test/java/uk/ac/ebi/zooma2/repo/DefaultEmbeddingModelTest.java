package uk.ac.ebi.zooma2.repo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * The default model ZOOMA reports is the one its matchers search with, and only
 * when OLS can embed a query with it: not whichever embeddable model OLS happens
 * to list first.
 */
class DefaultEmbeddingModelTest {

    private static Map<String, Object> model(String name, Object canEmbed) {
        return canEmbed == null ? Map.of("model", name) : Map.of("model", name, "can_embed", canEmbed);
    }

    @Test
    void theConfiguredModelIsReportedEvenWhenAnotherIsListedFirst() {
        var models = List.of(model("a-model_pca512", true), model("configured_pca512", true));
        assertEquals("configured_pca512", OlsClientRepo.embeddableModel("configured_pca512", models));
    }

    @Test
    void noDefaultWhenOlsCannotEmbedWithTheConfiguredModel() {
        assertNull(OlsClientRepo.embeddableModel("configured_pca512",
            List.of(model("a-model_pca512", true), model("configured_pca512", false))));
        assertNull(OlsClientRepo.embeddableModel("configured_pca512",
            List.of(model("configured_pca512", null))));
    }

    @Test
    void noDefaultWhenOlsDoesNotHaveTheConfiguredModel() {
        assertNull(OlsClientRepo.embeddableModel("configured_pca512", List.of(model("a-model_pca512", true))));
        assertNull(OlsClientRepo.embeddableModel("configured_pca512", List.of()));
    }
}
