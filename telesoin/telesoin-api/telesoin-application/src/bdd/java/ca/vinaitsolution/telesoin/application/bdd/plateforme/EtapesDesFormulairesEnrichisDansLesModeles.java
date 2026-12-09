package ca.vinaitsolution.telesoin.application.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.questionnaire.CatalogueDesSourcesDuDossier;
import ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage;
import ca.vinaitsolution.telesoin.application.questionnaire.FormulairesDansLesModeles;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDeLaFicheUsager;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ApplicabiliteDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ValidationDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Ligne;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele.Application;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Étapes de « La définition enrichie d'un formulaire voyage dans les modèles de paramétrage » (US-453, CM-01 à
 * CM-05), sur doubles en mémoire.
 */
public class EtapesDesFormulairesEnrichisDansLesModeles {

    private static final Instant MAINTENANT = Instant.parse("2027-01-15T12:00:00Z");
    private static final IdentifiantEtablissement PILOTE = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement CIBLE = new IdentifiantEtablissement("SQ-BSL");

    private final DepotsEnMemoire.RedactionQuestionnaires redaction = new DepotsEnMemoire.RedactionQuestionnaires();
    private final FormulairesDansLesModeles formulaires = new FormulairesDansLesModeles(redaction,
            new DepotsEnMemoire.Provenances(), new FormulairesDansLesModeles.Verifications(
                    new CatalogueDesSourcesDuDossier(List.of(new SourcesDeLaFicheUsager(new DepotsEnMemoire.Usagers()))),
                    new DimensionsDeCiblage(new ReferentielsDEssai().consultation(), new DepotsEnMemoire.Organisation(),
                            etablissement -> Map.of())),
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    private FormulaireDeModele modele;
    private Ligne ligne;

    @Etantdonné("une évaluation enrichie publiée par l'établissement pilote")
    public void publier() {
        BrouillonQuestionnaire brouillon = BrouillonQuestionnaire.creer("EVAL", PILOTE, "Évaluation enrichie", "pilote",
                MAINTENANT);
        brouillon.destiner(Destination.INTERVENANT, "pilote", MAINTENANT);
        brouillon.definirLesQuestions(List.of(
                new Question("NAISSANCE", "Date de naissance", null, TypeQuestion.DATE, List.of(), true, null,
                        ProprietesDuChamp.depuis("IDENTITE", null, null, SourcesDeLaFicheUsager.DATE_DE_NAISSANCE)),
                new Question("AGE", "Âge", null, TypeQuestion.CALCUL, List.of(), false, null,
                        ProprietesDuChamp.depuis("IDENTITE", null, "annees(NAISSANCE, aujourdhui())", null)),
                new Question("TUTEUR", "Nom du tuteur", null, TypeQuestion.TEXTE, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, "AGE < 18", null, null))), "pilote", MAINTENANT);
        brouillon.structurer(List.of(Section.simple("IDENTITE", "Identité")),
                List.of(ValidationCroisee.depuis("NE-DANS-LE-PASSE", "NAISSANCE <= aujourdhui()",
                        "La date de naissance est passée.", "NAISSANCE")), "pilote", MAINTENANT);
        brouillon.rendreApplicable(new Applicabilite(Set.of("INFIRMIERE"), Set.of(), Set.of(), Set.of(), Set.of(),
                Set.of()), "pilote", MAINTENANT);
        redaction.publier(ContexteAutorisation.systeme(PILOTE), brouillon.publier(1, MAINTENANT));
        redaction.enregistrerBrouillon(brouillon);
    }

    @Quand("l'exploitation capture le formulaire du pilote")
    public void capturer() {
        modele = formulaires.capturer(PILOTE).getFirst();
    }

    @Quand("l'exploitation l'applique à l'établissement cible")
    public void appliquer() {
        ligne = formulaires.appliquer(CIBLE, modele, new Application(false, "exploitation"));
    }

    @Quand("l'exploitation l'applique de nouveau à l'établissement cible")
    public void appliquerDeNouveau() {
        ligne = formulaires.appliquer(CIBLE, modele, new Application(true, "exploitation"));
    }

    @Quand("une validation du modèle porte l'expression {string}")
    public void validationFautive(String expression) {
        modele = new FormulaireDeModele(modele.code(), modele.titre(), modele.destination(), modele.questions(),
                modele.provenance(), modele.sections(), List.of(new ValidationDeModele("X", expression, "Jamais.",
                "NAISSANCE")), modele.applicabilite());
    }

    @Quand("l'applicabilité du modèle nomme le territoire {string}")
    public void territoireInconnu(String territoire) {
        modele = new FormulaireDeModele(modele.code(), modele.titre(), modele.destination(), modele.questions(),
                modele.provenance(), modele.sections(), modele.validations(), new ApplicabiliteDeModele(Set.of(),
                Set.of(), Set.of(), Set.of(), Set.of(territoire), Set.of()));
    }

    @Alors("le modèle porte {int} section, {int} champs enrichis, {int} validation et l'applicabilité {string}")
    public void porte(int sections, int champs, int validations, String profession) {
        assertThat(modele.sections()).hasSize(sections);
        assertThat(modele.questions().stream().map(question -> question.proprietes()).filter(Objects::nonNull))
                .hasSize(champs);
        assertThat(modele.validations()).hasSize(validations);
        assertThat(modele.applicabilite().professions()).containsExactly(profession);
    }

    @Alors("l'application rapporte {string}")
    public void rapporte(String issue) {
        assertThat(ligne.issue().name()).isEqualTo(issue);
    }

    @Alors("l'application rapporte {string} pour le motif {string}")
    public void rapporteLeMotif(String issue, String motif) {
        assertThat(ligne.issue().name()).isEqualTo(issue);
        assertThat(ligne.motif()).contains(motif);
    }

    @Alors("publié dans la cible, il se recapture égal au modèle")
    public void recapture() {
        ContexteAutorisation dansLaCible = ContexteAutorisation.systeme(CIBLE);
        redaction.publier(dansLaCible, redaction.brouillon(dansLaCible, "EVAL").orElseThrow().publier(1, MAINTENANT));
        assertThat(formulaires.capturer(CIBLE)).containsExactly(modele);
    }

    @Alors("la cible n'a aucun brouillon de ce formulaire")
    public void aucunBrouillon() {
        assertThat(redaction.brouillon(ContexteAutorisation.systeme(CIBLE), "EVAL")).isEmpty();
    }
}
