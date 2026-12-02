package uk.ac.ebi.zooma2;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;

public class ZoomaConfig {

    public static final String CONFIG_PATH = System.getenv().getOrDefault("ZOOMA2_CONFIG_PATH", "config.json");
    public static final String DEFAULT_OLS_URL = "https://www.ebi.ac.uk/ols4";
    /** The OLS embedding model used when config.json names none ({@code ols_embedding.model}). */
    public static final String DEFAULT_OLS_EMBEDDING_MODEL = "harrier-oss-v1-27b_pca512";

    public static volatile ZoomaConfig config = loadConfig();

    static ZoomaConfig loadConfig() {
        Gson gson = new Gson();
        try (Reader reader = openConfigReader()) {
            return gson.fromJson(reader, ZoomaConfig.class);
        } catch (JsonSyntaxException e) {
            throw new RuntimeException("Invalid JSON in config file: " + CONFIG_PATH, e);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load config: " + CONFIG_PATH, e);
        }
    }

    private static Reader openConfigReader() throws IOException {
        if (CONFIG_PATH.startsWith("http://")) {
            throw new IOException("Remote config URLs must use HTTPS: " + CONFIG_PATH);
        }
        if (isRemoteConfigPath()) {
            HttpURLConnection connection = (HttpURLConnection) new URL(CONFIG_PATH).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            return new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8);
        }

        return Files.newBufferedReader(Paths.get(CONFIG_PATH), StandardCharsets.UTF_8);
    }

    private static boolean isRemoteConfigPath() {
        return CONFIG_PATH.startsWith("https://");
    }

    /**
     * Start a daemon thread that watches config.json for changes and reloads it.
     */
    public static void startConfigWatcher() {
        if (isRemoteConfigPath()) {
            System.err.println("Config watcher disabled for remote config URL: " + CONFIG_PATH);
            return;
        }

        Path configPath = Paths.get(CONFIG_PATH).toAbsolutePath();
        Path dir = configPath.getParent();
        Path fileName = configPath.getFileName();

        Thread watcher = new Thread(() -> {
            try (WatchService ws = FileSystems.getDefault().newWatchService()) {
                dir.register(ws, StandardWatchEventKinds.ENTRY_MODIFY);
                while (true) {
                    WatchKey key = ws.take();
                    for (WatchEvent<?> event : key.pollEvents()) {
                        if (event.context() instanceof Path changed && changed.equals(fileName)) {
                            // Small delay — editors often write in multiple steps
                            Thread.sleep(500);
                            try {
                                config = loadConfig();
                                System.err.println("Config reloaded from " + CONFIG_PATH);
                            } catch (Exception e) {
                                System.err.println("Failed to reload config: " + e.getMessage());
                            }
                        }
                    }
                    key.reset();
                }
            } catch (IOException | InterruptedException e) {
                System.err.println("Config watcher stopped: " + e.getMessage());
            }
        }, "config-watcher");
        watcher.setDaemon(true);
        watcher.start();
    }

    public Map<String, String> prefix_map;
    public MappingConfig mapping;
    /** Ranking priors by property type (see {@link PropertyTypePrior}); the built-in table applies when absent. */
    public List<PropertyTypePrior> property_type_priors;
    public OlsLexicalConfig ols_lexical;
    public OlsEmbeddingConfig ols_embedding;
    public OxoConfig oxo;
    public List<OntologyPreset> ontology_presets;

    public static String getOlsUrl() {
        return System.getenv().getOrDefault("ZOOMA2_OLS_URL", DEFAULT_OLS_URL);
    }

    /**
     * The OLS embedding model behind every embedding call: the text search
     * ({@code llm_search}) and the similar-class expansion ({@code llm_similar}).
     * It is one setting because the two feed the same ranking and scores from
     * different models are not comparable. It must be a model the OLS at
     * {@link #getOlsUrl()} can embed a query with ({@code can_embed} in its
     * {@code /api/v2/llm_models}).
     *
     * <p>Read once, at first use, like the other {@code ols_embedding} settings:
     * the matchers and the status report must name the same model for the life
     * of the process, so a reloaded config.json changes it only after a restart.
     */
    public static String olsEmbeddingModel() {
        return OlsEmbeddingModel.NAME;
    }

    private static final class OlsEmbeddingModel {
        static final String NAME = olsEmbeddingModelOf(config);
    }

    /** {@code ols_embedding.model} of a config, or {@link #DEFAULT_OLS_EMBEDDING_MODEL} when it names none. */
    static String olsEmbeddingModelOf(ZoomaConfig config) {
        String model = config != null && config.ols_embedding != null ? config.ols_embedding.model : null;
        return model != null && !model.isBlank() ? model.trim() : DEFAULT_OLS_EMBEDDING_MODEL;
    }

    /**
     * "When the caller says the value is a {type}, prefer terms from {namespaces}":
     * a property type matches when every word of one of its {@code types} phrases
     * appears in the type and none of its {@code exclude} words does ("organism
     * part" is anatomy, not an organism).
     */
    public static class PropertyTypePrior {
        public List<String> types;
        public List<String> namespaces;
        public List<String> exclude;
    }

    public static class MappingConfig {
        /** Wall-clock budget per property and phase (shallow, deep); 0 disables. */
        public Integer time_budget_ms;
    }

    public static class OlsLexicalConfig {
        public Integer max_results;
        public Integer timeout_ms;
        public Integer max_concurrent_requests;
    }

    public static class OlsEmbeddingConfig {
        /** OLS embedding model to search with; {@link #DEFAULT_OLS_EMBEDDING_MODEL} when absent. */
        public String model;
        public Double min_similarity;
        public Integer max_deep_results;
        public Integer max_shallow_results;
        public Integer timeout_ms;
        public Integer max_concurrent_embedding_requests;
        public Integer max_concurrent_similar_requests;
        /** Most target ontologies the embedding search queries one by one (llm_search takes a single ontology per call). */
        public Integer max_scoped_ontologies;
    }

    public static class OxoConfig {
        public Boolean enabled;
    }

    public static class OntologyPreset {
        public String name;
        public String description;
        public List<String> ontologies;
        public Boolean include_obo_ontologies;
    }
}
