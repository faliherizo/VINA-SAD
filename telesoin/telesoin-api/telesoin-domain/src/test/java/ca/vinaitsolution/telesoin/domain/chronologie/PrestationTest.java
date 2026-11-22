package ca.vinaitsolution.telesoin.domain.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Service et actes réalisés au dossier (critère 3.6, ADR-0042)")
class PrestationTest {

    private static final Instant JOUR = Instant.parse("2026-11-20T15:00:00Z");
    private static final Prestation.Valeur SOINS = new Prestation.Valeur("s-1", "Soins infirmiers");
    private static final Prestation.Valeur AIDE = new Prestation.Valeur("s-2", "Aide à domicile");
    private static final Prestation.Valeur BAIN = new Prestation.Valeur("t-1", "Bain");
    private static final Prestation.Valeur PANSEMENT = new Prestation.Valeur("t-2", "Pansement");

    private static ElementDeChronologie element(RubriqueDuDossier rubrique) {
        return ElementDeChronologie.de(new ElementDeChronologie.Reference("e-1", rubrique),
                new ElementDeChronologie.Contenu("Visite", null),
                new ElementDeChronologie.Imputation("inf", Optional.empty(), JOUR, JOUR));
    }

    private static FiltreDuDossier filtre(String service, String acte) {
        return new FiltreDuDossier(Set.of(), null, null,
                new FiltreDuDossier.Objet(Optional.empty(), Optional.ofNullable(service), Optional.ofNullable(acte)));
    }

    @Nested
    @DisplayName("une valeur citée")
    class Valeur {

        @Test
        @DisplayName("porte son identifiant et son libellé, sans espaces autour")
        void nettoyee() {
            Prestation.Valeur valeur = new Prestation.Valeur(" s-1 ", " Soins ");
            assertThat(valeur.identifiant()).isEqualTo("s-1");
            assertThat(valeur.libelle()).isEqualTo("Soins");
        }

