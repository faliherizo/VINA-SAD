package ca.vinaitsolution.telesoin.domain.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.facturation.RapprochementDeFacture.LigneRapprochee;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Lecture, rapprochement et décision des factures de prestataires (critère 9.1, ADR-0067). */
@DisplayName("Facturation des prestataires : lecture, rapprochement, décision")
class FacturationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final LocalDate JOUR = LocalDate.of(2027, 3, 2);
    private static final Instant LE = Instant.parse("2027-03-10T15:00:00Z");
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur REPAS = new IdentifiantValeur(UUID.randomUUID());

    private static Tarif tarif(IdentifiantValeur service, UniteDeTarif unite, long prix) {
        return new Tarif(UUID.randomUUID(), ICI, UUID.randomUUID(), service, unite, prix, JOUR.minusDays(30),
                Optional.empty(), "pil", LE);
    }

    private static LigneDeFacture ligne(int rang, String nam, String service, String quantite, long montant) {
        return new LigneDeFacture(rang, nam, JOUR, service, new BigDecimal(quantite), montant);
    }

    private static FaitsDuPrestataire faits(Set<String> dejaFactures) {
        return new FaitsDuPrestataire(Map.of("TREL48531216", LOUISE), Map.of("AIDE", AIDE, "REPAS", REPAS),
                List.of(new FaitsDuPrestataire.Couverture(AIDE, JOUR.minusDays(30), Optional.empty())),
                List.of(tarif(AIDE, UniteDeTarif.HEURE, 3_500), tarif(REPAS, UniteDeTarif.VISITE, 900)),
                List.of(new FaitsDuPrestataire.Autorisation(LOUISE, AIDE, JOUR.minusDays(10).atStartOfDay(TORONTO)
                        .toInstant(), Optional.empty())),
                List.of(new FaitsDuPrestataire.Realise(LOUISE, AIDE, JOUR, Duration.ofMinutes(90),
                        FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE),
                        new FaitsDuPrestataire.Realise(LOUISE, REPAS, JOUR, Duration.ofMinutes(15),
                                FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE)),
                dejaFactures);
    }

    @Test
    @DisplayName("une unité facturée autre que celle du tarif est un écart; une quantité convertie se compare au centième")
    void unites() {
        LigneDeFacture visites = new LigneDeFacture(1, "TREL48531216", JOUR, "AIDE", new BigDecimal("1.5"), 5_250,
                Optional.of(UniteDeTarif.VISITE));
        LigneDeFacture minutes = new LigneDeFacture(1, "TREL48531216", JOUR, "AIDE", new BigDecimal("1.333333"), 4_667,
                Optional.of(UniteDeTarif.HEURE));
        FaitsDuPrestataire base = faits(Set.of());
        FaitsDuPrestataire quatreVingtsMinutes = new FaitsDuPrestataire(base.usagers(), base.services(),
                base.couvertures(), base.tarifs(), base.autorisations(), List.of(new FaitsDuPrestataire.Realise(LOUISE,
                AIDE, JOUR, Duration.ofMinutes(80), FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE)), Set.of());
        assertThat(RapprochementDeFacture.rapprocher(List.of(visites), base, TORONTO).getFirst().ecarts())
                .containsExactly(EcartDeFacture.UNITE_DIFFERENTE);
        assertThat(RapprochementDeFacture.rapprocher(List.of(minutes), quatreVingtsMinutes, TORONTO).getFirst()
                .concorde()).isTrue();
    }

    @Test
    @DisplayName("une ligne concorde quand tout s'accorde : usager, entente, tarif, mandat, quantité réalisée")
    void concordante() {
        List<LigneRapprochee> lues = RapprochementDeFacture.rapprocher(List.of(ligne(1, "TREL48531216", "AIDE", "1.5",
                5_250)), faits(Set.of()), TORONTO);
        assertThat(lues).singleElement().satisfies(ligne -> {
            assertThat(ligne.concorde()).isTrue();
            assertThat(ligne.montantAttendu()).contains(5_250L);
        });
        FaitsDuPrestataire borne = faits(Set.of());
        FaitsDuPrestataire mandatBorne = new FaitsDuPrestataire(borne.usagers(), borne.services(), borne.couvertures(),
                borne.tarifs(), List.of(new FaitsDuPrestataire.Autorisation(LOUISE, AIDE, JOUR.minusDays(10)
                .atStartOfDay(TORONTO).toInstant(), Optional.of(JOUR.plusDays(5).atStartOfDay(TORONTO).toInstant()))),
                borne.realises(), Set.of());
        assertThat(RapprochementDeFacture.rapprocher(List.of(ligne(1, "TREL48531216", "AIDE", "1.5", 5_250)),
                mandatBorne, TORONTO).getFirst().concorde()).isTrue();
        FaitsDuPrestataire.Couverture couverture = new FaitsDuPrestataire.Couverture(AIDE, JOUR, Optional.of(JOUR));
        assertThat(couverture.couvre(AIDE, JOUR)).isTrue();
        assertThat(couverture.couvre(AIDE, JOUR.minusDays(1))).isFalse();
        assertThat(couverture.couvre(AIDE, JOUR.plusDays(1))).isFalse();
    }

    @Test
    @DisplayName("chaque écart : doublon, usager et service inconnus, hors entente, non autorisé, quantité, tarif")
    void ecarts() {
        List<LigneRapprochee> lues = RapprochementDeFacture.rapprocher(List.of(
                ligne(1, "TREL48531216", "AIDE", "2", 7_000), ligne(2, "TREL48531216", "AIDE", "1", 3_500),
                ligne(3, "GAGP48531216", "INCONNU", "1", 100), ligne(4, "TREL48531216", "REPAS", "2", 1_000)),
                faits(Set.of()), TORONTO);
        assertThat(lues.get(0).ecarts()).containsExactly(EcartDeFacture.QUANTITE_EXCEDENTAIRE);
        assertThat(lues.get(1).ecarts()).containsExactly(EcartDeFacture.EN_DOUBLE);
        assertThat(lues.get(2).ecarts()).containsExactlyInAnyOrder(EcartDeFacture.USAGER_INCONNU,
                EcartDeFacture.SERVICE_INCONNU);
        assertThat(lues.get(2).montantAttendu()).isEmpty();
        assertThat(lues.get(3).ecarts()).containsExactlyInAnyOrder(EcartDeFacture.HORS_ENTENTE,
                EcartDeFacture.NON_AUTORISE, EcartDeFacture.REALISE_HORS_MANDAT, EcartDeFacture.MONTANT_HORS_TARIF);
        FaitsDuPrestataire sansTarifNiRealise = new FaitsDuPrestataire(Map.of("TREL48531216", LOUISE),
                Map.of("AIDE", AIDE), List.of(), List.of(), List.of(new FaitsDuPrestataire.Autorisation(LOUISE, AIDE,
                JOUR.minusDays(10).atStartOfDay(TORONTO).toInstant(), Optional.of(JOUR.atStartOfDay(TORONTO)
                .toInstant()))), List.of(new FaitsDuPrestataire.Realise(LOUISE, AIDE, JOUR.minusDays(1),
                Duration.ofHours(1), FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE),
                new FaitsDuPrestataire.Realise(LOUISE, REPAS, JOUR, Duration.ofHours(1),
                        FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE),
                new FaitsDuPrestataire.Realise(new IdentifiantUsager(UUID.randomUUID()), AIDE, JOUR,
                        Duration.ofHours(1), FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE)),
                Set.of("TREL48531216|2027-03-02|AIDE"));
        assertThat(RapprochementDeFacture.rapprocher(List.of(ligne(1, "TREL48531216", "AIDE", "1", 3_500)),
                sansTarifNiRealise, TORONTO).getFirst().ecarts()).containsExactlyInAnyOrder(EcartDeFacture.EN_DOUBLE,
                EcartDeFacture.HORS_ENTENTE, EcartDeFacture.TARIF_ABSENT, EcartDeFacture.NON_AUTORISE,
                EcartDeFacture.NON_REALISE);
        FaitsDuPrestataire autreService = new FaitsDuPrestataire(Map.of("TREL48531216", LOUISE), Map.of("AIDE", AIDE),
                List.of(), List.of(), List.of(new FaitsDuPrestataire.Autorisation(LOUISE, REPAS, JOUR.atStartOfDay(TORONTO)
                .toInstant(), Optional.empty()), new FaitsDuPrestataire.Autorisation(new IdentifiantUsager(
                UUID.randomUUID()), AIDE, JOUR.atStartOfDay(TORONTO).toInstant(), Optional.empty()),
                new FaitsDuPrestataire.Autorisation(LOUISE, AIDE, JOUR.plusDays(1).atStartOfDay(TORONTO).toInstant(),
                        Optional.empty())), List.of(new FaitsDuPrestataire.Realise(LOUISE, AIDE, JOUR,
                Duration.ofHours(1), FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE)), Set.of());
        assertThat(RapprochementDeFacture.rapprocher(List.of(ligne(1, "TREL48531216", "AIDE", "5", 100)), autreService,
                TORONTO).getFirst().ecarts()).contains(EcartDeFacture.NON_AUTORISE)
                .doesNotContain(EcartDeFacture.QUANTITE_EXCEDENTAIRE);
        assertThat(EcartDeFacture.EN_DOUBLE.enClair()).contains("déjà facturé");
        assertThat(new LigneRapprochee(ligne(1, "N", "S", "1", 1), Set.of(), null).montantAttendu()).isEmpty();
    }

    @Test
    @DisplayName("conciliation par prestataire : seul le réalisé du prestataire, sous son mandat, compte (US-616)")
    void conciliationParPrestataire() {
        FaitsDuPrestataire base = faits(Set.of());
        FaitsDuPrestataire.Realise parLeClsc = new FaitsDuPrestataire.Realise(LOUISE, AIDE, JOUR,
                Duration.ofMinutes(90), FaitsDuPrestataire.RenduPar.UN_AUTRE);
        FaitsDuPrestataire.Realise parLePrestataire = new FaitsDuPrestataire.Realise(LOUISE, AIDE, JOUR,
                Duration.ofMinutes(60), FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE);
        LigneDeFacture uneHeureEtDemie = ligne(1, "TREL48531216", "AIDE", "1.5", 5_250);
        FaitsDuPrestataire clscSeul = new FaitsDuPrestataire(base.usagers(), base.services(), base.couvertures(),
                base.tarifs(), base.autorisations(), List.of(parLeClsc), Set.of());
        assertThat(RapprochementDeFacture.rapprocher(List.of(uneHeureEtDemie), clscSeul, TORONTO).getFirst().ecarts())
                .containsExactly(EcartDeFacture.REALISE_HORS_MANDAT);
        FaitsDuPrestataire lesDeux = new FaitsDuPrestataire(base.usagers(), base.services(), base.couvertures(),
                base.tarifs(), base.autorisations(), List.of(parLeClsc, parLePrestataire), Set.of());
        assertThat(RapprochementDeFacture.rapprocher(List.of(uneHeureEtDemie), lesDeux, TORONTO).getFirst().ecarts())
                .as("seule l'heure du prestataire compte").containsExactly(EcartDeFacture.QUANTITE_EXCEDENTAIRE);
        assertThat(RapprochementDeFacture.rapprocher(List.of(ligne(1, "TREL48531216", "AIDE", "1", 3_500)), lesDeux,
                TORONTO).getFirst().concorde()).isTrue();
        FaitsDuPrestataire sansMandat = new FaitsDuPrestataire(base.usagers(), base.services(), base.couvertures(),
                base.tarifs(), List.of(), List.of(parLePrestataire), Set.of());
        assertThat(RapprochementDeFacture.rapprocher(List.of(ligne(1, "TREL48531216", "AIDE", "1", 3_500)),
                sansMandat, TORONTO).getFirst().ecarts()).containsExactlyInAnyOrder(EcartDeFacture.NON_AUTORISE,
                EcartDeFacture.REALISE_HORS_MANDAT);
        assertThat(EcartDeFacture.REALISE_HORS_MANDAT.enClair()).contains("prestataire sous son mandat");
    }

    @Test
    @DisplayName("quantité réalisée : heures au centième, ou nombre de visites")
    void quantites() {
        List<FaitsDuPrestataire.Realise> deux = List.of(new FaitsDuPrestataire.Realise(LOUISE, AIDE, JOUR,
                Duration.ofMinutes(50), FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE),
                new FaitsDuPrestataire.Realise(LOUISE, AIDE, JOUR, Duration.ofMinutes(45),
                        FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE));
        assertThat(RapprochementDeFacture.quantite(deux, UniteDeTarif.HEURE)).isEqualByComparingTo("1.58");
        assertThat(RapprochementDeFacture.quantite(deux, UniteDeTarif.VISITE)).isEqualByComparingTo("2");
        assertThat(UniteDeTarif.VISITE.enClair()).isEqualTo("visite");
    }

    @Test
    @DisplayName("un tarif : période, prix positif, montant arrondi au cent")
    void tarifs() {
        Tarif tarif = tarif(AIDE, UniteDeTarif.HEURE, 3_333);
        assertThat(tarif.montant(new BigDecimal("1.5"))).isEqualTo(5_000);
        assertThat(tarif.couvre(AIDE, JOUR)).isTrue();
        assertThat(tarif.couvre(REPAS, JOUR)).isFalse();
        assertThat(tarif.couvre(AIDE, JOUR.minusDays(31))).isFalse();
        Tarif borne = new Tarif(UUID.randomUUID(), ICI, UUID.randomUUID(), AIDE, UniteDeTarif.HEURE, 1, JOUR,
                Optional.of(JOUR), "p", LE);
        assertThat(borne.couvre(AIDE, JOUR.plusDays(1))).isFalse();
        assertThat(new Tarif(UUID.randomUUID(), ICI, UUID.randomUUID(), AIDE, UniteDeTarif.HEURE, 1, JOUR, null, "p",
                LE).au()).isEmpty();
        assertThatThrownBy(() -> new Tarif(UUID.randomUUID(), ICI, UUID.randomUUID(), AIDE, UniteDeTarif.HEURE, 0,
                JOUR, Optional.empty(), "p", LE)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Tarif(UUID.randomUUID(), ICI, UUID.randomUUID(), AIDE, UniteDeTarif.HEURE, 1,
                JOUR, Optional.of(JOUR.minusDays(1)), "p", LE)).isInstanceOf(RegleMetierViolee.class);
        UUID id = UUID.randomUUID();
        Object[] valide = {id, ICI, id, AIDE, UniteDeTarif.HEURE, JOUR, "p", LE};
        for (int manque = 0; manque < valide.length; manque++) {
            Object[] champs = valide.clone();
            champs[manque] = null;
            assertThatThrownBy(() -> new Tarif((UUID) champs[0], (IdentifiantEtablissement) champs[1], (UUID) champs[2],
                    (IdentifiantValeur) champs[3], (UniteDeTarif) champs[4], 1, (LocalDate) champs[5],
                    Optional.empty(), (String) champs[6], (Instant) champs[7])).isInstanceOf(RegleMetierViolee.class);
        }
        assertThatThrownBy(() -> new Tarif(id, ICI, id, AIDE, UniteDeTarif.HEURE, 1, JOUR, Optional.empty(), " ", LE))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("une ligne exige rang, NAM, jour, service, quantité positive et montant non négatif")
    void lignes() {
        Object[][] fautives = {{0, "N", JOUR, "S", BigDecimal.ONE}, {1, null, JOUR, "S", BigDecimal.ONE},
                {1, " ", JOUR, "S", BigDecimal.ONE}, {1, "N", null, "S", BigDecimal.ONE},
                {1, "N", JOUR, null, BigDecimal.ONE}, {1, "N", JOUR, " ", BigDecimal.ONE}, {1, "N", JOUR, "S", null}};
        for (Object[] champs : fautives) {
            assertThatThrownBy(() -> new LigneDeFacture((int) champs[0], (String) champs[1], (LocalDate) champs[2],
                    (String) champs[3], (BigDecimal) champs[4], 1)).isInstanceOf(RegleMetierViolee.class);
        }
        assertThatThrownBy(() -> new LigneDeFacture(1, "N", JOUR, "S", BigDecimal.ONE, -1))
                .isInstanceOf(RegleMetierViolee.class);
    }

    private static FactureDePrestataire facture(List<LigneRapprochee> lignes) {
        return new FactureDePrestataire(UUID.randomUUID(), ICI, UUID.randomUUID(), " F-2027-03 ", JOUR.minusDays(1),
                JOUR.plusDays(1), "pil", LE, lignes, null);
    }

    @Test
    @DisplayName("une facture totalise ses montants et se décide une fois, motivée s'il le faut")
    void decision() {
        LigneRapprochee concordante = new LigneRapprochee(ligne(1, "N", "S", "1", 5_000), Set.of(), Optional.of(5_000L));
        LigneRapprochee enEcart = new LigneRapprochee(ligne(2, "N", "S", "1", 2_000),
                Set.of(EcartDeFacture.NON_REALISE), Optional.empty());
        FactureDePrestataire facture = facture(List.of(concordante, enEcart));
        assertThat(facture.numero()).isEqualTo("F-2027-03");
        assertThat(facture.montantFacture()).isEqualTo(7_000);
        assertThat(facture.montantEnEcart()).isEqualTo(2_000);
        assertThat(facture.lignesEnEcart()).isEqualTo(1);
        assertThatThrownBy(() -> facture.decider(new FactureDePrestataire.Decision(FactureDePrestataire.Issue.APPROUVEE,
                null, "pil", LE))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("exige un motif");
        FactureDePrestataire approuvee = facture.decider(new FactureDePrestataire.Decision(
                FactureDePrestataire.Issue.APPROUVEE, " Service rendu hors plateforme ", "pil", LE));
        assertThat(approuvee.decision().orElseThrow().motif()).isEqualTo("Service rendu hors plateforme");
        assertThatThrownBy(() -> approuvee.decider(new FactureDePrestataire.Decision(
                FactureDePrestataire.Issue.CONTESTEE, "x", "pil", LE))).isInstanceOf(RegleMetierViolee.class);
        FactureDePrestataire nette = facture(List.of(concordante));
        assertThat(nette.decider(new FactureDePrestataire.Decision(FactureDePrestataire.Issue.APPROUVEE, "", "pil", LE))
                .decision()).isPresent();
        assertThatThrownBy(() -> nette.decider(new FactureDePrestataire.Decision(FactureDePrestataire.Issue.CONTESTEE,
                "", "pil", LE))).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new FactureDePrestataire.Decision(FactureDePrestataire.Issue.CONTESTEE,
                "x".repeat(501), "p", LE)).isInstanceOf(RegleMetierViolee.class);
        for (Object[] manque : new Object[][] {{null, "p", LE}, {FactureDePrestataire.Issue.APPROUVEE, null, LE},
                {FactureDePrestataire.Issue.APPROUVEE, " ", LE}, {FactureDePrestataire.Issue.APPROUVEE, "p", null}}) {
            assertThatThrownBy(() -> new FactureDePrestataire.Decision((FactureDePrestataire.Issue) manque[0], "m",
                    (String) manque[1], (Instant) manque[2])).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("une facture a un prestataire, un numéro, une période cohérente, un auteur et des lignes")
    void invariantsDeLaFacture() {
        List<LigneRapprochee> lignes = List.of(new LigneRapprochee(ligne(1, "N", "S", "1", 1), Set.of(), null));
        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> new FactureDePrestataire(id, ICI, id, "F", JOUR, JOUR.minusDays(1), "p", LE, lignes,
                null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new FactureDePrestataire(id, ICI, id, null, JOUR, JOUR, "p", LE, lignes, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new FactureDePrestataire(id, ICI, id, "x".repeat(61), JOUR, JOUR, "p", LE, lignes,
                null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new FactureDePrestataire(id, ICI, id, "F", JOUR, JOUR, "p", LE, List.of(), null))
                .isInstanceOf(RegleMetierViolee.class);
        Object[] valide = {id, ICI, id, JOUR, JOUR, "p", LE};
        for (int manque = 0; manque < valide.length; manque++) {
            Object[] champs = valide.clone();
            champs[manque] = null;
            assertThatThrownBy(() -> new FactureDePrestataire((UUID) champs[0], (IdentifiantEtablissement) champs[1],
                    (UUID) champs[2], "F", (LocalDate) champs[3], (LocalDate) champs[4], (String) champs[5],
                    (Instant) champs[6], lignes, Optional.empty())).isInstanceOf(RegleMetierViolee.class);
        }
        assertThatThrownBy(() -> new FactureDePrestataire(id, ICI, id, "F", JOUR, JOUR, " ", LE, lignes, null))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
