package ca.vinaitsolution.telesoin.domain.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Cycle de vie et contrat d'un établissement (DYN-SA-01, DYN-SA-02, DYN-SA-08)")
class CycleDeVieEtContratTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");

    @Nested
    @DisplayName("cycle de vie")
    class CycleDeVie {

        @Test
        @DisplayName("en préparation → actif → suspendu → actif → en clôture → clôturé; seul l'actif ouvre des sessions")
        void parcours() {
            Etablissement prepare = Etablissement.preparer(GIM, "Gaspésie", "exploitation", Instant.EPOCH);
            assertThat(prepare.etat()).isEqualTo(EtatDuTenant.EN_PREPARATION);
            assertThat(prepare.actif()).isFalse();

            Etablissement actif = prepare.mettreEnService();
            assertThat(actif.actif()).isTrue();
            assertThat(actif.suspendre().actif()).isFalse();
            assertThat(actif.suspendre().reactiver().etat()).isEqualTo(EtatDuTenant.ACTIF);

            Etablissement enCloture = actif.suspendre().engagerLaCloture();
            assertThat(enCloture.etat()).isEqualTo(EtatDuTenant.EN_CLOTURE);
            assertThat(enCloture.actif()).isFalse();
            assertThat(actif.engagerLaCloture().cloturer().etat()).isEqualTo(EtatDuTenant.CLOTURE);
        }

        @Test
        @DisplayName("refuse chaque transition hors de son état de départ; la clôture est finale")
        void transitionsRefusees() {
            Etablissement actif = Etablissement.inscrire(GIM, "Gaspésie", "exploitation", Instant.EPOCH);
            Etablissement cloture = actif.engagerLaCloture().cloturer();

            assertThatThrownBy(actif::mettreEnService).hasMessageContaining("en préparation");
            assertThatThrownBy(actif::reactiver).hasMessageContaining("déjà actif");
            assertThatThrownBy(() -> actif.suspendre().suspendre()).hasMessageContaining("déjà suspendu");
            assertThatThrownBy(actif::cloturer).hasMessageContaining("en clôture");
            assertThatThrownBy(cloture::reactiver).hasMessageContaining("suspendu se réactive");
            assertThatThrownBy(cloture::suspendre).hasMessageContaining("actif se suspend");
            assertThatThrownBy(cloture::engagerLaCloture).hasMessageContaining("entre en clôture");
            assertThatThrownBy(() -> Etablissement.preparer(GIM, "G", "e", Instant.EPOCH).engagerLaCloture())
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> cloture.renommer("Autre")).hasMessageContaining("clôturé");
            assertThat(actif.renommer(" Gaspésie–Îles ").nom()).isEqualTo("Gaspésie–Îles");
            assertThatThrownBy(() -> new Etablissement(GIM, "G", null, Instant.EPOCH, "e"))
                    .hasMessageContaining("cycle de vie");
        }
    }

    @Nested
    @DisplayName("contrat")
    class Contrat {

        private final LocalDate debut = LocalDate.parse("2027-04-01");

        private ContratDeLicence contrat(Integer plafond) {
            return new ContratDeLicence(GIM, " Lot 1 ", debut, debut.plusYears(4), 1, 0, plafond, 90, "Canada — Québec");
        }

        @Test
        @DisplayName("une option exercée prolonge d'un an; pas au-delà des options prévues")
        void options() {
            ContratDeLicence prolonge = contrat(null).exercerUneOption();
            assertThat(prolonge.lot()).isEqualTo("Lot 1");
            assertThat(prolonge.finEffective()).isEqualTo(debut.plusYears(5));
            assertThatThrownBy(prolonge::exercerUneOption).hasMessageContaining("déjà exercées");
        }

        @Test
        @DisplayName("l'alerte se lève au seuil, le plafond se dit atteint; sans plafond, ni l'un ni l'autre")
        void licences() {
            assertThat(contrat(100).etatDesLicences(89)).isEqualTo(new ContratDeLicence.EtatDesLicences(89, 100, false, false));
            assertThat(contrat(100).etatDesLicences(90).alerte()).isTrue();
            assertThat(contrat(100).etatDesLicences(100).atteint()).isTrue();
            assertThat(contrat(null).etatDesLicences(5000)).isEqualTo(new ContratDeLicence.EtatDesLicences(5000, null, false, false));
        }

        @Test
        @DisplayName("refuse un contrat incohérent")
        void invariants() {
            LocalDate fin = debut.plusYears(3);
            assertThatThrownBy(() -> new ContratDeLicence(null, "L", debut, fin, 0, 0, null, 90, "R")).hasMessageContaining("dates");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", null, fin, 0, 0, null, 90, "R")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, null, 0, 0, null, 90, "R")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ContratDeLicence(GIM, " ", debut, fin, 0, 0, null, 90, "R")).hasMessageContaining("lot");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, null, debut, fin, 0, 0, null, 90, "R")).hasMessageContaining("lot");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "x".repeat(41), debut, fin, 0, 0, null, 90, "R")).hasMessageContaining("lot");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, debut, 0, 0, null, 90, "R")).hasMessageContaining("suit son début");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, fin, -1, 0, null, 90, "R")).hasMessageContaining("options");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, fin, 11, 0, null, 90, "R")).hasMessageContaining("options");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, fin, 1, -1, null, 90, "R")).hasMessageContaining("options");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, fin, 1, 2, null, 90, "R")).hasMessageContaining("options");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, fin, 0, 0, -1, 90, "R")).hasMessageContaining("positif");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, fin, 0, 0, null, 49, "R")).hasMessageContaining("seuil");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, fin, 0, 0, null, 101, "R")).hasMessageContaining("seuil");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, fin, 0, 0, null, 90, " ")).hasMessageContaining("10.23.04");
            assertThatThrownBy(() -> new ContratDeLicence(GIM, "L", debut, fin, 0, 0, null, 90, null)).hasMessageContaining("10.23.04");
        }
    }
}
