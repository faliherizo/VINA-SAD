package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Avoir;
import ca.vinaitsolution.telesoin.domain.facturationusagers.CumulAuVolume;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DeclarationDuTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotAvoirs;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotGrillesDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotRelevesClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotTypesDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EffectifsDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EmissionConcurrente;
import ca.vinaitsolution.telesoin.domain.facturationusagers.FacturationDuType;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Geste;
import ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ItemDuBordereau;
import ca.vinaitsolution.telesoin.domain.facturationusagers.LigneDuReleve;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ModeleDeLicence;
import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDejaClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Montant;
import ca.vinaitsolution.telesoin.domain.facturationusagers.PeriodeSuspendue;
import ca.vinaitsolution.telesoin.domain.facturationusagers.PrixDeLItem;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ReleveClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuiviDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuivisDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TotauxDuReleve;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.UsagerPseudonymise;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-630 (ADR-0250) — contrat des ports de la facturation des usagers, joué sur chaque SGBD : la grille se versionne et
 * la plus haute fait foi; la dernière déclaration du type de suivi fait foi; un relevé clos se relit à l'identique, son
 * empreinte intacte, et ne se clôt qu'une fois; les avoirs se numérotent sans doublon; les suivis du mois se lisent avec
 * leurs suspensions; rien ne franchit l'établissement.
 */
public interface ContratDeLaFacturationDesUsagers extends DocumentationCliniqueDuContratJpa {

    MoisDeFacturation MARS = MoisDeFacturation.de("2027-03");
    Instant SAISIE = Instant.parse("2027-04-02T15:00:00Z");
    SelDePseudonymisation SEL = new SelDePseudonymisation(1, "sel-du-contrat-de-facturation");

    DepotGrillesDePrix depotDesGrilles();

    DepotTypesDeSuivi depotDesTypes();

    DepotRelevesClos depotDesReleves();

    DepotAvoirs depotDesAvoirs();

    SuivisDuMois suivisDuMois();

    private DepotGrillesDePrix grilles() {
        return sousLaPortee(DepotGrillesDePrix.class, depotDesGrilles());
    }

    private DepotTypesDeSuivi types() {
        return sousLaPortee(DepotTypesDeSuivi.class, depotDesTypes());
    }

    private DepotRelevesClos releves() {
        return sousLaPortee(DepotRelevesClos.class, depotDesReleves());
    }

    private DepotAvoirs avoirs() {
        return sousLaPortee(DepotAvoirs.class, depotDesAvoirs());
    }

    private static GrilleDePrix grille(IdentifiantEtablissement ici, int version, String coutLongTerme) {
        return new GrilleDePrix(ici, version, ModeleDeLicence.USAGERS, List.of(
                new PrixDeLItem(ItemDuBordereau.ITEM_11, 1, Montant.de(coutLongTerme), 3715L),
                new PrixDeLItem(ItemDuBordereau.ITEM_12, 1, Montant.de("60.50"), null)), 80, SAISIE, "vina");
    }

    private static ReleveClos releveClos(IdentifiantEtablissement ici, MoisDeFacturation mois) {
        CumulAuVolume courtTerme = new CumulAuVolume(4, 1412L, 0L, -113L, false);
        CumulAuVolume longTerme = new CumulAuVolume(9, null, null, null, true);
        TotauxDuReleve totaux = new TotauxDuReleve(ici, mois, ModeleDeLicence.USAGERS, 1, 2,
                new EffectifsDuMois(3, 1, 1, 3, 1, 2, 1),
                new FacturationDuType(TypeDeSuivi.COURT_TERME, 1, Montant.de("60.50"), Montant.de("5.04"), courtTerme),
                new FacturationDuType(TypeDeSuivi.LONG_TERME, 2, Montant.de("120"), Montant.de("20.00"), longTerme),
                Montant.de("25.04"));
        List<LigneDuReleve> lignes = List.of(
                new LigneDuReleve(UsagerPseudonymise.de(new IdentifiantUsager(UUID.randomUUID()), SEL),
                        TypeDeSuivi.COURT_TERME, false),
                new LigneDuReleve(UsagerPseudonymise.de(new IdentifiantUsager(UUID.randomUUID()), SEL),
                        TypeDeSuivi.LONG_TERME, true),
                new LigneDuReleve(UsagerPseudonymise.de(new IdentifiantUsager(UUID.randomUUID()), SEL),
                        TypeDeSuivi.LONG_TERME, false));
        return ReleveClos.clore(totaux, lignes, SEL.version(), new Geste("vina", SAISIE));
    }

