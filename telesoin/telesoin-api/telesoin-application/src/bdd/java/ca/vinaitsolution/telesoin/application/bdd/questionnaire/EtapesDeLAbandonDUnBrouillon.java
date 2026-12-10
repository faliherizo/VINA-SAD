package ca.vinaitsolution.telesoin.application.bdd.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.questionnaire.RedigerQuestionnaire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

/** Étapes de « Abandonner le brouillon d'un questionnaire jamais publié » (US-608, CE-01 à CE-03). */
public class EtapesDeLAbandonDUnBrouillon {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ContexteAutorisation PILOTAGE =
            new ContexteAutorisation("pilote.clinique", ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));
    private static final ContexteAutorisation INTERVENANTE =
            new ContexteAutorisation("inf.roy", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));

    private final RedigerQuestionnaire rediger = new RedigerQuestionnaire(new DepotsEnMemoire.RedactionQuestionnaires(),
            new DepotsEnMemoire.Provenances(), new ReferentielsDEssai().consultation(),
            Clock.fixed(Instant.parse("2026-12-10T15:00:00Z"), ZoneOffset.UTC));
    private RuntimeException refus;

    @Etantdonné("le brouillon de questionnaire {string}")
    public void brouillon(String code) {
        rediger.creer(PILOTAGE, new RedigerQuestionnaire.CommandeCreation(code, "Questionnaire " + code));
    }

    @Etantdonné("le questionnaire {string} publié en version 1")
    public void publie(String code) {
        brouillon(code);
        rediger.enregistrer(PILOTAGE, new RedigerQuestionnaire.CommandeRedaction(code, "Questionnaire " + code,
                List.of(new Question("TOUX", "Toussez-vous davantage ?", null, TypeQuestion.OUI_NON,
                        List.of(new Choix("OUI", "Oui"), new Choix("NON", "Non")), true, null))));
        rediger.publier(PILOTAGE, code);
    }

    @Quand("le pilotage abandonne le brouillon {string}")
    public void pilotageAbandonne(String code) {
        abandonner(PILOTAGE, code);
    }

    @Quand("une intervenante abandonne le brouillon {string}")
    public void intervenanteAbandonne(String code) {
        abandonner(INTERVENANTE, code);
    }

    @Alors("la liste des questionnaires ne contient pas {string}")
    public void absent(String code) {
        assertThat(codes()).doesNotContain(code);
    }

    @Alors("la liste des questionnaires contient {string}")
    public void present(String code) {
        assertThat(codes()).contains(code);
    }

    @Et("le code {string} peut servir à un nouveau brouillon")
    public void codeReemploye(String code) {
        brouillon(code);
        assertThat(codes()).containsExactly(code);
    }

    @Alors("l'abandon est refusé parce qu'une version est publiée")
    public void refusPublie() {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("a déjà une version publiée");
    }

    @Alors("l'abandon est refusé faute de droit")
    public void refusDroit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    private List<String> codes() {
        return rediger.lister(PILOTAGE, Pagination.premiere()).elements().stream()
                .map(BrouillonQuestionnaire::code).toList();
    }

    private void abandonner(ContexteAutorisation contexte, String code) {
        try {
            rediger.abandonner(contexte, code);
        } catch (RegleMetierViolee | AccesRefuse refuse) {
            refus = refuse;
        }
    }
}
