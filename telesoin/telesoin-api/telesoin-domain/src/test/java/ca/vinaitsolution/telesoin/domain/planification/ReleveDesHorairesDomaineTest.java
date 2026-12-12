package ca.vinaitsolution.telesoin.domain.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie.Affectation;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie.Equipe;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie.Prestation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Relevé des horaires : fenêtre, page, statut et autorisation (critère 17.6, ADR-0231)")
class ReleveDesHorairesDomaineTest {

    private static final LocalDate JOUR = LocalDate.parse("2026-12-11");
    private static final Instant NEUF_HEURES = Instant.parse("2026-12-11T14:00:00Z");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();

    @Nested
    @DisplayName("Fenêtre du relevé")
    class Fenetre {

        @Test
        @DisplayName("par défaut, de la veille à aujourd'hui plus les jours à venir, bornes comprises")
        void autourDAujourdHui() {
            FenetreDeReleve fenetre = FenetreDeReleve.autourDe(JOUR, 1, 14);

            assertThat(fenetre.du()).isEqualTo(LocalDate.parse("2026-12-10"));
            assertThat(fenetre.au()).isEqualTo(LocalDate.parse("2026-12-25"));
            assertThat(fenetre.jours()).isEqualTo(16);
            assertThat(new FenetreDeReleve(JOUR, JOUR).jours()).isEqualTo(1);
        }

