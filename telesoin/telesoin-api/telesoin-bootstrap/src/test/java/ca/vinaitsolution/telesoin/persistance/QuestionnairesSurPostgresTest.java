package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.RegleReponse;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.infrastructure.persistance.Repositories;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Rédaction, publication et réponse aux questionnaires, sur PostgreSQL.
 *
 * <p>Ce qui compte ici est ce qui ne survit pas forcément à un aller-retour en base : la condition
 * d'affichage d'une question et les règles sur réponse d'une version publiée. Une règle perdue à la
 * relecture ne déclencherait plus aucune tâche, sans erreur visible.
 */
@DisplayName("Questionnaires sur PostgreSQL")
class QuestionnairesSurPostgresTest extends SurPostgresReel {

    @Autowired
    private DepotRedactionQuestionnaires redaction;

    @Autowired
    private DepotQuestionnaires questionnaires;

    @Autowired
    private Repositories.QuestionnaireBrouillonRepository brouillonsJpa;

    @Autowired
    private TransactionTemplate transaction;

    private IdentifiantEtablissement etablissement;
    private ContexteAutorisation contexte;
    /** Les versions publiées ne sont pas cloisonnées : un code unique isole chaque essai. */
    private final String code = "Q" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement();
        contexte = new ContexteAutorisation("pilote", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));
    }

    private static List<Question> questionsAvecCondition() {
        return List.of(
                Question.ouiNon("ESSOUFFLE", "Êtes-vous essoufflé?", true),
                new Question("INTENSITE", "Intensité", "De 1 à 3", TypeQuestion.CHOIX_UNIQUE,
                        List.of(new Choix("LEGER", "Léger"), new Choix("FORT", "Fort")), false,
                        new ConditionAffichage("ESSOUFFLE", Set.of("OUI"))));
    }

    @Test
    @DisplayName("un brouillon se relit avec ses choix codés et sa condition d'affichage")
    void brouillonAllerRetour() {
        BrouillonQuestionnaire brouillon =
                BrouillonQuestionnaire.creer(code, etablissement, "Dyspnée", "pilote", t0);
        brouillon.definirLesQuestions(questionsAvecCondition(), "pilote", t0);
        redaction.enregistrerBrouillon(brouillon);

        BrouillonQuestionnaire relu = redaction.brouillon(contexte, code).orElseThrow();

        assertThat(relu.titre()).isEqualTo("Dyspnée");
        Question intensite = relu.questions().get(1);
        assertThat(intensite.choix()).containsExactly(new Choix("LEGER", "Léger"),
                new Choix("FORT", "Fort"));
        assertThat(intensite.conditionEventuelle()).contains(
                new ConditionAffichage("ESSOUFFLE", Set.of("OUI")));
        assertThat(relu.questions().getFirst().conditionEventuelle()).isEmpty();
        assertThat(redaction.brouillons(contexte, new Pagination(0, 10)).elements())
                .extracting(BrouillonQuestionnaire::code).contains(code);
    }

    @Test
    @DisplayName("un choix enregistré avant la distinction code/libellé se relit par son libellé")
    void choixAncienFormat() {
        BrouillonQuestionnaire brouillon =
                BrouillonQuestionnaire.creer(code, etablissement, "Ancien", "pilote", t0);
        brouillon.definirLesQuestions(questionsAvecCondition(), "pilote", t0);
        redaction.enregistrerBrouillon(brouillon);
        // Donnée historique : options sérialisées sans séparateur de code.
        transaction.executeWithoutResult(statut -> brouillonsJpa.findAll().stream()
                .filter(b -> b.getCode().equals(code))
                .forEach(b -> {
                    // Séparateur d'options (caractère 31) sans séparateur de code (caractère 30).
                    b.getQuestions().get(1).setChoix("Léger" + (char) 31 + "Fort");
                    brouillonsJpa.save(b);
                }));

        Question relue = redaction.brouillon(contexte, code).orElseThrow().questions().get(1);

        assertThat(relue.choix()).containsExactly(Choix.depuisLeLibelle("Léger"),
                Choix.depuisLeLibelle("Fort"));
    }

    @Test
    @DisplayName("une version publiée garde ses règles sur réponse et ses conditions")
    void publicationAvecRegles() {
        assertThat(redaction.prochainNumeroDeVersion(contexte, code)).isEqualTo(1);
        RegleReponse regle = new RegleReponse("APPELER", "INTENSITE", Set.of("FORT", "LEGER"),
                "Rappeler l'usager", Duration.ofHours(4));
        redaction.publier(contexte, new VersionQuestionnaire(code, 1, "Dyspnée",
                questionsAvecCondition(), List.of(regle), t0.minusSeconds(5)));

        VersionQuestionnaire enVigueur = questionnaires.versionEnVigueur(code, t0).orElseThrow();

        assertThat(enVigueur.regles()).singleElement().satisfies(relue -> {
            assertThat(relue.codeQuestion()).isEqualTo("INTENSITE");
            assertThat(relue.valeursDeclenchantes()).containsExactlyInAnyOrder("FORT", "LEGER");
            assertThat(relue.consigne()).isEqualTo("Rappeler l'usager");
            assertThat(relue.delai()).isEqualTo(Duration.ofHours(4));
        });
        assertThat(enVigueur.questions().get(1).conditionEventuelle())
                .contains(new ConditionAffichage("ESSOUFFLE", Set.of("OUI")));
        assertThat(redaction.prochainNumeroDeVersion(contexte, code)).isEqualTo(2);
        assertThat(redaction.versions(contexte, code)).extracting(VersionQuestionnaire::numeroVersion)
                .containsExactly(1);
        assertThat(questionnaires.versionEnVigueur(code, t0.minus(Duration.ofDays(1)))).isEmpty();
    }

    @Test
    @DisplayName("une réponse se relit à l'identique et reste dans son établissement")
    void reponseAllerRetour() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        ReponseQuestionnaire reponse = new ReponseQuestionnaire(UUID.randomUUID(), usager,
                etablissement, code, 1, t0, "louise.tremblay", ModeCollecte.SAISIE_USAGER,
                Map.of("ESSOUFFLE", "OUI", "INTENSITE", "FORT"));
        questionnaires.enregistrerReponse(reponse);

        assertThat(questionnaires.reponsesDe(contexte, usager, 10)).containsExactly(reponse);
        ContexteAutorisation autre = new ContexteAutorisation("x", nouvelEtablissement(), Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
        assertThat(questionnaires.reponsesDe(autre, usager, 10)).isEmpty();
    }
}
