package ca.vinaitsolution.telesoin.domain.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Lecture des grilles tarifaires, versions, et tarif en vigueur (9.1, US-469). */
@DisplayName("Grilles tarifaires")
class GrillesTarifairesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant LE = Instant.parse("2027-01-02T15:00:00Z");
    private static final IdentifiantValeur AIDE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur REPAS = new IdentifiantValeur(UUID.randomUUID());
    private static final UUID ENTENTE = UUID.randomUUID();
    private static final Map<String, LectureDeGrille.EntenteConnue> ENTENTES = Map.of("E-1",
            new LectureDeGrille.EntenteConnue(ENTENTE, Set.of(AIDE)));
    private static final Map<String, IdentifiantValeur> SERVICES = Map.of("AIDE", AIDE, "REPAS", REPAS);

    private static LectureDeGrille.Lecture lire(String... lignes) {
        return LectureDeGrille.lire(String.join("\n", lignes), ENTENTES, SERVICES);
    }

    @Test
    @DisplayName("séparateur « ; » ou « , », BOM, prix en dollars, fin facultative; chaque faute refusée avec sa ligne")
    void lecture() {
        LectureDeGrille.Lecture lue = lire("﻿Reference;Service;Unite;Prix;Du;Au", "E-1;AIDE;heure;45,5;2027-01-01;",
                "", "E-9;AIDE;HEURE;1;2027-01-01;", "E-1;INCONNU;HEURE;1;2027-01-01;", "E-1;REPAS;HEURE;1;2027-01-01;",
                "E-1;AIDE;JOUR;1;2027-01-01;", "E-1;AIDE;VISITE;0;2027-01-01;", "E-1;AIDE;VISITE;1,234;2027-01-01;",
                "E-1;AIDE;VISITE;abc;2027-01-01;", "E-1;AIDE;VISITE;1;demain;", "E-1;AIDE;VISITE;1;2027-01-01;hier",
                "E-1;AIDE;VISITE;1;2027-02-01;2027-01-01", "E-1;AIDE;VISITE;1", "E-1;AIDE;HEURE;46;2027-01-01;");
        assertThat(lue.lignes()).singleElement().satisfies(ligne -> {
            assertThat(ligne.ligne()).isEqualTo(2);
            assertThat(ligne.prixEnCents()).isEqualTo(4550);
            assertThat(ligne.unite()).isEqualTo(UniteDeTarif.HEURE);
            assertThat(ligne.au()).isEmpty();
            assertThat(ligne.entente()).isEqualTo(ENTENTE);
        });
        assertThat(lue.refus()).extracting(LectureDeGrille.Refus::ligne)
                .containsExactly(4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15);
        assertThat(lue.refus().getLast().motif()).contains("double");
        assertThat(lue.estApplicable()).isFalse();
        LectureDeGrille.Lecture virgules = lire("reference,service,unite,prix,du,au",
                "E-1,AIDE,VISITE,30.25,2027-01-01,2027-12-31");
        assertThat(virgules.lignes().getFirst().au()).contains(LocalDate.of(2027, 12, 31));
        assertThat(virgules.estApplicable()).isTrue();
        assertThat(lire("reference;service;unite;prix;du;au").estApplicable()).isFalse();
    }

    @Test
    @DisplayName("un fichier vide ou un en-tête inattendu se refuse entier")
    void enTete() {
        assertThatThrownBy(() -> LectureDeGrille.lire(null, ENTENTES, SERVICES)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> lire(" ")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> lire("service;prix")).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("reference;service;unite;prix;du;au");
    }

    @Test
    @DisplayName("une version a son prestataire, son numéro, ses tarifs, son auteur et un motif")
    void version() {
        UUID id = UUID.randomUUID();
        assertThat(new GrilleTarifaire(id, ICI, id, 1, "e", 2, " Grille ", "p", LE).motif()).isEqualTo("Grille");
        for (Object[] mauvaise : new Object[][] {{null, ICI, id, 1, "e", 1, "m", "p", LE}, {id, null, id, 1, "e", 1, "m",
                "p", LE}, {id, ICI, null, 1, "e", 1, "m", "p", LE}, {id, ICI, id, 0, "e", 1, "m", "p", LE},
                {id, ICI, id, 1, null, 1, "m", "p", LE}, {id, ICI, id, 1, "e", 0, "m", "p", LE},
                {id, ICI, id, 1, "e", 1, "m", null, LE}, {id, ICI, id, 1, "e", 1, "m", " ", LE},
                {id, ICI, id, 1, "e", 1, "m", "p", null}, {id, ICI, id, 1, "e", 1, null, "p", LE},
                {id, ICI, id, 1, "e", 1, "x".repeat(301), "p", LE}}) {
            assertThatThrownBy(() -> new GrilleTarifaire((UUID) mauvaise[0], (IdentifiantEtablissement) mauvaise[1],
                    (UUID) mauvaise[2], (int) mauvaise[3], (String) mauvaise[4], (int) mauvaise[5], (String) mauvaise[6],
                    (String) mauvaise[7], (Instant) mauvaise[8])).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("le tarif inscrit le plus récemment l'emporte sur les jours qu'il couvre")
    void enVigueur() {
        Tarif ancien = new Tarif(UUID.randomUUID(), ICI, ENTENTE, AIDE, UniteDeTarif.HEURE, 4500,
                LocalDate.of(2027, 1, 1), Optional.empty(), "p", LE);
        Tarif recent = new Tarif(UUID.randomUUID(), ICI, ENTENTE, AIDE, UniteDeTarif.HEURE, 5000,
                LocalDate.of(2027, 3, 1), Optional.empty(), "p", LE.plusSeconds(60));
        List<Tarif> tarifs = List.of(recent, ancien);
        assertThat(Tarif.enVigueur(tarifs, AIDE, LocalDate.of(2027, 3, 15))).contains(recent);
        assertThat(Tarif.enVigueur(tarifs, AIDE, LocalDate.of(2027, 2, 15))).contains(ancien);
        assertThat(Tarif.enVigueur(tarifs, REPAS, LocalDate.of(2027, 2, 15))).isEmpty();
    }
}
