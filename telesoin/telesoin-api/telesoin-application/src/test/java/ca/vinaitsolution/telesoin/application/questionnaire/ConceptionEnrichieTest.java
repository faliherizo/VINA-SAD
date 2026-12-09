package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FormulairesEnrichisEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Conception enrichie : structure, essai, applicabilité, retrait (critères 4.3, 4.9, 4.10, ADR-0032). */
@DisplayName("Conception enrichie d'un formulaire")
class ConceptionEnrichieTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pilote", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));
    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));

    private final DepotsEnMemoire.RedactionQuestionnaires depot = new DepotsEnMemoire.RedactionQuestionnaires();
    private final FormulairesEnrichisEnMemoire.Retraits retraits = new FormulairesEnrichisEnMemoire.Retraits();
    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final CatalogueDesSourcesDuDossier sources = new CatalogueDesSourcesDuDossier(
            List.of(new SourcesDeLaFicheUsager(new DepotsEnMemoire.Usagers())));
    private StructurerUnFormulaire structurer;
    private CiblerUnFormulaire cibler;
    private RetirerUneVersion retirer;

    @BeforeEach
    void preparer() {
        structurer = new StructurerUnFormulaire(depot, sources, etablissement -> HORLOGE, HORLOGE);
        cibler = new CiblerUnFormulaire(depot, new DimensionsDeCiblage(referentiels.consultation(), organisation,
                etablissement -> Map.of("ROLE_TS_INTERVENANT", "Intervenant")), HORLOGE);
        retirer = new RetirerUneVersion(depot, retraits, HORLOGE);
        BrouillonQuestionnaire brouillon = BrouillonQuestionnaire.creer("EVAL", ICI, "Évaluation", "pilote", MAINTENANT);
        brouillon.destiner(Destination.INTERVENANT, "pilote", MAINTENANT);
        brouillon.definirLesQuestions(List.of(
                new Question("NAISSANCE", "Date de naissance", null, TypeQuestion.DATE, List.of(), true, null,
                        ProprietesDuChamp.depuis("IDENTITE", null, null, SourcesDeLaFicheUsager.DATE_DE_NAISSANCE)),
                new Question("AGE", "Âge", null, TypeQuestion.CALCUL, List.of(), false, null,
                        ProprietesDuChamp.depuis("IDENTITE", null, "annees(NAISSANCE, aujourdhui())", null))),
                "pilote", MAINTENANT);
        depot.enregistrerBrouillon(brouillon);
        organisation.enregistrerTerritoire(new Territoire("T1", ICI, "Territoire 1"));
    }

    @Test
    @DisplayName("structure le brouillon, puis l'essaie sans rien enregistrer : version et évaluation")
    void structureEtEssai() {
        structurer.structurer(PILOTE, "EVAL", List.of(Section.simple("IDENTITE", "Identité")),
                List.of(ValidationCroisee.depuis("MAJEUR", "AGE >= 18", "L'usager est majeur.", "NAISSANCE")));

        StructurerUnFormulaire.Essai essai = structurer.essayer(PILOTE, "EVAL", Map.of("NAISSANCE", "2010-01-01"));

        assertThat(essai.version().numeroVersion()).isOne();
        assertThat(essai.aujourdhui()).isEqualTo(LocalDate.of(2026, 11, 19));
        assertThat(essai.evaluation().retenues()).containsEntry("AGE", "16");
        assertThat(essai.evaluation().anomalies()).singleElement()
                .satisfies(anomalie -> assertThat(anomalie.message()).isEqualTo("L'usager est majeur."));
        assertThat(depot.versions(PILOTE, "EVAL")).as("l'essai ne publie rien").isEmpty();
        assertThat(structurer.sources(INTERVENANTE)).extracting(SourcesDuDossier.SourceDeclaree::code)
                .contains(SourcesDeLaFicheUsager.DATE_DE_NAISSANCE);
    }

    @Test
    @DisplayName("l'essai refuse une structure fautive ou une source inconnue, comme la publication")
    void essaiRefuse() {
        assertThatThrownBy(() -> structurer.essayer(PILOTE, "EVAL", Map.of()))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'existe pas");
        StructurerUnFormulaire sansSource = new StructurerUnFormulaire(depot, CatalogueDesSourcesDuDossier.vide(),
                etablissement -> HORLOGE, HORLOGE);
        assertThatThrownBy(() -> sansSource.essayer(PILOTE, "EVAL", Map.of()))
                .hasMessageContaining("source inconnue du catalogue");
        assertThatThrownBy(() -> structurer.essayer(PILOTE, "ABSENT", Map.of()))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> structurer.essayer(INTERVENANTE, "EVAL", Map.of())).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("offre les dimensions de l'établissement et refuse un code qu'il ne connaît pas")
    void applicabilite() {
        Map<String, List<DimensionsDeCiblage.Option>> dimensions = cibler.dimensions(PILOTE);

        assertThat(dimensions).containsOnlyKeys("professions", "roles", "services", "programmes", "territoires",
                "contextes");
        assertThat(dimensions.get("contextes")).extracting(DimensionsDeCiblage.Option::code).contains("DOMICILE");
        assertThat(dimensions.get("territoires")).extracting(DimensionsDeCiblage.Option::code).containsExactly("T1");
        // Un rôle se lit par le libellé que l'établissement lui donne; sans libellé connu, par son code.
        assertThat(dimensions.get("roles")).filteredOn(option -> option.code().equals("ROLE_TS_INTERVENANT"))
                .singleElement().extracting(DimensionsDeCiblage.Option::libelle).isEqualTo("Intervenant");
        assertThat(dimensions.get("roles")).filteredOn(option -> option.code().equals("ROLE_TS_PARC"))
                .singleElement().extracting(DimensionsDeCiblage.Option::libelle).isEqualTo("ROLE_TS_PARC");
        // L'exploitant de la plateforme n'ouvre aucune donnée de santé : aucune règle ne peut le viser.
        assertThat(dimensions.get("roles")).extracting(DimensionsDeCiblage.Option::code)
                .doesNotContain("ROLE_TS_SUPER_ADMIN").contains("ROLE_TS_ADMINISTRATION");
        assertThatThrownBy(() -> cibler.rendreApplicable(PILOTE, "EVAL", new Applicabilite(null,
                Set.of("ROLE_TS_SUPER_ADMIN"), null, null, null, null)))
                .hasMessageContaining("« roles » : ROLE_TS_SUPER_ADMIN");

        cibler.rendreApplicable(PILOTE, "EVAL", new Applicabilite(Set.of("INFIRMIERE"), Set.of("ROLE_TS_INTERVENANT"),
                Set.of("SOINS_INFIRMIERS"), Set.of("SAPA"), Set.of("T1"), Set.of("DOMICILE")));
        assertThat(depot.brouillon(PILOTE, "EVAL").orElseThrow().applicabilite().professions())
                .containsExactly("INFIRMIERE");

        assertThatThrownBy(() -> cibler.rendreApplicable(PILOTE, "EVAL", new Applicabilite(Set.of("PLOMBIER", "ASTRONAUTE"),
                null, null, null, null, null))).hasMessageContaining("« professions » : ASTRONAUTE, PLOMBIER");
        assertThatThrownBy(() -> cibler.rendreApplicable(PILOTE, "ABSENT", Applicabilite.UNIVERSELLE))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("retire une version publiée une seule fois, avec un motif, et liste les retraits")
    void retrait() {
        structurer.structurer(PILOTE, "EVAL", List.of(Section.simple("IDENTITE", "Identité")), List.of());
        depot.publier(PILOTE, depot.brouillon(PILOTE, "EVAL").orElseThrow().publier(1, MAINTENANT));

        RetraitDeVersion retrait = retirer.retirer(PILOTE, new RetirerUneVersion.Commande("EVAL", 1, null,
                "Remplacée par l'échelle validée"));

        assertThat(retrait.effectifA()).isEqualTo(MAINTENANT);
        assertThat(retirer.retraits(INTERVENANTE, "EVAL")).containsExactly(retrait);
        assertThatThrownBy(() -> retirer.retirer(PILOTE, new RetirerUneVersion.Commande("EVAL", 1, null, "Encore")))
                .hasMessageContaining("déjà retirée");
        assertThatThrownBy(() -> retirer.retirer(PILOTE, new RetirerUneVersion.Commande("EVAL", 2, null, "m")))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> retirer.retirer(INTERVENANTE, new RetirerUneVersion.Commande("EVAL", 1, null, "m")))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("la publication refuse une source de préremplissage inconnue du catalogue")
    void publicationSansSource() {
        RedigerQuestionnaire sansCatalogue = new RedigerQuestionnaire(depot, new DepotsEnMemoire.Provenances(),
                referentiels.consultation(), HORLOGE);
        RedigerQuestionnaire avecCatalogue = new RedigerQuestionnaire(new RedigerQuestionnaire.Depots(depot,
                new DepotsEnMemoire.Provenances()), referentiels.consultation(), sources, HORLOGE);
        structurer.structurer(PILOTE, "EVAL", List.of(Section.simple("IDENTITE", "Identité")), List.of());

        assertThatThrownBy(() -> sansCatalogue.publier(PILOTE, "EVAL")).hasMessageContaining("source inconnue");
        assertThat(avecCatalogue.publier(PILOTE, "EVAL")).isOne();
    }

    @Test
    @DisplayName("la saisie directe revérifie l'applicabilité au serveur")
    void saisieDirecte() {
        DepotsEnMemoire.Questionnaires formulaires = new DepotsEnMemoire.Questionnaires();
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager rita = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Tremblay",
                "Rita", LocalDate.of(1948, 5, 31), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "inscription");
        usagers.enregistrer(rita);
        formulaires.versions.add(new VersionQuestionnaire("CIBLE", 1, "Ciblé", List.of(Question.ouiNon("Q", "Q ?", true)),
                List.of(), Instant.EPOCH, Destination.INTERVENANT, List.of(), List.of(),
                new Applicabilite(Set.of("INFIRMIERE"), null, null, null, null, null)));
        RemplirUnFormulaire.Commande commande = new RemplirUnFormulaire.Commande(rita.identifiant(), "CIBLE",
                Map.of("Q", "OUI"));

        RemplirUnFormulaire.Consignation consignation = new RemplirUnFormulaire.Consignation(
                ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation.AUCUNE,
                new ca.vinaitsolution.telesoin.application.doubles.ConsignationEnMemoire.Corrections());
        assertThatThrownBy(() -> new RemplirUnFormulaire(new RemplirUnFormulaire.Sources(formulaires, usagers,
                SituationsDeSaisie.INCONNUE, etablissement -> HORLOGE), consignation, HORLOGE)
                .remplir(INTERVENANTE, commande))
                .hasMessageContaining("ne s'applique pas");
        RemplirUnFormulaire cible = new RemplirUnFormulaire(new RemplirUnFormulaire.Sources(formulaires, usagers,
                (contexte, usager, lieu) -> new SituationDeSaisie(Optional.of("INFIRMIERE"), null, null, null, null,
                        null), etablissement -> HORLOGE), consignation, HORLOGE);
        assertThat(cible.remplir(INTERVENANTE, commande)).isNotNull();
    }
}