        @Test
        @DisplayName("un trimestre au plus : 93 jours passent, 94 sont refusés")
        void bornee() {
            assertThat(new FenetreDeReleve(JOUR, JOUR.plusDays(92)).jours()).isEqualTo(FenetreDeReleve.JOURS_AU_PLUS);
            assertThatThrownBy(() -> new FenetreDeReleve(JOUR, JOUR.plusDays(93)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("93 jours");
        }

        @Test
        @DisplayName("refuse une fenêtre sans borne, à l'envers, ou des jours négatifs")
        void refus() {
            assertThatThrownBy(() -> new FenetreDeReleve(null, JOUR)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FenetreDeReleve(JOUR, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FenetreDeReleve(JOUR, JOUR.minusDays(1)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("précède");
            assertThatThrownBy(() -> FenetreDeReleve.autourDe(JOUR, -1, 3)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> FenetreDeReleve.autourDe(JOUR, 1, -3)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Page du relevé")
    class Page {

        @Test
        @DisplayName("situe son premier rendez-vous et compte les pages, au moins une même vide")
        void pages() {
            PageDeReleve troisieme = new PageDeReleve(2, 500);

            assertThat(troisieme.premier()).isEqualTo(1000);
            assertThat(troisieme.pagesPour(0)).isEqualTo(1);
            assertThat(troisieme.pagesPour(500)).isEqualTo(1);
            assertThat(troisieme.pagesPour(501)).isEqualTo(2);
            assertThat(new PageDeReleve(0, PageDeReleve.TAILLE_MAXIMALE).pagesPour(12_000)).isEqualTo(3);
        }

        @ParameterizedTest(name = "page {0}, taille {1} : refusée")
        @CsvSource({"-1, 10", "0, 0", "0, 5001"})
        @DisplayName("refuse un rang négatif et une taille hors de 1 à 5000")
        void refus(int numero, int taille) {
            assertThatThrownBy(() -> new PageDeReleve(numero, taille)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @ParameterizedTest(name = "annulé {0}, suspendu {1}, déplacé {2} → {3}")
    @CsvSource({"false, false, false, PREVU", "false, false, true, DEPLACE", "false, true, true, SUSPENDU",
            "true, true, true, ANNULE", "true, false, false, ANNULE"})
    @DisplayName("le statut : l'annulation l'emporte sur la suspension, qui l'emporte sur le déplacement")
    void statut(boolean annule, boolean suspendu, boolean deplace, StatutAuReleve attendu) {
        assertThat(StatutAuReleve.de(annule, suspendu, deplace)).isEqualTo(attendu);
    }

    @Nested
    @DisplayName("Rendez-vous et tâches relevés")
    class RendezVous {

        private final Equipe equipe = new Equipe(new IdentifiantEquipe(UUID.randomUUID()), null);
        private final Prestation prestation = new Prestation(new IdentifiantValeur(UUID.randomUUID()),
                new IdentifiantValeur(UUID.randomUUID()), null);

        @Test
        @DisplayName("se complètent : usager facultatif, affectations copiées, libellé et lieu vides plutôt que nuls")
        void complets() {
            RendezVousPlanifie sansUsager = new RendezVousPlanifie(UUID.randomUUID(), UUID.randomUUID(), JOUR,
                    NEUF_HEURES, NEUF_HEURES.plusSeconds(3600), StatutAuReleve.PREVU, equipe, null, prestation, null);

            assertThat(sansUsager.usager()).isEmpty();
            assertThat(sansUsager.affectations()).isEmpty();
            assertThat(sansUsager.equipe().libelle()).isEmpty();
            assertThat(sansUsager.prestation().lieu()).isEmpty();
            assertThat(new Affectation("inf.tremblay", null).nom()).isEmpty();
        }

        @Test
        @DisplayName("gardent ce qu'on leur donne : usager, affectations nommées, libellé, lieu, porteur de tâche")
        void gardes() {
            IdentifiantUsager louise = new IdentifiantUsager(UUID.randomUUID());
            RendezVousPlanifie visite = new RendezVousPlanifie(UUID.randomUUID(), UUID.randomUUID(), JOUR,
                    NEUF_HEURES, NEUF_HEURES.plusSeconds(3600), StatutAuReleve.DEPLACE,
                    new Equipe(equipe.identifiant(), "Secteur Nord"), Optional.of(louise),
                    new Prestation(prestation.service(), prestation.mode(), "12 rue des Érables"),
                    List.of(new Affectation("inf.tremblay", Optional.of("Julie Tremblay"))));

            assertThat(visite.usager()).contains(louise);
            assertThat(visite.equipe().libelle()).isEqualTo("Secteur Nord");
            assertThat(visite.prestation().lieu()).isEqualTo("12 rue des Érables");
            assertThat(visite.affectations()).singleElement().extracting(a -> a.nom().orElseThrow())
                    .isEqualTo("Julie Tremblay");
            assertThat(new TacheAssociee(UUID.randomUUID(), louise, "Pansement", NEUF_HEURES, "EN_COURS",
                    Optional.of("inf.cote")).assigneeA()).contains("inf.cote");
        }

        @ParameterizedTest(name = "sans le champ {0}")
        @ValueSource(ints = {0, 1, 2, 3, 4, 5, 6, 7})
        @DisplayName("refusent un rendez-vous incomplet, quel que soit le champ manquant")
        void incomplet(int manquant) {
            Object[] champs = {UUID.randomUUID(), UUID.randomUUID(), JOUR, NEUF_HEURES, NEUF_HEURES,
                    StatutAuReleve.PREVU, equipe, prestation};
            champs[manquant] = null;
            assertThatThrownBy(() -> new RendezVousPlanifie((UUID) champs[0], (UUID) champs[1], (LocalDate) champs[2],
                    (Instant) champs[3], (Instant) champs[4], (StatutAuReleve) champs[5], (Equipe) champs[6],
                    Optional.empty(), (Prestation) champs[7], List.of())).isInstanceOf(RegleMetierViolee.class);
        }

        @ParameterizedTest(name = "sans le champ {0}")
        @ValueSource(ints = {0, 1, 2, 3, 4})
        @DisplayName("refusent une tâche incomplète, quel que soit le champ manquant")
        void tacheIncomplete(int manquant) {
            Object[] champs = {UUID.randomUUID(), new IdentifiantUsager(UUID.randomUUID()), "x", NEUF_HEURES,
                    "A_FAIRE"};
            champs[manquant] = null;
            assertThatThrownBy(() -> new TacheAssociee((UUID) champs[0], (IdentifiantUsager) champs[1],
                    (String) champs[2], (Instant) champs[3], (String) champs[4], Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une tranche compte au moins ses propres rendez-vous; une tâche relevée est complète")
        void trancheEtTache() {
            assertThat(new TrancheDeRendezVous(null, 7).total()).isEqualTo(7);
            assertThat(new TrancheDeRendezVous(List.of(), -1).rendezVous()).isEmpty();
            TacheAssociee tache = new TacheAssociee(UUID.randomUUID(), new IdentifiantUsager(UUID.randomUUID()),
                    "Renouveler l'ordonnance", NEUF_HEURES, "A_FAIRE", null);
            assertThat(tache.assigneeA()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Autorisation de relevé")
    class Autorisation {

        @Test
        @DisplayName("ne vaut que dans l'établissement qui l'a accordée")
        void etablissement() {
            AutorisationDeReleve autorisation = new AutorisationDeReleve(CAPITALE, "releve-capitale");

            autorisation.exigerPour(ContexteAutorisation.systeme(CAPITALE));
            assertThatThrownBy(() -> autorisation.exigerPour(ContexteAutorisation.systeme(
                    new IdentifiantEtablissement("SQ-ES")))).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("nomme son établissement et son client")
        void nommee() {
            assertThatThrownBy(() -> new AutorisationDeReleve(null, "x")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AutorisationDeReleve(CAPITALE, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new AutorisationDeReleve(CAPITALE, " ")).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
