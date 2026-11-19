package ca.vinaitsolution.telesoin.domain.soutien;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Devis 16.7 — accès de soutien encadré (ADR-0037)")
class AccesDeSoutienTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant DEMANDE = Instant.parse("2026-11-19T09:00:00Z");
    private static final Instant APPROBATION = Instant.parse("2026-11-19T10:00:00Z");
    private static final DemandeDeSoutien QUATRE_HEURES = new DemandeDeSoutien("Diagnostic", "BIL-1",
            Set.of(PorteeDuSoutien.CONFIGURATION), 4);

    private static AccesDeSoutien demande() {
        return AccesDeSoutien.demander(UUID.randomUUID(), ICI, "soutien.a", QUATRE_HEURES, 8, DEMANDE);
    }

    private static AccesDeSoutien approuve() {
        return demande().approuver("admin.b", null, APPROBATION);
    }

    @Nested
    @DisplayName("la demande")
    class LaDemande {

        @Test
        void nOuvreRien() {
            AccesDeSoutien acces = demande();
            assertThat(acces.situationLe(APPROBATION)).isEqualTo(SituationDeLAcces.EN_ATTENTE);
            assertThat(acces.debut()).isEmpty();
            assertThat(acces.fin()).isEmpty();
            assertThat(acces.echeanceAuCalendrier(ZoneId.of("UTC"))).isEmpty();
            assertThat(acces.derniereDecision()).isEmpty();
            assertThat(acces.demandeur()).isEqualTo("soutien.a");
            assertThat(acces.demandeLe()).isEqualTo(DEMANDE);
            assertThat(acces.etablissement()).isEqualTo(ICI);
            assertThat(acces.demande()).isEqualTo(QUATRE_HEURES);
            assertThat(acces.decisions()).isEmpty();
        }

        @Test
        void neDepassePasLePlafond() {
            assertThatThrownBy(() -> AccesDeSoutien.demander(UUID.randomUUID(), ICI, "soutien.a", QUATRE_HEURES, 3,
                    DEMANDE)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("plafond");
        }

        @Test
        void exigeUneDemande() {
            assertThatThrownBy(() -> AccesDeSoutien.demander(UUID.randomUUID(), ICI, "soutien.a", null, 8, DEMANDE))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void exigeSonIdentiteComplete() {
            assertThatThrownBy(() -> new AccesDeSoutien(null, ICI, "s", QUATRE_HEURES, DEMANDE, List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesDeSoutien(UUID.randomUUID(), null, "s", QUATRE_HEURES, DEMANDE,
                    List.of())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesDeSoutien(UUID.randomUUID(), ICI, null, QUATRE_HEURES, DEMANDE,
                    List.of())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesDeSoutien(UUID.randomUUID(), ICI, " ", QUATRE_HEURES, DEMANDE,
                    List.of())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesDeSoutien(UUID.randomUUID(), ICI, "s", QUATRE_HEURES, null,
                    List.of())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AccesDeSoutien(UUID.randomUUID(), ICI, "s", QUATRE_HEURES, DEMANDE, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void validationDesChamps() {
            Set<PorteeDuSoutien> config = Set.of(PorteeDuSoutien.CONFIGURATION);
            assertThatThrownBy(() -> new DemandeDeSoutien(null, "B", config, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSoutien(" ", "B", config, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSoutien("x".repeat(1001), "B", config, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSoutien("M", null, config, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSoutien("M", " ", config, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSoutien("M", "x".repeat(65), config, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSoutien("M", "B", null, 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSoutien("M", "B", Set.of(), 1)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DemandeDeSoutien("M", "B", config, 0)).isInstanceOf(RegleMetierViolee.class);
            assertThat(new DemandeDeSoutien("M", "B", Set.of(PorteeDuSoutien.JOURNAL, PorteeDuSoutien.CONFIGURATION), 1)
                    .portees()).containsExactlyInAnyOrder(PorteeDuSoutien.CONFIGURATION, PorteeDuSoutien.JOURNAL);
        }

        @ParameterizedTest
        @EnumSource(PorteeDuSoutien.class)
        void chaquePorteeSeDit(PorteeDuSoutien portee) {
            assertThat(portee.libelle()).isNotBlank();
        }

        @ParameterizedTest
        @EnumSource(SituationDeLAcces.class)
        void chaqueSituationSeDit(SituationDeLAcces situation) {
            assertThat(situation.enClair()).isNotBlank();
        }
    }

    @Nested
    @DisplayName("l'approbation")
    class LApprobation {

        @Test
        void ouvreLAccesPourLaDureeDemandee() {
            AccesDeSoutien acces = approuve();
            assertThat(acces.situationLe(APPROBATION)).isEqualTo(SituationDeLAcces.EN_COURS);
            assertThat(acces.debut()).contains(APPROBATION);
            assertThat(acces.fin()).contains(Instant.parse("2026-11-19T14:00:00Z"));
            assertThat(acces.derniereDecision()).map(DecisionSurLAcces::nature).contains(NatureDeLaDecision.APPROBATION);
            assertThat(acces.echeanceAuCalendrier(ZoneId.of("America/Toronto")))
                    .contains(LocalDateTime.parse("2026-11-19T09:00"));
        }

        @Test
        void peutAccorderMoins() {
            assertThat(demande().approuver("admin.b", 1, APPROBATION).fin())
                    .contains(Instant.parse("2026-11-19T11:00:00Z"));
        }

        @ParameterizedTest
        @ValueSource(ints = {0, 5})
        void nAccordePasHorsBornes(int heures) {
            assertThatThrownBy(() -> demande().approuver("admin.b", heures, APPROBATION))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("de 1 à 4 h");
        }

        @Test
        void neVientPasDuDemandeur() {
            assertThatThrownBy(() -> demande().approuver("soutien.a", null, APPROBATION))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> demande().refuser("soutien.a", "non", APPROBATION))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        void neSeDecideQuUneFois() {
            assertThatThrownBy(() -> approuve().approuver("admin.c", null, APPROBATION))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà décidée");
            assertThatThrownBy(() -> approuve().refuser("admin.c", "non", APPROBATION))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void expireDeLuiMeme() {
            assertThat(approuve().situationLe(Instant.parse("2026-11-19T14:00:00Z")))
                    .isEqualTo(SituationDeLAcces.EXPIRE);
        }
    }

    @Nested
    @DisplayName("le refus et la révocation")
    class RefusEtRevocation {

        @Test
        void leRefusClotLaDemande() {
            AccesDeSoutien refuse = demande().refuser("admin.b", "Aucun billet", APPROBATION);
            assertThat(refuse.situationLe(APPROBATION)).isEqualTo(SituationDeLAcces.REFUSE);
            assertThat(refuse.fin()).isEmpty();
            assertThat(refuse.debut()).isEmpty();
        }

        @Test
        void laRevocationFermeALInstant() {
            Instant revocation = Instant.parse("2026-11-19T11:00:00Z");
            AccesDeSoutien revoque = approuve().revoquer("admin.b", "Terminé", revocation);
            assertThat(revoque.situationLe(revocation)).isEqualTo(SituationDeLAcces.REVOQUE);
            assertThat(revoque.situationLe(Instant.parse("2026-11-19T10:30:00Z"))).isEqualTo(SituationDeLAcces.EN_COURS);
            assertThat(revoque.fin()).contains(revocation);
            assertThat(revoque.decisions()).hasSize(2);
        }

        @Test
        void neRevoquePasCeQuiNEstPasEnCours() {
            assertThatThrownBy(() -> demande().revoquer("admin.b", "x", APPROBATION))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Seul un accès en cours");
            Instant revocation = Instant.parse("2026-11-19T11:00:00Z");
            AccesDeSoutien revoque = approuve().revoquer("admin.b", "Terminé", revocation);
            assertThatThrownBy(() -> revoque.revoquer("admin.b", "encore", revocation.plusSeconds(1)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void suitesDeDecisionsInvalides() {
            DecisionSurLAcces approbation = new DecisionSurLAcces(NatureDeLaDecision.APPROBATION, "a", null,
                    APPROBATION, Optional.of(APPROBATION.plusSeconds(60)));
            DecisionSurLAcces refus = new DecisionSurLAcces(NatureDeLaDecision.REFUS, "a", "m", APPROBATION,
                    Optional.empty());
            DecisionSurLAcces revocation = new DecisionSurLAcces(NatureDeLaDecision.REVOCATION, "a", "m",
                    APPROBATION, Optional.empty());
            for (List<DecisionSurLAcces> suite : List.of(List.of(revocation), List.of(refus, revocation),
                    List.of(approbation, refus), List.of(approbation, revocation, revocation))) {
                assertThatThrownBy(() -> new AccesDeSoutien(UUID.randomUUID(), ICI, "s", QUATRE_HEURES, DEMANDE, suite))
                        .isInstanceOf(RegleMetierViolee.class);
            }
        }

        @Test
        void validationDesDecisions() {
            Optional<Instant> apres = Optional.of(APPROBATION.plusSeconds(60));
            assertThatThrownBy(() -> new DecisionSurLAcces(null, "a", null, APPROBATION, apres))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionSurLAcces(NatureDeLaDecision.APPROBATION, null, null, APPROBATION, apres))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionSurLAcces(NatureDeLaDecision.APPROBATION, " ", null, APPROBATION, apres))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionSurLAcces(NatureDeLaDecision.APPROBATION, "a", null, null, apres))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionSurLAcces(NatureDeLaDecision.APPROBATION, "a", null, APPROBATION, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionSurLAcces(NatureDeLaDecision.REFUS, "a", "x".repeat(1001), APPROBATION,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionSurLAcces(NatureDeLaDecision.REFUS, "a", null, APPROBATION,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionSurLAcces(NatureDeLaDecision.REFUS, "a", " ", APPROBATION,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionSurLAcces(NatureDeLaDecision.REFUS, "a", "m", APPROBATION, apres))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionSurLAcces(NatureDeLaDecision.APPROBATION, "a", null, APPROBATION,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DecisionSurLAcces(NatureDeLaDecision.APPROBATION, "a", null, APPROBATION,
                    Optional.of(APPROBATION))).isInstanceOf(RegleMetierViolee.class);
            assertThat(new DecisionSurLAcces(NatureDeLaDecision.APPROBATION, "a", "ok", APPROBATION, apres).motif())
                    .isEqualTo("ok");
        }
    }

    @Nested
    @DisplayName("l'usage")
    class LUsage {

        @Test
        void produitUnActeRattache() {
            AccesDeSoutien acces = approuve();
            UUID identifiant = UUID.randomUUID();
            ActeDuSoutien acte = acces.utiliser(identifiant, "soutien.a", PorteeDuSoutien.CONFIGURATION, APPROBATION);
            assertThat(acte).isEqualTo(new ActeDuSoutien(identifiant, acces.identifiant(), ICI,
                    PorteeDuSoutien.CONFIGURATION, "soutien.a", APPROBATION));
        }

        @Test
        void refuseHorsDeLaSituationDeLaPorteeOuDuDemandeur() {
            assertThatThrownBy(() -> demande().utiliser(UUID.randomUUID(), "soutien.a", PorteeDuSoutien.CONFIGURATION,
                    APPROBATION)).isInstanceOf(AccesRefuse.class).hasMessageContaining("En attente");
            assertThatThrownBy(() -> approuve().utiliser(UUID.randomUUID(), "soutien.z", PorteeDuSoutien.CONFIGURATION,
                    APPROBATION)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> approuve().utiliser(UUID.randomUUID(), "soutien.a", PorteeDuSoutien.JOURNAL,
                    APPROBATION)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        void validationDesActes() {
            UUID un = UUID.randomUUID();
            PorteeDuSoutien p = PorteeDuSoutien.JOURNAL;
            assertThatThrownBy(() -> new ActeDuSoutien(null, un, ICI, p, "a", DEMANDE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDuSoutien(un, null, ICI, p, "a", DEMANDE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDuSoutien(un, un, null, p, "a", DEMANDE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDuSoutien(un, un, ICI, null, "a", DEMANDE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDuSoutien(un, un, ICI, p, null, DEMANDE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDuSoutien(un, un, ICI, p, " ", DEMANDE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDuSoutien(un, un, ICI, p, "a", null)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
