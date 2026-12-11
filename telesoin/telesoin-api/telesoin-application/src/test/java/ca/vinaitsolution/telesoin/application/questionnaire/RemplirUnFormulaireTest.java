package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValeurDuDossierEmportee;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Formulaires de l'intervenant : même moteur, version référencée (DYN-07)")
class RemplirUnFormulaireTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.fromString("00000000-0000-4000-8000-0000000000aa"));
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private final DepotsEnMemoire.Questionnaires depot = new DepotsEnMemoire.Questionnaires();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final RemplirUnFormulaire remplir = new RemplirUnFormulaire(
            new RemplirUnFormulaire.Sources(depot, usagers, SituationsDeSaisie.INCONNUE,
                    etablissement -> Clock.fixed(MAINTENANT, ZoneOffset.UTC)),
            new RemplirUnFormulaire.Consignation(ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation.AUCUNE,
                    new ca.vinaitsolution.telesoin.application.doubles.ConsignationEnMemoire.Corrections()),
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(), EnumSet.of(role));
    }

    private static final ContexteAutorisation INTERVENANTE = en(Role.ROLE_TS_INTERVENANT);

    private static VersionQuestionnaire grille(int numero, String titre, Destination destination, Instant le) {
        return new VersionQuestionnaire("GRILLE-CHUTE", numero, titre, List.of(
                Question.ouiNon("CHUTE", "Chute depuis la dernière visite?", true),
                Question.ouiNon("BLESSURE", "Blessure?", true)
                        .conditionnee(new ConditionAffichage("CHUTE", Set.of("OUI")))),
                List.of(), le, destination);
    }

    @BeforeEach
    void preparer() {
        usagers.enregistrer(Usager.reconstituer(USAGER, CAPITALE,
                new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie", "Jean",
                        LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT, "adm.gagnon", MAINTENANT));
        depot.versions.add(grille(1, "Grille de chute", Destination.INTERVENANT, MAINTENANT.minusSeconds(3600)));
        depot.versions.add(new VersionQuestionnaire("SYMPTOMES", 1, "Comment allez-vous?",
                List.of(Question.ouiNon("ESSOUFFLE", "Essoufflé?", true)), MAINTENANT.minusSeconds(3600)));
    }

    @Test
    @DisplayName("propose les seuls formulaires destinés à l'intervenant")
    void offerts() {
        assertThat(remplir.offerts(INTERVENANTE)).extracting(VersionQuestionnaire::code)
                .containsExactly("GRILLE-CHUTE");
    }

    @Test
    @DisplayName("une fiche remplie référence sa version, son auteur et le mode « saisie par un intervenant »")
    void remplir() {
        UUID id = remplir.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER, "GRILLE-CHUTE",
                Map.of("CHUTE", "OUI", "BLESSURE", "NON")));

        ReponseQuestionnaire fiche = depot.reponses.getFirst();
        assertThat(fiche.identifiant()).isEqualTo(id);
        assertThat(fiche.numeroVersion()).isEqualTo(1);
        assertThat(fiche.auteur()).isEqualTo("inf.tremblay");
        assertThat(fiche.modeCollecte()).isEqualTo(ModeCollecte.SAISIE_INTERVENANT);

        depot.versions.add(grille(2, "Grille de chute révisée", Destination.INTERVENANT, MAINTENANT.minusSeconds(60)));
        assertThat(remplir.fiches(INTERVENANTE, USAGER)).singleElement().satisfies(vue -> {
            assertThat(vue.numeroVersion()).isEqualTo(1);
            assertThat(vue.titre()).as("le titre de la version présentée, non de la courante")
                    .isEqualTo("Grille de chute");
            assertThat(vue.reponses()).containsEntry("BLESSURE", "NON");
        });
    }

    @Test
    @DisplayName("hors ligne : la version en vigueur à la saisie fait foi, datée de la saisie, jamais de l'avenir (ADR-0118)")
    void horsLigne() {
        depot.versions.add(grille(2, "Grille révisée", Destination.INTERVENANT, MAINTENANT.minusSeconds(600)));
        Map<String, String> reponses = Map.of("CHUTE", "NON");
        Instant avant = MAINTENANT.minusSeconds(1200);

        remplir.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER, "GRILLE-CHUTE", reponses,
                new RemplirUnFormulaire.HorsLigne(1, avant)));
        assertThat(depot.reponses.getLast().numeroVersion()).isEqualTo(1);
        assertThat(depot.reponses.getLast().repondueA()).isEqualTo(avant);

        remplir.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER, "GRILLE-CHUTE", reponses,
                new RemplirUnFormulaire.HorsLigne(2, MAINTENANT.plusSeconds(120))));
        assertThat(depot.reponses.getLast().repondueA()).as("horloge de l'appareil en avance").isEqualTo(MAINTENANT);

        assertThatThrownBy(() -> remplir.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER, "GRILLE-CHUTE",
                reponses, new RemplirUnFormulaire.HorsLigne(1, MAINTENANT))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("version 1");
    }

    @Test
    @DisplayName("hors ligne : une valeur du dossier reprise est relue au rejeu; changée depuis, la saisie est refusée "
            + "pour être gardée en conflit (ADR-0143)")
    void horsLigneAvecLeDossier() {
        RemplirUnFormulaire avecLeDossier = new RemplirUnFormulaire(
                new RemplirUnFormulaire.Sources(depot, usagers, SituationsDeSaisie.INCONNUE,
                        etablissement -> Clock.fixed(MAINTENANT, ZoneOffset.UTC),
                        new CatalogueDesSourcesDuDossier(List.of(new SourcesDeLaFicheUsager(usagers)))),
                new RemplirUnFormulaire.Consignation(
                        ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation.AUCUNE,
                        new ca.vinaitsolution.telesoin.application.doubles.ConsignationEnMemoire.Corrections()),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        depot.versions.add(new VersionQuestionnaire("IDENTITE", 1, "Identité", List.of(
                new Question("NOM", "Nom", null, TypeQuestion.TEXTE, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, null, null, SourcesDeLaFicheUsager.NOM))),
                List.of(), MAINTENANT.minusSeconds(3600), Destination.INTERVENANT));
        String auDossier = usagers.parIdentifiant(INTERVENANTE, USAGER).orElseThrow().nomAffichage();
        Instant lueA = MAINTENANT.minusSeconds(7200);

        avecLeDossier.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER, "IDENTITE",
                Map.of("NOM", auDossier), new RemplirUnFormulaire.HorsLigne(1, MAINTENANT,
                Map.of("NOM", new ValeurDuDossierEmportee(auDossier, lueA)))));
        assertThat(depot.reponses.getLast().reponses()).containsEntry("NOM", auDossier);

        assertThatThrownBy(() -> avecLeDossier.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER,
                "IDENTITE", Map.of("NOM", "Jean Périmé"), new RemplirUnFormulaire.HorsLigne(1, MAINTENANT,
                Map.of("NOM", new ValeurDuDossierEmportee("Jean Périmé", lueA))))))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("« NOM » reprend la valeur du dossier au 2027-11-15 (« Jean Périmé »), qui est maintenant "
                        + "« %s » : la saisie est gardée en conflit pour être revue.".formatted(auDossier));
        assertThat(depot.reponses).hasSize(1);
        assertThat(new RemplirUnFormulaire.HorsLigne(1, MAINTENANT, null).dossier()).isEmpty();
    }

    @Test
    @DisplayName("les règles du moteur valent : obligatoire posé exigé, question masquée refusée")
    void reglesDuMoteur() {
        assertThatThrownBy(() -> remplir.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER,
                "GRILLE-CHUTE", Map.of("CHUTE", "OUI")))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("BLESSURE");
        assertThatThrownBy(() -> remplir.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER,
                "GRILLE-CHUTE", Map.of("CHUTE", "NON", "BLESSURE", "OUI")))).isInstanceOf(RegleMetierViolee.class);
        assertThat(depot.reponses).isEmpty();
    }

    @Test
    @DisplayName("refuse : questionnaire de l'usager, formulaire ou usager inconnus, rôle sans la permission")
    void refus() {
        assertThatThrownBy(() -> remplir.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER,
                "SYMPTOMES", Map.of("ESSOUFFLE", "OUI")))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("l'usager");
        assertThatThrownBy(() -> remplir.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER,
                "INCONNU", Map.of()))).isInstanceOf(RessourceIntrouvable.class);
        IdentifiantUsager ailleurs = new IdentifiantUsager(UUID.randomUUID());
        assertThatThrownBy(() -> remplir.fiches(INTERVENANTE, ailleurs)).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> remplir.offerts(en(Role.ROLE_TS_PILOTAGE))).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> remplir.offerts(INTERVENANTE.avecPermissions(Set.of())))
                .as("résolu sans la permission, le rôle codé ne suffit plus").isInstanceOf(AccesRefuse.class);
        assertThat(depot.reponses).isEmpty();
    }

    @Test
    @DisplayName("US-620 (4.6) : la version d'une fiche se relit même remplacée, et la correction s'y remplit")
    void versionDeLaFicheRemplacee() {
        UUID originale = remplir.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER, "GRILLE-CHUTE",
                Map.of("CHUTE", "NON")));
        depot.versions.add(grille(2, "Grille de chute révisée", Destination.INTERVENANT, MAINTENANT.minusSeconds(60)));

        VersionQuestionnaire version = remplir.versionDeLaFiche(INTERVENANTE, USAGER, originale);
        UUID corrective = remplir.corriger(INTERVENANTE, new RemplirUnFormulaire.Correction(USAGER, originale,
                Map.of("CHUTE", "OUI", "BLESSURE", "NON"), "Chute rapportée par la fille"));

        assertThat(remplir.offerts(INTERVENANTE)).extracting(VersionQuestionnaire::numeroVersion).containsExactly(2);
        assertThat(version.numeroVersion()).isEqualTo(1);
        assertThat(version.titre()).isEqualTo("Grille de chute");
        assertThat(depot.reponses).filteredOn(fiche -> fiche.identifiant().equals(corrective)).singleElement()
                .satisfies(fiche -> assertThat(fiche.numeroVersion()).as("la correction garde la version d'origine")
                        .isEqualTo(1));
    }

    @Test
    @DisplayName("US-620 (4.6) : la version d'une fiche est refusée hors des droits, d'une autre fiche ou d'un autre usager")
    void versionDeLaFicheRefusee() {
        UUID fiche = remplir.remplir(INTERVENANTE, new RemplirUnFormulaire.Commande(USAGER, "GRILLE-CHUTE",
                Map.of("CHUTE", "NON")));
        ReponseQuestionnaire deLUsager = ReponseQuestionnaire.soumettre(depot.versions.get(1),
                new ReponseQuestionnaire.Soumission(USAGER, CAPITALE, MAINTENANT, "inf.tremblay",
                        ModeCollecte.SAISIE_INTERVENANT, Map.of("ESSOUFFLE", "NON")));
        depot.enregistrerReponse(deLUsager);
        IdentifiantUsager autre = new IdentifiantUsager(UUID.randomUUID());
        usagers.enregistrer(Usager.reconstituer(autre, CAPITALE,
                new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"), "Tremblay", "Louise",
                        LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT, "adm.gagnon", MAINTENANT));

        assertThatThrownBy(() -> remplir.versionDeLaFiche(INTERVENANTE, USAGER, UUID.randomUUID()))
                .isInstanceOf(RessourceIntrouvable.class).hasMessage("Fiche introuvable pour cet usager.");
        assertThatThrownBy(() -> remplir.versionDeLaFiche(INTERVENANTE, autre, fiche))
                .as("la fiche d'un autre usager").isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> remplir.versionDeLaFiche(INTERVENANTE, USAGER, deLUsager.identifiant()))
                .as("une réponse de l'usager n'est pas une fiche").isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> remplir.versionDeLaFiche(INTERVENANTE, new IdentifiantUsager(UUID.randomUUID()),
                fiche)).isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("Usager introuvable");
        assertThatThrownBy(() -> remplir.versionDeLaFiche(en(Role.ROLE_TS_PILOTAGE), USAGER, fiche))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("une réponse de l'usager saisie par l'intervenant n'est pas une fiche")
    void reponseDeLUsagerExclue() {
        depot.enregistrerReponse(ReponseQuestionnaire.soumettre(depot.versions.get(1), new ReponseQuestionnaire.Soumission(
                USAGER, CAPITALE, MAINTENANT, "inf.tremblay", ModeCollecte.SAISIE_INTERVENANT,
                Map.of("ESSOUFFLE", "NON"))));
        assertThat(remplir.fiches(INTERVENANTE, USAGER)).isEmpty();
    }
}
