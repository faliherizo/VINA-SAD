package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotProvenanceQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Licence;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProvenanceQuestionnaire;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("Provenance des questionnaires sur PostgreSQL")
class DepotProvenanceQuestionnairesSurPostgresTest extends SurPostgresReel {

    @Autowired
    private DepotProvenanceQuestionnaires depot;

    private IdentifiantEtablissement etablissement;

    @BeforeEach
    void inscrireLEtablissement() {
        etablissement = nouvelEtablissement();
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement e) {
        return new ContexteAutorisation("test.provenance", e, Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));
    }

    @Test
    @DisplayName("une provenance sous licence confirmée se relit à l'identique")
    void allerRetourComplet() {
        Instant confirme = Instant.now().truncatedTo(ChronoUnit.MICROS);
        depot.enregistrer(new ProvenanceQuestionnaire("KCCQ-12", etablissement, Licence.SOUS_LICENCE,
                "Détenteur des droits", "Licence n° 42", "pilote.qualite", confirme));

        ProvenanceQuestionnaire relue =
                depot.provenanceDe(contexte(etablissement), "KCCQ-12").orElseThrow();

        assertThat(relue.etablissement()).isEqualTo(etablissement);
        assertThat(relue.licence()).isEqualTo(Licence.SOUS_LICENCE);
        assertThat(relue.source()).isEqualTo("Détenteur des droits");
        assertThat(relue.reference()).isEqualTo("Licence n° 42");
        assertThat(relue.confirmePar()).isEqualTo("pilote.qualite");
        assertThat(relue.confirmeA()).isEqualTo(confirme);
    }

    @Test
    @DisplayName("réenregistrer remplace la provenance existante au lieu d'en créer une seconde")
    void miseAJour() {
        depot.enregistrer(ProvenanceQuestionnaire.redigeSurPlace("Q-MAJ", etablissement));
        depot.enregistrer(new ProvenanceQuestionnaire("Q-MAJ", etablissement, Licence.A_ETABLIR,
                null, null, null, null));

        assertThat(depot.toutes(contexte(etablissement)))
                .filteredOn(p -> p.code().equals("Q-MAJ"))
                .singleElement()
                .extracting(ProvenanceQuestionnaire::licence)
                .isEqualTo(Licence.A_ETABLIR);
    }

    @Test
    @DisplayName("la liste est triée par code et ne contient que l'établissement du contexte")
    void cloisonneeEtTriee() {
        IdentifiantEtablissement autre = nouvelEtablissement();
        depot.enregistrer(ProvenanceQuestionnaire.redigeSurPlace("Q-B", etablissement));
        depot.enregistrer(ProvenanceQuestionnaire.redigeSurPlace("Q-A", etablissement));
        depot.enregistrer(ProvenanceQuestionnaire.redigeSurPlace("Q-A", autre));

        assertThat(depot.toutes(contexte(etablissement)))
                .extracting(ProvenanceQuestionnaire::code)
                .containsExactly("Q-A", "Q-B");
        assertThat(depot.toutes(contexte(etablissement)))
                .allMatch(p -> p.etablissement().equals(etablissement));
    }

    @Test
    @DisplayName("un autre établissement ne lit pas la provenance, même avec le même code")
    void autreEtablissement() {
        IdentifiantEtablissement autre = nouvelEtablissement();
        depot.enregistrer(ProvenanceQuestionnaire.redigeSurPlace("Q-PRIVE", etablissement));

        assertThat(depot.provenanceDe(contexte(autre), "Q-PRIVE")).isEmpty();
    }
}
