package uk.ac.ebi.zooma2;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The OLS embedding model is one setting ({@code ols_embedding.model}) with a
 * built-in default, so a config.json written before the setting existed keeps
 * working.
 */
class EmbeddingModelSettingTest {

    private static ZoomaConfig configNaming(String model) {
        ZoomaConfig config = new ZoomaConfig();
        config.ols_embedding = new ZoomaConfig.OlsEmbeddingConfig();
        config.ols_embedding.model = model;
        return config;
    }

    @Test
    void theConfiguredModelIsUsed() {
        assertEquals("some-other-model_pca512", ZoomaConfig.olsEmbeddingModelOf(configNaming("  some-other-model_pca512 ")));
    }

    @Test
    void withoutTheSettingTheBuiltInDefaultApplies() {
        assertEquals(ZoomaConfig.DEFAULT_OLS_EMBEDDING_MODEL, ZoomaConfig.olsEmbeddingModelOf(configNaming(null)));
        assertEquals(ZoomaConfig.DEFAULT_OLS_EMBEDDING_MODEL, ZoomaConfig.olsEmbeddingModelOf(configNaming("  ")));
        assertEquals(ZoomaConfig.DEFAULT_OLS_EMBEDDING_MODEL, ZoomaConfig.olsEmbeddingModelOf(new ZoomaConfig()));
        assertEquals(ZoomaConfig.DEFAULT_OLS_EMBEDDING_MODEL, ZoomaConfig.olsEmbeddingModelOf(null));
    }
}
