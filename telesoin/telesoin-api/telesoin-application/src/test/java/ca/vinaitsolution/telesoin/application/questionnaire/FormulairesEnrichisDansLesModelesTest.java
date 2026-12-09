package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ApplicabiliteDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ProprietesDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.QuestionDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.SectionDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ValidationDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Issue;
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
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * DYN-06 et critère 1.2 (US-453) : la définition enrichie d'un formulaire (ADR-0032) — sections, propriétés des
 * champs, validations croisées, applicabilité — voyage dans les modèles de paramétrage, se vérifie dans la cible
 * comme à la conception, et se réimporte à l'identique.
 */
@DisplayName("Définition enrichie des formulaires dans les modèles de paramétrage (US-453)")
class FormulairesEnrichisDansLesModelesTest {

    private static final Instant MAINTENANT = Instant.parse("2027-01-15T12:00:00Z");
    private static final IdentifiantEtablissement PILOTE = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement CIBLE = new IdentifiantEtablissement("SQ-BSL");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final Application SANS_ALIGNER = new Application(false, "exploitation");
    private static final Application EN_ALIGNANT = new Application(true, "exploitation");

    private final DepotsEnMemoire.RedactionQuestionnaires redaction = new DepotsEnMemoire.RedactionQuestionnaires();
    private final DepotsEnMemoire.Provenances provenances = new DepotsEnMemoire.Provenances();
    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final FormulairesDansLesModeles formulaires = new FormulairesDansLesModeles(redaction, provenances,
            new FormulairesDansLesModeles.Verifications(new CatalogueDesSourcesDuDossier(
                    List.of(new SourcesDeLaFicheUsager(new DepotsEnMemoire.Usagers()))),
                    new DimensionsDeCiblage(referentiels.consultation(), new DepotsEnMemoire.Organisation(),
                            etablissement -> Map.of())),
            HORLOGE);

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return ContexteAutorisation.systeme(etablissement);
    }

    /** Une évaluation enrichie publiée au pilote : section, source, calcul, condition exprimée, validation. */
    @BeforeEach
    void publierAuPilote() {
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
        redaction.publier(dans(PILOTE), brouillon.publier(1, MAINTENANT));
        redaction.enregistrerBrouillon(brouillon);
    }

    private FormulaireDeModele capture() {
        return formulaires.capturer(PILOTE).getFirst();
    }

    @Test
    @DisplayName("la capture emporte sections, propriétés des champs, validations et applicabilité")
    void captureLaDefinitionEnrichie() {
        FormulaireDeModele formulaire = capture();

        assertThat(formulaire.sections()).containsExactly(new SectionDeModele("IDENTITE", "Identité", false, 1));
        assertThat(formulaire.questions()).extracting(QuestionDeModele::proprietes).containsExactly(
                new ProprietesDeModele("IDENTITE", null, null, SourcesDeLaFicheUsager.DATE_DE_NAISSANCE),
                new ProprietesDeModele("IDENTITE", null, "annees(NAISSANCE, aujourdhui())", null),
                new ProprietesDeModele(null, "AGE < 18", null, null));
        assertThat(formulaire.validations()).containsExactly(new ValidationDeModele("NE-DANS-LE-PASSE",
                "NAISSANCE <= aujourdhui()", "La date de naissance est passée.", "NAISSANCE"));
        assertThat(formulaire.applicabilite().professions()).containsExactly("INFIRMIERE");
    }

    @Test
    @DisplayName("appliqué, il se réimporte à l'identique : la cible publiée se recapture égale au modèle")
    void reimportALIdentique() {
        FormulaireDeModele modele = capture();

        assertThat(formulaires.appliquer(CIBLE, modele, SANS_ALIGNER).issue()).isEqualTo(Issue.AJOUTE);
        BrouillonQuestionnaire applique = redaction.brouillon(dans(CIBLE), "EVAL").orElseThrow();
        assertThat(applique.sections()).containsExactly(Section.simple("IDENTITE", "Identité"));
        assertThat(applique.applicabilite().professions()).containsExactly("INFIRMIERE");
        assertThat(formulaires.appliquer(CIBLE, modele, EN_ALIGNANT).issue()).as("rien ne change : inchangé")
                .isEqualTo(Issue.DEJA_PRESENT);

        redaction.publier(dans(CIBLE), applique.publier(1, MAINTENANT));
        assertThat(formulaires.capturer(CIBLE)).containsExactly(modele);
    }

    @Test
    @DisplayName("une définition enrichie modifiée s'aligne sur demande")
    void alignement() {
        FormulaireDeModele modele = capture();
        formulaires.appliquer(CIBLE, modele, SANS_ALIGNER);
        FormulaireDeModele autre = modifie(modele, validations -> List.of(new ValidationDeModele("MAJEUR",
                "AGE >= 18", "L'usager est majeur.", "NAISSANCE")));

        assertThat(formulaires.appliquer(CIBLE, autre, SANS_ALIGNER).issue()).isEqualTo(Issue.DEJA_PRESENT);
        assertThat(formulaires.appliquer(CIBLE, autre, EN_ALIGNANT).issue()).isEqualTo(Issue.ALIGNE);
        assertThat(redaction.brouillon(dans(CIBLE), "EVAL").orElseThrow().validations())
                .extracting(ValidationCroisee::code).containsExactly("MAJEUR");
    }

    @Test
    @DisplayName("une expression hors du langage borné est refusée au rapport, rien n'est écrit")
    void expressionInvalide() {
        FormulaireDeModele modele = capture();
        FormulaireDeModele fautif = modifie(modele, validations -> List.of(new ValidationDeModele("X",
                "System.exit(0)", "Jamais.", "NAISSANCE")));

        refuse(fautif, "");
        FormulaireDeModele calculFautif = new FormulaireDeModele(modele.code(), modele.titre(), modele.destination(),
                List.of(modele.questions().get(0), new QuestionDeModele("AGE", "Âge", null, "CALCUL", List.of(), false,
                        null, new ProprietesDeModele("IDENTITE", null, "annees(NAISSANCE", null)),
                        modele.questions().get(2)), null, modele.sections(), modele.validations(),
                modele.applicabilite());
        refuse(calculFautif, "");
    }

    @Test
    @DisplayName("une structure qu'une publication refuserait est refusée : validation sur une question absente")
    void structureFautive() {
        refuse(modifie(capture(), validations -> List.of(new ValidationDeModele("X", "AGE >= 0", "Message.",
                "ABSENTE"))), "ABSENTE");
    }

    @Test
    @DisplayName("une source de préremplissage inconnue du catalogue de la cible est refusée")
    void sourceInconnue() {
        FormulaireDeModele modele = capture();
        FormulaireDeModele fautif = new FormulaireDeModele(modele.code(), modele.titre(), modele.destination(),
                List.of(new QuestionDeModele("NAISSANCE", "Date de naissance", null, "DATE", List.of(), true, null,
                        new ProprietesDeModele(null, null, null, "SANTE.INCONNUE"))), null);

        refuse(fautif, "source inconnue du catalogue");
    }

    @Test
    @DisplayName("un code d'applicabilité inconnu de la cible est refusé, comme à la conception")
    void applicabiliteInconnue() {
        FormulaireDeModele modele = capture();
        refuse(new FormulaireDeModele(modele.code(), modele.titre(), modele.destination(), modele.questions(), null,
                modele.sections(), modele.validations(), new ApplicabiliteDeModele(Set.of(), Set.of(), Set.of(),
                Set.of(), Set.of("T-INCONNU"), Set.of())), "T-INCONNU");
    }

    @Test
    @DisplayName("sans annuaire, seule une applicabilité universelle s'applique; un modèle d'avant US-453 aussi")
    void sansAnnuaire() {
        FormulairesDansLesModeles sansAnnuaire = new FormulairesDansLesModeles(redaction, provenances, HORLOGE);
        FormulaireDeModele modele = capture();
        FormulaireDeModele sansSource = new FormulaireDeModele(modele.code(), modele.titre(), modele.destination(),
                List.of(new QuestionDeModele("TUTEUR", "Nom du tuteur", null, "TEXTE", List.of(), false, null)),
                null, List.of(), List.of(), modele.applicabilite());

        Ligne refus = sansAnnuaire.appliquer(CIBLE, sansSource, SANS_ALIGNER);
        assertThat(refus.issue()).isEqualTo(Issue.REFUSE);
        assertThat(refus.motif()).contains("Aucun annuaire");
        FormulaireDeModele ancien = new FormulaireDeModele(modele.code(), modele.titre(), modele.destination(),
                List.of(new QuestionDeModele("TUTEUR", "Nom du tuteur", null, "TEXTE", List.of(), false, null)),
                null);
        assertThat(sansAnnuaire.appliquer(CIBLE, ancien, SANS_ALIGNER).issue()).isEqualTo(Issue.AJOUTE);
        assertThat(redaction.brouillon(dans(CIBLE), "EVAL").orElseThrow().applicabilite().estUniverselle()).isTrue();
    }

    private void refuse(FormulaireDeModele formulaire, String motif) {
        Ligne ligne = formulaires.appliquer(CIBLE, formulaire, SANS_ALIGNER);
        assertThat(ligne.issue()).isEqualTo(Issue.REFUSE);
        assertThat(ligne.motif()).contains(motif);
        assertThat(redaction.brouillon(dans(CIBLE), "EVAL")).as("rien de partiel dans la cible").isEmpty();
    }

    private static FormulaireDeModele modifie(FormulaireDeModele modele,
                                              UnaryOperator<List<ValidationDeModele>> validations) {
        return new FormulaireDeModele(modele.code(), modele.titre(), modele.destination(), modele.questions(),
                modele.provenance(), modele.sections(), validations.apply(modele.validations()),
                modele.applicabilite());
    }
}
