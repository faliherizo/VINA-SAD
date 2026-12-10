package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.modele.ContratDUnVoletDeModele;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.ProvenanceDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele.QuestionDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Issue;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Ligne;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele.Application;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Licence;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProvenanceQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Formulaires dans les modèles de paramétrage (DYN-06, DYN-07)")
class FormulairesDansLesModelesTest extends ContratDUnVoletDeModele<FormulaireDeModele> {

    private static final Instant MAINTENANT = Instant.parse("2027-01-15T12:00:00Z");
    private static final String CODE = "SUIVI-CHUTES";
    private static final Question CHUTE = Question.ouiNon("CHUTE", "Avez-vous chuté depuis la dernière visite?", true);
    private static final Question GRAVITE = new Question("GRAVITE", "Gravité", "Selon la personne", TypeQuestion.CHOIX_UNIQUE,
            List.of(new Choix("LEGERE", "Légère"), new Choix("GRAVE", "Grave")), false,
            ConditionAffichage.siLaReponseEst("CHUTE", "OUI"));
    private static final Application EN_ALIGNANT = new Application(true, "exploitation");

    private final DepotsEnMemoire.RedactionQuestionnaires redaction = new DepotsEnMemoire.RedactionQuestionnaires();
    private final DepotsEnMemoire.Provenances provenances = new DepotsEnMemoire.Provenances();
    private final FormulairesDansLesModeles formulaires = new FormulairesDansLesModeles(redaction, provenances,
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return ContexteAutorisation.systeme(etablissement);
    }

    @Override
    protected VoletDeModele<FormulaireDeModele> volet() {
        return formulaires;
    }

    /** Deux versions publiées, un brouillon en refonte depuis, et une ébauche jamais publiée. */
    @Override
    protected void configurer(IdentifiantEtablissement etablissement) {
        BrouillonQuestionnaire brouillon = BrouillonQuestionnaire.creer(CODE, etablissement, "Chutes, première mouture",
                "pilote", MAINTENANT);
        brouillon.definirLesQuestions(List.of(CHUTE), "pilote", MAINTENANT);
        redaction.publier(dans(etablissement), brouillon.publier(1, MAINTENANT));
        brouillon.renommer("Suivi des chutes");
        brouillon.definirLesQuestions(List.of(CHUTE, GRAVITE), "pilote", MAINTENANT);
        brouillon.destiner(Destination.INTERVENANT, "pilote", MAINTENANT);
        redaction.publier(dans(etablissement), brouillon.publier(2, MAINTENANT));
        brouillon.renommer("Refonte inachevée");
        redaction.enregistrerBrouillon(brouillon);
        provenances.enregistrer(ProvenanceQuestionnaire.redigeSurPlace(CODE, etablissement));
        redaction.enregistrerBrouillon(BrouillonQuestionnaire.creer("EBAUCHE", etablissement, "Ébauche", "pilote",
                MAINTENANT));
    }

    @Override
    protected void configurerAutrement(IdentifiantEtablissement etablissement) {
        BrouillonQuestionnaire sien = BrouillonQuestionnaire.creer(CODE, etablissement, "Notre suivi des chutes",
                "pilotage", MAINTENANT);
        sien.definirLesQuestions(List.of(CHUTE), "pilotage", MAINTENANT);
        redaction.enregistrerBrouillon(sien);
    }

    @Override
    protected boolean porte(IdentifiantEtablissement etablissement, FormulaireDeModele formulaire) {
        return redaction.brouillon(dans(etablissement), formulaire.code())
                .filter(brouillon -> brouillon.titre().equals(formulaire.titre()))
                .filter(brouillon -> brouillon.destination().name().equals(formulaire.destination()))
                .filter(brouillon -> brouillon.questions().stream().map(Question::code).toList()
                        .equals(formulaire.questions().stream().map(QuestionDeModele::code).toList()))
                .isPresent();
    }

    @Override
    protected FormulaireDeModele invalide() {
        return new FormulaireDeModele("VISITE", "Visite", "FAMILLE", List.of(), null);
    }

    private FormulaireDeModele capture() {
        configurer(PILOTE);
        return formulaires.capturer(PILOTE).getFirst();
    }

    @Test
    @DisplayName("la capture prend la dernière version publiée — titre, destination, options, condition — jamais le brouillon ni une ébauche")
    void captureLaDerniereVersionPubliee() {
        FormulaireDeModele formulaire = capture();

        assertThat(formulaires.capturer(PILOTE)).extracting(FormulaireDeModele::code).containsExactly(CODE);
        assertThat(formulaire.titre()).isEqualTo("Suivi des chutes");
        assertThat(formulaire.destination()).isEqualTo("INTERVENANT");
        QuestionDeModele gravite = formulaire.questions().get(1);
        assertThat(gravite.type()).isEqualTo("CHOIX_UNIQUE");
        assertThat(gravite.aide()).isEqualTo("Selon la personne");
        assertThat(gravite.options()).extracting(FormulaireDeModele.OptionDeModele::code).containsExactly("LEGERE", "GRAVE");
        assertThat(gravite.condition().question()).isEqualTo("CHUTE");
        assertThat(gravite.condition().valeurs()).containsExactly("OUI");
        assertThat(formulaire.questions().getFirst().condition()).isNull();
        assertThat(formulaire.provenance()).isEqualTo(new ProvenanceDeModele("LIBRE", null, null));
    }