    private static LocalDateTime enBase(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    /* Midi à Montréal : le jour civil est le même dans le fuseau de l'établissement et en UTC. */
    private static Instant midi(String jour) {
        return LocalDate.parse(jour).atTime(17, 0).toInstant(ZoneOffset.UTC);
    }

    /** Un épisode de suivi de cet établissement, ouvert et peut-être clos à ces jours. */
    private UUID episodeDu(IdentifiantEtablissement ici, String debut, String fin) {
        UUID episode = UUID.randomUUID();
        IdentifiantUsager usager = usagerAuRegistre(ici, "Facturation", "Essai");
        jdbcDeLApplication().update("insert into episode_suivi (id, usager_id, etablissement, etat, active_a, cloture_a) "
                        + "values (?, ?, ?, ?, ?, ?)", dialecte().versBase(episode), dialecte().versBase(usager.valeur()),
                ici.code(), fin == null ? "ACTIF" : "TERMINE_COMME_PREVU", enBase(midi(debut)),
                enBase(fin == null ? null : midi(fin)));
        return episode;
    }

    private void transition(UUID episode, String etat, String jour) {
        jdbcDeLApplication().update("insert into episode_suivi_transition (id, episode_id, etat, survenue_a, auteur) "
                        + "values (?, ?, ?, ?, 'essai.contrat')", dialecte().versBase(UUID.randomUUID()),
                dialecte().versBase(episode), etat, enBase(midi(jour)));
    }

    @Test
    @DisplayName("la grille se versionne : la plus haute fait foi, chaque version garde ses prix, une version ne se reprend pas")
    default void grillesVersionnees() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        grilles().ajouter(grille(ici, 1, "120"));
        grilles().ajouter(grille(ici, 2, "125.75"));

        assertThat(grilles().enVigueur(ici)).contains(grille(ici, 2, "125.75"));
        assertThat(grilles().version(ici, 1)).contains(grille(ici, 1, "120"));
        assertThat(grilles().versions(ici)).extracting(GrilleDePrix::version).containsExactly(2, 1);
        assertThat(grilles().version(ici, 3)).isEmpty();
        assertThatThrownBy(() -> grilles().ajouter(grille(ici, 2, "130"))).isInstanceOf(EmissionConcurrente.class);
        assertThat(grilles().enVigueur(ailleurs)).isEmpty();
        assertThat(grilles().versions(ailleurs)).isEmpty();
    }

    @Test
    @DisplayName("la dernière déclaration du type de suivi fait foi; l'historique se relit dans l'ordre")
    default void typesDeSuivi() {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID episode = episodeDu(ici, "2027-01-10", null);
        UUID sansDeclaration = episodeDu(ici, "2027-01-11", null);
        DeclarationDuTypeDeSuivi premiere = new DeclarationDuTypeDeSuivi(episode, ici, TypeDeSuivi.COURT_TERME,
                LocalDate.of(2027, 3, 1), null, "inf.roy", SAISIE);
        DeclarationDuTypeDeSuivi seconde = new DeclarationDuTypeDeSuivi(episode, ici, TypeDeSuivi.LONG_TERME,
                null, "Suivi prolongé", "inf.roy", SAISIE.plusSeconds(60));
        types().ajouter(premiere);
        types().ajouter(seconde);

        assertThat(types().historique(ici, episode)).containsExactly(premiere, seconde);
        assertThat(types().enVigueur(ici, Set.of(episode, sansDeclaration)))
                .isEqualTo(Map.of(episode, TypeDeSuivi.LONG_TERME));
        assertThat(types().enVigueur(ici, Set.of())).isEmpty();
        assertThat(types().historique(etablissementNeuf(), episode)).isEmpty();
    }

