package ca.vinaitsolution.telesoin.domain.conservation;

import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.ICI;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 3.8 (ADR-0138) — durée et lieu d'archivage, réglés par l'établissement, inscrits à chaque archive. */
@DisplayName("Réglages d'archivage de l'établissement (critère 3.8, ADR-0138)")
class ReglesDArchivageTest {

    private static final LocalDate ARCHIVE_LE = LocalDate.of(2026, 11, 26);

    private static ReglesDArchivage regles(Integer mois, boolean permanente, LieuDArchivage lieu, String destination) {
        return new ReglesDArchivage(Optional.ofNullable(mois), permanente, Optional.ofNullable(lieu),
                Optional.ofNullable(destination));
    }

    @Nested
    @DisplayName("Réglages")
    class Reglages {

        @Test
        @DisplayName("CE-01 : défaut — rien n'est déclaré, l'archivage est refusé et le refus dit quoi fixer")
        void parDefaut() {
            ReglesDArchivage defaut = ReglesDArchivage.nonDeclarees();

            assertThat(defaut.sontCompletes()).isFalse();
            assertThat(defaut.duree()).isEqualTo(DureeDeConservation.aFixer());
            assertThat(defaut.manques()).containsExactly("la durée de conservation de l'archive (en mois, ou "
                    + "permanente)", "le lieu d'archivage");
            assertThatThrownBy(defaut::exigerCompletes).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("L'archivage est exigé, mais les réglages d'archivage de l'établissement sont "
                            + "incomplets : la durée de conservation de l'archive (en mois, ou permanente); le lieu "
                            + "d'archivage. Fixez-les à l'écran Paramètres, module « conservation ».");
            assertThatThrownBy(() -> defaut.conditions(ARCHIVE_LE)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("CE-02 : lus aux paramètres du module, sous leur forme canonique; 0 et NON_DECLARE valent absence")
        void depuisLesParametres() {
            Map<String, String> fixes = Map.of(ReglesDArchivage.PARAMETRE_DUREE, "120",
                    ReglesDArchivage.PARAMETRE_PERMANENTE, "false", ReglesDArchivage.PARAMETRE_LIEU,
                    "REMISE_HORS_PLATEFORME", ReglesDArchivage.PARAMETRE_DESTINATION, "  BAnQ — versement ");
            ReglesDArchivage lues = ReglesDArchivage.depuis(cle -> Optional.ofNullable(fixes.get(cle)));

            assertThat(lues).isEqualTo(regles(120, false, LieuDArchivage.REMISE_HORS_PLATEFORME, "BAnQ — versement"));
            assertThat(lues.sontCompletes()).isTrue();
            assertThat(ReglesDArchivage.depuis(cle -> Optional.ofNullable(Map.of(ReglesDArchivage.PARAMETRE_DUREE, "0",
                    ReglesDArchivage.PARAMETRE_LIEU, ReglesDArchivage.LIEU_NON_DECLARE,
                    ReglesDArchivage.PARAMETRE_DESTINATION, " ").get(cle))))
                    .isEqualTo(ReglesDArchivage.nonDeclarees());
            assertThat(ReglesDArchivage.depuis(cle -> Optional.empty())).isEqualTo(ReglesDArchivage.nonDeclarees());
            assertThat(ReglesDArchivage.choixDeLieu()).containsExactly(ReglesDArchivage.LIEU_NON_DECLARE,
                    "ENTREPOT_DE_LA_PLATEFORME", "ENTREPOT_D_ARCHIVES_DEDIE", "REMISE_HORS_PLATEFORME");
        }

        @Test
        @DisplayName("CE-03 : une durée en mois donne le dernier jour de conservation de l'archive")
        void enMois() {
            ConditionsDeLArchive conditions = regles(120, false, LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME, null)
                    .conditions(ARCHIVE_LE);

            assertThat(conditions.duree()).isEqualTo(DureeDeConservation.enMois(120));
            assertThat(conditions.conserverJusquAu()).contains(LocalDate.of(2036, 11, 26));
            assertThat(conditions.enClair()).isEqualTo("Archive conservée 120 mois, jusqu'au 2036-11-26 · "
                    + LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME.libelle());
        }

        @Test
        @DisplayName("CE-04 : une archive permanente n'a pas d'échéance; la destination se nomme")
        void permanente() {
            ReglesDArchivage regles = regles(null, true, LieuDArchivage.REMISE_HORS_PLATEFORME, "BAnQ");
            ConditionsDeLArchive conditions = regles.conditions(ARCHIVE_LE);

            assertThat(regles.duree()).isEqualTo(DureeDeConservation.conservationPermanente());
            assertThat(conditions.conserverJusquAu()).isEmpty();
            assertThat(conditions.enClair()).isEqualTo("Archive en conservation permanente · "
                    + LieuDArchivage.REMISE_HORS_PLATEFORME.libelle() + " · BAnQ");
        }

        @Test
        @DisplayName("CE-05 : une durée en mois et permanente à la fois se contredisent : refus")
        void contradiction() {
            ReglesDArchivage regles = regles(60, true, LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME, null);

            assertThat(regles.duree()).isEqualTo(DureeDeConservation.aFixer());
            assertThat(regles.manques()).containsExactly("une durée en mois ou la conservation permanente, non les "
                    + "deux");
        }

        @Test
        @DisplayName("CE-06 : une remise ou un entrepôt dédié se désignent; l'entrepôt dédié n'est pas branché")
        void destinations() {
            assertThat(regles(12, false, LieuDArchivage.REMISE_HORS_PLATEFORME, null).manques())
                    .containsExactly("la destination de « %s »".formatted(
                            LieuDArchivage.REMISE_HORS_PLATEFORME.libelle()));
            assertThat(regles(12, false, LieuDArchivage.ENTREPOT_D_ARCHIVES_DEDIE, "archives-immuables").manques())
                    .containsExactly("« %s » n'est pas branché à cette installation".formatted(
                            LieuDArchivage.ENTREPOT_D_ARCHIVES_DEDIE.libelle()));
            assertThat(regles(12, false, LieuDArchivage.ENTREPOT_D_ARCHIVES_DEDIE, null).manques()).hasSize(2);
            assertThat(LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME.exigeUneDestination()).isFalse();
            assertThat(LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME.estBranche()).isTrue();
        }

        @Test
        @DisplayName("CE-07 : des réglages sans leurs parties sont refusés")
        void incomplets() {
            assertThatThrownBy(() -> new ReglesDArchivage(null, false, Optional.empty(), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDArchivage(Optional.empty(), false, null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDArchivage(Optional.empty(), false, Optional.empty(), null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Conditions d'une archive")
    class Conditions {

        @Test
        @DisplayName("une archive porte une durée fixée, et une échéance si et seulement si la durée est en mois")
        void coherentes() {
            Optional<LocalDate> jour = Optional.of(ARCHIVE_LE);
            LieuDArchivage lieu = LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME;
            assertThatThrownBy(() -> new ConditionsDeLArchive(null, jour, lieu, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConditionsDeLArchive(DureeDeConservation.enMois(1), null, lieu,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConditionsDeLArchive(DureeDeConservation.enMois(1), jour, null,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConditionsDeLArchive(DureeDeConservation.enMois(1), jour, lieu, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConditionsDeLArchive(DureeDeConservation.aFixer(), Optional.empty(), lieu,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("est fixée");
            assertThatThrownBy(() -> new ConditionsDeLArchive(DureeDeConservation.enMois(1), Optional.empty(), lieu,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("jusqu'à quel jour");
            assertThatThrownBy(() -> new ConditionsDeLArchive(DureeDeConservation.conservationPermanente(), jour, lieu,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un dossier archivé porte ses conditions; une archive antérieure au réglage n'en a pas")
        void auDossierArchive() {
            UUID paquet = UUID.randomUUID();
            Consignation archivage = new Consignation(paquet, ICI, "admin.b", MAINTENANT);
            PaquetScelle scelle = new PaquetScelle(paquet, "dossier.zip", "ARCHIVE", 10, "ab".repeat(32),
                    Optional.empty());
            ConditionsDeLArchive conditions = regles(null, true, LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME, null)
                    .conditions(ARCHIVE_LE);

            assertThat(new DossierArchive(archivage, UUID.randomUUID(), UUID.randomUUID(), 1, scelle).conditions())
                    .isEmpty();
            assertThat(new DossierArchive(archivage, UUID.randomUUID(), UUID.randomUUID(), 1, scelle,
                    Optional.of(conditions)).conditions()).contains(conditions);
            assertThatThrownBy(() -> new DossierArchive(archivage, UUID.randomUUID(), UUID.randomUUID(), 1, scelle,
                    null)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
