package ca.vinaitsolution.telesoin.domain.bdd.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.SerieDeQuestions;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.Arrays;

/**
 * Étapes de « Formulaires de départ du SAD » (US-566, CE-01 à CE-04, ADR-0180) : la série insérée telle que le
 * catalogue la déclare, et la règle de publication du domaine.
 */
public class EtapesDesFormulairesDeDepartDuSad {

    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");

    private BrouillonQuestionnaire brouillon;
    private VersionQuestionnaire publiee;
    private Throwable refus;

    @Etantdonné("un brouillon de formulaire vide")
    public void brouillonVide() {
        brouillon = BrouillonQuestionnaire.creer("FORMULAIRE-SAD", new IdentifiantEtablissement("SQ-GIM"),
                "Formulaire du SAD", "pilote.clinique", MAINTENANT);
    }

    @Quand("on y insère la série {string}")
    public void inserer(String code) {
        brouillon.definirLesQuestions(SerieDeQuestions.parCode(code).orElseThrow().questions(), "pilote.clinique",
                MAINTENANT);
    }

    @Et("on le destine à l'intervenant")
    public void destinerALIntervenant() {
        brouillon.destiner(Destination.INTERVENANT, "pilote.clinique", MAINTENANT);
    }

    @Et("on le publie")
    public void publier() {
        refus = catchThrowable(() -> publiee = brouillon.publier(1, MAINTENANT));
    }

    @Alors("le formulaire pose, dans l'ordre, {string}")
    public void questions(String codes) {
        assertThat(brouillon.questions()).extracting(Question::code)
                .containsExactlyElementsOf(Arrays.stream(codes.split(",")).map(String::trim).toList());
    }

    @Alors("la publication est refusée : {string}")
    public void refusee(String extrait) {
        assertThat(refus).hasMessageContaining(extrait);
    }

    @Alors("la version {int} est publiée pour l'intervenant")
    public void publieePourLIntervenant(int numero) {
        assertThat(refus).isNull();
        assertThat(publiee.numeroVersion()).isEqualTo(numero);
        assertThat(publiee.destination()).isEqualTo(Destination.INTERVENANT);
    }
}