    @Test
    @DisplayName("l'application crée un brouillon et ne publie jamais : publier reste un geste du pilotage clinique")
    void brouillonSansPublication() {
        Ligne ligne = formulaires.appliquer(CIBLE, capture(), new Application(false, "exploitation"));

        assertThat(ligne).isEqualTo(new Ligne("formulaire", CODE, Issue.AJOUTE, ""));
        assertThat(redaction.versions(dans(CIBLE), CODE)).isEmpty();
        BrouillonQuestionnaire brouillon = redaction.brouillon(dans(CIBLE), CODE).orElseThrow();
        assertThat(brouillon.questions()).containsExactly(CHUTE, GRAVITE);
        assertThat(brouillon.etablissement()).isEqualTo(CIBLE);
        assertThat(brouillon.modifiePar()).isEqualTo("exploitation");
    }

    @Test
    @DisplayName("un instrument sous licence arrive sans la confirmation du pilote; celle que la cible a obtenue est gardée")
    void droitDUsageJamaisImporte() {
        FormulaireDeModele sousLicence = new FormulaireDeModele(CODE, "Échelle", "USAGER", List.of(
                new QuestionDeModele("CHUTE", "Chute?", null, "OUI_NON", List.of(), true, null)),
                new ProvenanceDeModele("SOUS_LICENCE", "Détenteur", "réf. 12"));

        formulaires.appliquer(CIBLE, sousLicence, EN_ALIGNANT);
        ProvenanceQuestionnaire importee = provenances.provenanceDe(dans(CIBLE), CODE).orElseThrow();
        assertThat(importee.estPubliable()).as("la cible doit confirmer son propre droit").isFalse();

        provenances.enregistrer(importee.confirmerLeDroitDUsage("pilotage-bsl", MAINTENANT));
        FormulaireDeModele autreReference = new FormulaireDeModele(CODE, "Échelle", "USAGER", sousLicence.questions(),
                new ProvenanceDeModele("SOUS_LICENCE", "Détenteur", "réf. 13"));
        assertThat(formulaires.appliquer(CIBLE, autreReference, EN_ALIGNANT).issue())
                .as("seule la provenance diffère : elle s'aligne").isEqualTo(Issue.ALIGNE);
        ProvenanceQuestionnaire alignee = provenances.provenanceDe(dans(CIBLE), CODE).orElseThrow();
        assertThat(alignee.reference()).isEqualTo("réf. 13");
        assertThat(alignee.confirmePar()).isEqualTo("pilotage-bsl");
    }

    @Test
    @DisplayName("un refus n'écrit rien : ni brouillon, ni provenance")
    void refusSansEcriture() {
        FormulaireDeModele sansDetenteur = new FormulaireDeModele(CODE, "Échelle", "USAGER", List.of(
                new QuestionDeModele("CHUTE", "Chute?", null, "OUI_NON", List.of(), true, null)),
                new ProvenanceDeModele("SOUS_LICENCE", null, null));
        FormulaireDeModele typeInconnu = new FormulaireDeModele(CODE, "Échelle", "USAGER", List.of(
                new QuestionDeModele("HEURE", "Heure?", null, "HEURE", List.of(), true, null)), null);
        FormulaireDeModele licenceInconnue = new FormulaireDeModele(CODE, "Échelle", "USAGER", List.of(),
                new ProvenanceDeModele("PROPRIETAIRE", null, null));

        assertThat(formulaires.appliquer(CIBLE, sansDetenteur, EN_ALIGNANT).motif()).contains("détenteur");
        assertThat(formulaires.appliquer(CIBLE, typeInconnu, EN_ALIGNANT).motif())
                .isEqualTo("Valeur inconnue du moteur de formulaires pour le type de question : « HEURE ».");
        assertThat(formulaires.appliquer(CIBLE, licenceInconnue, EN_ALIGNANT).motif()).contains("la licence");
        assertThat(redaction.brouillon(dans(CIBLE), CODE)).isEmpty();
        assertThat(provenances.provenanceDe(dans(CIBLE), CODE)).isEmpty();
    }

    @Test
    @DisplayName("la capture parcourt toutes les pages de brouillons du pilote")
    void toutesLesPages() {
        DepotRedactionQuestionnaires pagine = new DepotRedactionQuestionnaires() {
            @Override
            public void enregistrerBrouillon(BrouillonQuestionnaire brouillon) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Optional<BrouillonQuestionnaire> brouillon(ContexteAutorisation contexte, String code) {
                return Optional.empty();
            }

            @Override
            public Page<BrouillonQuestionnaire> brouillons(ContexteAutorisation contexte, Pagination pagination) {
                BrouillonQuestionnaire seul = BrouillonQuestionnaire.creer("PAGE-" + pagination.numeroPage(),
                        contexte.etablissement(), "Page", "pilote", MAINTENANT);
                return Page.de(List.of(seul), pagination, Pagination.TAILLE_MAXIMALE + 1L);
            }

            @Override
            public void publier(ContexteAutorisation contexte, VersionQuestionnaire version) {
                throw new UnsupportedOperationException();
            }

            @Override
            public void abandonnerBrouillon(ContexteAutorisation contexte, String code) {
                throw new UnsupportedOperationException();
            }

            @Override
            public int prochainNumeroDeVersion(ContexteAutorisation contexte, String code) {
                return 1;
            }

            @Override
            public List<VersionQuestionnaire> versions(ContexteAutorisation contexte, String code) {
                return List.of(new VersionQuestionnaire(code, 1, "Page", List.of(CHUTE), List.of(), MAINTENANT));
            }
        };

        assertThat(new FormulairesDansLesModeles(pagine, provenances, Clock.fixed(MAINTENANT, ZoneOffset.UTC))
                .capturer(PILOTE)).extracting(FormulaireDeModele::code).containsExactly("PAGE-0", "PAGE-1");
    }
}
