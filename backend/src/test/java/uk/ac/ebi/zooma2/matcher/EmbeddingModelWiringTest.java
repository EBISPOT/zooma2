package uk.ac.ebi.zooma2.matcher;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.Test;

import uk.ac.ebi.zooma2.ZoomaConfig;
import uk.ac.ebi.zooma2.model.Annotation;
import uk.ac.ebi.zooma2.model.Filter;
import uk.ac.ebi.zooma2.model.OlsTerm;
import uk.ac.ebi.zooma2.repo.OlsClientRepo;

/**
 * Both embedding calls go to OLS with the one configured model, and the
 * provenance of what they find names it: the text search and the similar-class
 * expansion feed the same ranking, so they must not drift onto different models.
 */
class EmbeddingModelWiringTest {

    private static OlsTerm term(String iri, String ontology, double score) {
        OlsTerm t = new OlsTerm();
        t.iri = iri;
        t.ontology_name = ontology;
        t.label = "label of " + iri;
        t.score = score;
        return t;
    }

    @Test
    void theTextSearchUsesTheConfiguredModel() {
        List<String> asked = new ArrayList<>();
        OlsClientRepo stub = new OlsClientRepo() {
            @Override
            public Collection<OlsTerm> findByEmbeddingSearch(String q, String model, String ontologyId, int size, int timeoutMs) {
                asked.add(model);
                return List.of(term("http://example.org/A", "efo", 0.95));
            }
        };

        List<Annotation> out = new OlsEmbeddingMatcher(stub, 0.7, 100, 10, 1000)
            .findMatches(new MatchContext("query", null, null, "a-model-the-caller-asked-for"));

        assertEquals(List.of(ZoomaConfig.olsEmbeddingModel()), asked);
        assertEquals(ZoomaConfig.olsEmbeddingModel(), out.get(0).mappingProvenance.get(0).model);
    }

    @Test
    void theSimilarClassExpansionUsesTheConfiguredModel() {
        List<String> asked = new ArrayList<>();
        OlsClientRepo stub = new OlsClientRepo() {
            @Override
            public List<OlsTerm> findSimilarTerms(String termIri, String model, int size, int timeoutMs) {
                asked.add(model);
                return List.of(term("http://example.org/B", "efo", 0.95));
            }
        };
        Annotation seed = new Annotation();
        seed.annotatedProperty = new Annotation.AnnotatedProperty();
        seed.annotatedProperty.propertyValue = "query";
        seed.semanticTags = List.of("http://example.org/A");
        seed.confidence = 1.0;
        seed.provenance = new Annotation.Provenance();
        seed.provenance.source = new Annotation.Source();
        seed.provenance.source.name = "mondo";
        seed.provenance.evidence = "OLS_LEXICAL";
        MatchContext context = new MatchContext("query", null, Filter.fromLists(null, null, List.of("efo"), false), "a-model-the-caller-asked-for")
            .withPreviousResults(List.of(seed));

        List<Annotation> out = new OlsEmbeddingSimilarMatcher(stub, null, 0.7).findMatches(context);

        assertEquals(List.of(ZoomaConfig.olsEmbeddingModel()), asked);
        var steps = out.get(0).mappingProvenance;
        assertEquals(ZoomaConfig.olsEmbeddingModel(), steps.get(steps.size() - 1).model);
    }
}
