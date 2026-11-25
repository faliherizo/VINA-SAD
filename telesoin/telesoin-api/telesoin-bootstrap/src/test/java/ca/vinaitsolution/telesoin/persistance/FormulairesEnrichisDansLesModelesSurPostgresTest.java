package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.modele.GererLesModeles;
import ca.vinaitsolution.telesoin.application.questionnaire.FormulairesDansLesModeles;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDeLaFicheUsager;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ValidationDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.ModeleDeParametrage;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Issue;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Ligne;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele.Application;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * DYN-06 et critère 1.2 (US-453) — sur la vraie base : la définition enrichie d'un formulaire (ADR-0032) se
 * capture dans un modèle, se relit de la base telle quelle, s'applique à un autre établissement et s'y réimporte
 * à l'identique; une seconde application ne change rien; une expression hors du langage borné est refusée.
 */
@DisplayName("Définition enrichie des formulaires dans les modèles, sur PostgreSQL (US-453)")
class FormulairesEnrichisDansLesModelesSurPostgresTest extends SurPostgresReel {

    @Autowired private GererLesModeles modeles;
    @Autowired private FormulairesDansLesModeles formulaires;
    @Autowired private DepotRedactionQuestionnaires redaction;

    private final Instant maintenant = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    private final ContexteAutorisation exploitation = new ContexteAutorisation("exploitation.essai",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));

    private void publierAuPilote(IdentifiantEtablissement pilote) {
        BrouillonQuestionnaire brouillon = BrouillonQuestionnaire.creer("EVAL-ENRICHIE", pilote, "Évaluation enrichie",
                "pilote", maintenant);
        brouillon.destiner(Destination.INTERVENANT, "pilote", maintenant);
        brouillon.definirLesQuestions(List.of(
                new Question("NAISSANCE", "Date de naissance", null, TypeQuestion.DATE, List.of(), true, null,
                        ProprietesDuChamp.depuis("IDENTITE", null, null, SourcesDeLaFicheUsager.DATE_DE_NAISSANCE)),
                new Question("AGE", "Âge", null, TypeQuestion.CALCUL, List.of(), false, null,
                        ProprietesDuChamp.depuis("IDENTITE", null, "annees(NAISSANCE, aujourdhui())", null)),
                new Question("TUTEUR", "Nom du tuteur", null, TypeQuestion.TEXTE, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, "AGE < 18", null, null))), "pilote", maintenant);
        brouillon.structurer(List.of(Section.simple("IDENTITE", "Identité")),
                List.of(ValidationCroisee.depuis("NE-DANS-LE-PASSE", "NAISSANCE <= aujourdhui()",
                        "La date de naissance est passée.", "NAISSANCE")), "pilote", maintenant);
        brouillon.rendreApplicable(new Applicabilite(Set.of("INFIRMIERE"), Set.of(), Set.of(), Set.of(), Set.of(),
                Set.of()), "pilote", maintenant);
        redaction.enregistrerBrouillon(brouillon);
        redaction.publier(ContexteAutorisation.systeme(pilote), brouillon.publier(1, maintenant));
    }

    private static Ligne ligneDuFormulaire(RapportDApplication rapport) {
        return rapport.lignes().stream().filter(ligne -> ligne.categorie().equals("formulaire")).findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("capturée, relue de la base, appliquée, puis recapturée de la cible : la définition est identique")
    void reimportALIdentique() {
        IdentifiantEtablissement pilote = nouvelEtablissement();
        publierAuPilote(pilote);
        String code = "enrichi-" + UUID.randomUUID().toString().substring(0, 8);
        FormulaireDeModele capture = formulaires.capturer(pilote).getFirst();

        modeles.capturer(exploitation, code, "Formulaires enrichis", pilote.code());
        FormulaireDeModele relu = modeles.lister(exploitation).stream()
                .filter(modele -> modele.code().equals(code)).map(ModeleDeParametrage::formulaires)
                .findFirst().orElseThrow().getFirst();
        assertThat(relu).as("relu de la base (document JSON)").isEqualTo(capture);
        assertThat(relu.sections()).hasSize(1);
        assertThat(relu.validations()).hasSize(1);
        assertThat(relu.applicabilite().professions()).containsExactly("INFIRMIERE");

        IdentifiantEtablissement cible = nouvelEtablissement();
        assertThat(ligneDuFormulaire(modeles.appliquer(exploitation, cible.code(), code, false)).issue())
                .isEqualTo(Issue.AJOUTE);
        assertThat(ligneDuFormulaire(modeles.appliquer(exploitation, cible.code(), code, true)).issue())
                .as("seconde application : rien ne change").isEqualTo(Issue.DEJA_PRESENT);

        ContexteAutorisation dansLaCible = ContexteAutorisation.systeme(cible);
        BrouillonQuestionnaire applique = redaction.brouillon(dansLaCible, "EVAL-ENRICHIE").orElseThrow();
        assertThat(applique.questions().get(1).proprietes().calculEventuel()).isPresent();
        redaction.publier(dansLaCible, applique.publier(1, maintenant));
        assertThat(formulaires.capturer(cible)).as("réimporté à l'identique").containsExactly(capture);
    }

    @Test
    @DisplayName("une expression hors du langage borné est refusée au rapport; la cible reste intacte")
    void expressionRefusee() {
        IdentifiantEtablissement pilote = nouvelEtablissement();
        publierAuPilote(pilote);
        FormulaireDeModele capture = formulaires.capturer(pilote).getFirst();
        FormulaireDeModele fautif = new FormulaireDeModele(capture.code(), capture.titre(), capture.destination(),
                capture.questions(), null, capture.sections(), List.of(new ValidationDeModele("X",
                "Runtime.getRuntime().exec('rm')", "Jamais.", "NAISSANCE")), capture.applicabilite());
        IdentifiantEtablissement cible = nouvelEtablissement();

        Ligne ligne = formulaires.appliquer(cible, fautif, new Application(true, "exploitation"));

        assertThat(ligne.issue()).isEqualTo(Issue.REFUSE);
        assertThat(redaction.brouillon(ContexteAutorisation.systeme(cible), "EVAL-ENRICHIE")).isEmpty();
    }
}