    @Test
    @DisplayName("un relevé clos se relit à l'identique, empreinte intacte, et un mois ne se clôt qu'une fois")
    default void relevesClos() {
        IdentifiantEtablissement ici = etablissementNeuf();
        ReleveClos fevrier = releveClos(ici, MoisDeFacturation.de("2027-02"));
        ReleveClos mars = releveClos(ici, MARS);
        releves().ajouter(fevrier);
        releves().ajouter(mars);

        ReleveClos relu = releves().de(ici, MARS).orElseThrow();
        assertThat(relu).isEqualTo(mars);
        assertThat(relu.estIntegre()).isTrue();
        assertThat(releves().entre(ici, MoisDeFacturation.de("2027-01"), MARS)).containsExactly(fevrier, mars);
        assertThat(releves().entre(ici, MARS, MoisDeFacturation.de("2027-12"))).containsExactly(mars);
        assertThat(releves().de(ici, MoisDeFacturation.de("2027-04"))).isEmpty();
        assertThatThrownBy(() -> releves().ajouter(releveClos(ici, MARS))).isInstanceOf(MoisDejaClos.class);
        assertThat(releves().de(etablissementNeuf(), MARS)).isEmpty();
    }

    @Test
    @DisplayName("les avoirs d'un mois clos se relisent par numéro; un numéro déjà pris est refusé")
    default void avoirsNumerotes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        releves().ajouter(releveClos(ici, MARS));
        Avoir premier = new Avoir(UUID.randomUUID(), ici, MARS, 1, Montant.de("5.04"), "Usager facturé en double",
                SAISIE, "vina");
        Avoir second = new Avoir(UUID.randomUUID(), ici, MARS, 2, Montant.de("1"), "Arrondi", SAISIE, "vina");
        avoirs().ajouter(second);
        avoirs().ajouter(premier);

        assertThat(avoirs().du(ici, MARS)).containsExactly(premier, second);
        assertThatThrownBy(() -> avoirs().ajouter(new Avoir(UUID.randomUUID(), ici, MARS, 2, Montant.de("1"),
                "Concurrent", SAISIE, "vina"))).isInstanceOf(EmissionConcurrente.class);
        assertThat(avoirs().du(ici, MoisDeFacturation.de("2027-02"))).isEmpty();
    }

    @Test
    @DisplayName("les suivis du mois : ouverts au moins un jour, au calendrier de l'établissement, avec leurs suspensions")
    default void suivisLusPourLeMois() {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID avant = episodeDu(ici, "2027-01-05", null);
        UUID suspendu = episodeDu(ici, "2027-03-02", null);
        transition(suspendu, "SUSPENDU", "2027-03-05");
        transition(suspendu, "ACTIF", "2027-03-09");
        transition(suspendu, "SUSPENDU", "2027-03-20");
        UUID termine = episodeDu(ici, "2026-12-01", "2027-03-15");
        episodeDu(ici, "2026-10-01", "2027-02-27");
        episodeDu(ici, "2027-04-01", null);

        List<SuiviDuMois> suivis = sous(ici, () -> suivisDuMois().lire(ici, MARS));

        assertThat(suivis).extracting(SuiviDuMois::episode).containsExactlyInAnyOrder(avant, suspendu, termine);
        SuiviDuMois lu = suivis.stream().filter(suivi -> suivi.episode().equals(suspendu)).findFirst().orElseThrow();
        assertThat(lu.debut()).isEqualTo(LocalDate.of(2027, 3, 2));
        assertThat(lu.fin()).isNull();
        assertThat(lu.suspensions()).containsExactly(
                new PeriodeSuspendue(LocalDate.of(2027, 3, 5), LocalDate.of(2027, 3, 9)),
                new PeriodeSuspendue(LocalDate.of(2027, 3, 20), null));
        assertThat(suivis.stream().filter(suivi -> suivi.episode().equals(termine)).findFirst().orElseThrow().fin())
                .isEqualTo(LocalDate.of(2027, 3, 15));
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        assertThat(sous(ailleurs, () -> suivisDuMois().lire(ailleurs, MARS))).isEmpty();
    }
}