        @Test
        @DisplayName("sans identifiant ou sans libellé, est refusée")
        void incomplete() {
            assertThatThrownBy(() -> new Prestation.Valeur(null, "Soins")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Prestation.Valeur(" ", "Soins")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Prestation.Valeur("s-1", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Prestation.Valeur("s-1", " ")).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("une prestation")
    class UnePrestation {

        @Test
        @DisplayName("absente de partout vaut « aucune »")
        void aucune() {
            assertThat(new Prestation(null, null)).isEqualTo(Prestation.AUCUNE);
        }

        @Test
        @DisplayName("compte chaque acte une fois, dans l'ordre donné")
        void sansDoublon() {
            Prestation prestation = new Prestation(Optional.of(SOINS),
                    List.of(PANSEMENT, BAIN, new Prestation.Valeur("t-2", "Pansement simple")));
            assertThat(prestation.actes()).containsExactly(PANSEMENT, BAIN);
            assertThat(prestation.comprendLActe("t-1")).isTrue();
            assertThat(prestation.comprendLActe("t-9")).isFalse();
        }

        @Test
        @DisplayName("du service seul : aucun acte")
        void duService() {
            Prestation prestation = Prestation.duService(SOINS);
            assertThat(prestation.actes()).isEmpty();
            assertThat(prestation.estDuService("s-1")).isTrue();
            assertThat(prestation.estDuService("s-2")).isFalse();
            assertThat(Prestation.AUCUNE.estDuService("s-1")).isFalse();
        }
    }

    @Nested
    @DisplayName("un élément")
    class UnElement {

        @Test
        @DisplayName("n'en porte aucune tant que sa source ne la donne pas")
        void sansPrestation() {
            assertThat(element(RubriqueDuDossier.NOTE_D_INTERVENTION).prestation()).isEqualTo(Prestation.AUCUNE);
            assertThat(new ElementDeChronologie.Annotations(null, null, null, null).prestation())
                    .isEqualTo(Prestation.AUCUNE);
        }

        @Test
        @DisplayName("garde sa prestation quand on le signale, le complète ou le lie")
        void conservee() {
            Prestation prestation = new Prestation(Optional.of(SOINS), List.of(BAIN));
            ElementDeChronologie element = element(RubriqueDuDossier.SERVICE_RENDU).porte(prestation)
                    .signale(Signalement.CORRIGEE)
                    .complete(new ComplementDElement("Correction", "Durée", "inf", JOUR))
                    .lie("e-0");
            assertThat(element.prestation()).isEqualTo(prestation);
            assertThat(element.annotations().signalements()).containsExactly(Signalement.CORRIGEE);
            assertThat(element.annotations().complements()).hasSize(1);
            assertThat(element.annotations().lieA()).contains("e-0");
        }
    }

    @Nested
    @DisplayName("le filtre")
    class LeFiltre {

        @Test
        @DisplayName("par service ne retient que les éléments de ce service")
        void parService() {
            ElementDeChronologie soins = element(RubriqueDuDossier.DEMANDE_DE_SERVICES)
                    .porte(Prestation.duService(SOINS));
            ElementDeChronologie aide = element(RubriqueDuDossier.DEMANDE_DE_SERVICES)
                    .porte(Prestation.duService(AIDE));
            ElementDeChronologie note = element(RubriqueDuDossier.NOTE_D_INTERVENTION);
            assertThat(filtre("s-1", null).retient(soins)).isTrue();
            assertThat(filtre("s-1", null).retient(aide)).isFalse();
            assertThat(filtre("s-1", null).retient(note)).isFalse();
            assertThat(filtre(null, null).retient(note)).isTrue();
        }

        @Test
        @DisplayName("par acte ne retient que les éléments qui le comptent; les deux filtres se cumulent")
        void parActe() {
            ElementDeChronologie rendu = element(RubriqueDuDossier.SERVICE_RENDU)
                    .porte(new Prestation(Optional.of(SOINS), List.of(BAIN, PANSEMENT)));
            assertThat(filtre(null, "t-1").retient(rendu)).isTrue();
            assertThat(filtre(null, "t-9").retient(rendu)).isFalse();
            assertThat(filtre("s-1", "t-2").retient(rendu)).isTrue();
            assertThat(filtre("s-2", "t-2").retient(rendu)).isFalse();
        }

        @Test
        @DisplayName("par service ou par acte ne retient aucune modification de l'historique")
        void historique() {
            ModificationDuDossier modification = new ModificationDuDossier(
                    new ElementDeChronologie.Reference("e-1", RubriqueDuDossier.DEMANDE_DE_SERVICES),
                    new ModificationDuDossier.Description("Demande", List.of("Reçue")), "inf", JOUR);
            assertThat(filtre("s-1", null).retient(modification)).isFalse();
            assertThat(filtre(null, "t-1").retient(modification)).isFalse();
            assertThat(filtre(null, null).retient(modification)).isTrue();
        }

        @Test
        @DisplayName("objet : valeurs vides absentes, texte trop long refusé, texte seul")
        void objet() {
            assertThat(new FiltreDuDossier.Objet(null, null, null)).isEqualTo(FiltreDuDossier.Objet.TOUT);
            FiltreDuDossier.Objet blancs = new FiltreDuDossier.Objet(Optional.of(" "), Optional.of(" "),
                    Optional.of(" "));
            assertThat(blancs).isEqualTo(FiltreDuDossier.Objet.TOUT);
            assertThat(new FiltreDuDossier.Objet(Optional.empty(), Optional.of(" s-1 "), Optional.empty()).service())
                    .contains("s-1");
            assertThatThrownBy(() -> FiltreDuDossier.Objet.texte(
                    Optional.of("y".repeat(FiltreDuDossier.TEXTE_MAXIMAL + 1)))).isInstanceOf(RegleMetierViolee.class);
            FiltreDuDossier filtre = new FiltreDuDossier(Set.of(), null, null, Optional.of("visite"));
            assertThat(filtre.texte()).contains("visite");
            assertThat(filtre.objet().service()).isEmpty();
        }
    }
}
