package uk.ac.ebi.zooma2.repo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;

import uk.ac.ebi.zooma2.model.OlsTerm;

/**
 * A term read from an OLS search response must carry its synonyms, or the
 * lexical matcher cannot tell that a query equals one: "heart attack" is a
 * synonym of EFO's myocardial infarction (MONDO:0005068), and without it the
 * term scored as a weak fuzzy hit.
 */
class SearchResultSynonymsTest {

    private static OlsTerm termFrom(String json) {
        return new OlsClientRepo().olsTermFromEntity(JsonParser.parseString(json).getAsJsonObject());
    }

    @Test
    void v2SynonymsAreReadWhetherPlainOrCarryingAxioms() {
        // The shape of an element of /api/v2/entities?search=heart+attack&ontologyId=efo
        OlsTerm term = termFrom("""
            {
              "iri": "http://purl.obolibrary.org/obo/MONDO_0005068",
              "ontologyId": "efo",
              "shortForm": "MONDO_0005068",
              "label": ["myocardial infarction"],
              "isObsolete": false,
              "synonym": [
                "MI, myocardial infarction",
                {"type": ["reification"], "value": "MI",
                 "axioms": [{"http://www.geneontology.org/formats/oboInOwl#hasDbXref": "NCIT:C27996"}]},
                {"type": ["reification"], "value": "heart attack",
                 "axioms": [{"http://www.geneontology.org/formats/oboInOwl#hasDbXref": "DOID:5844"}]}
              ]
            }
            """);

        assertEquals("myocardial infarction", term.label);
        assertEquals("efo", term.ontology_name);
        assertEquals(List.of("MI, myocardial infarction", "MI", "heart attack"), term.synonyms);
    }

    @Test
    void v1SynonymsAreStillRead() {
        OlsTerm term = termFrom("""
            {"iri": "http://example.org/A", "ontology_name": "efo", "short_form": "A_1",
             "label": "a term", "synonyms": ["another name"]}
            """);

        assertEquals(List.of("another name"), term.synonyms);
    }

    @Test
    void aTermWithoutSynonymsHasNone() {
        assertNull(termFrom("{\"iri\": \"http://example.org/A\", \"label\": [\"a term\"]}").synonyms);
        assertNull(termFrom("{\"iri\": \"http://example.org/A\", \"label\": [\"a term\"], \"synonym\": []}").synonyms);
    }
}
