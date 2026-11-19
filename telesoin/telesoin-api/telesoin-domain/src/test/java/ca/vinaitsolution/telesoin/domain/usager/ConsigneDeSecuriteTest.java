package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 3.5 du Devis — consignes ou interventions requises pour une prestation sécuritaire. */
@DisplayName("Consignes de sécurité")
class ConsigneDeSecuriteTest {

    private static final UUID ID = UUID.randomUUID();
    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur A_DEUX = new IdentifiantValeur(UUID.randomUUID());
    private static final Instant MAINTENANT = Instant.parse("2027-01-15T17:00:00Z");
    private static final LocalDate DEBUT = LocalDate.of(2027, 1, 10);
    private static final LocalDate FIN = LocalDate.of(2027, 1, 31);

    private static ConsigneDeSecurite consigne(Optional<LocalDate> fin) {
        return new ConsigneDeSecurite(ID, USAGER, GASPESIE, A_DEUX, " Visite à deux : chien non attaché ", DEBUT, fin,
                "inf.tremblay", MAINTENANT, Optional.empty());
    }

    @Test
    @DisplayName("en vigueur de son début à sa fin, bornes comprises; sans fin, jusqu'à son retrait")
    void periode() {
        ConsigneDeSecurite bornee = consigne(Optional.of(FIN));

        assertThat(bornee.texte()).isEqualTo("Visite à deux : chien non attaché");
        assertThat(bornee.estEnVigueurLe(DEBUT.minusDays(1))).isFalse();
        assertThat(bornee.estEnVigueurLe(DEBUT)).isTrue();
        assertThat(bornee.estEnVigueurLe(FIN)).isTrue();
        assertThat(bornee.estEnVigueurLe(FIN.plusDays(1))).isFalse();
        assertThat(consigne(null).estEnVigueurLe(FIN.plusYears(5))).isTrue();
        assertThat(new ConsigneDeSecurite(ID, USAGER, GASPESIE, A_DEUX, "t", DEBUT, null, "a", MAINTENANT, null)
                .retrait()).isEmpty();
    }

    @Test
    @DisplayName("se retire avec un motif, une seule fois, et cesse alors d'être en vigueur")
    void retrait() {
        ConsigneDeSecurite retiree = consigne(Optional.empty()).retirer("Chien donné", "inf.gagnon", MAINTENANT);

        assertThat(retiree.estRetiree()).isTrue();
        assertThat(retiree.retrait()).contains(new ConsigneDeSecurite.Retrait("inf.gagnon", MAINTENANT, "Chien donné"));
        assertThat(retiree.estEnVigueurLe(DEBUT)).isFalse();
        assertThat(retiree.texte()).as("rien de ce qui a été consigné ne change").isEqualTo(consigne(null).texte());
        assertThatThrownBy(() -> retiree.retirer("encore", "inf", MAINTENANT)).hasMessageContaining("déjà retirée");
        assertThatThrownBy(() -> consigne(null).retirer(" ", "inf", MAINTENANT)).hasMessageContaining("motif");
        assertThatThrownBy(() -> new ConsigneDeSecurite.Retrait("inf", null, "motif")).hasMessageContaining("daté");
    }

    @Test
    @DisplayName("sa fin ne précède pas son début")
    void finAvantDebut() {
        assertThatThrownBy(() -> consigne(Optional.of(DEBUT.minusDays(1)))).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("ne précède pas");
    }

    @Test
    @DisplayName("elle nomme son usager, son établissement, sa catégorie, son début, son texte et son auteur")
    void obligatoires() {
        assertThatThrownBy(() -> new ConsigneDeSecurite(null, USAGER, GASPESIE, A_DEUX, "t", DEBUT, null, "a",
                MAINTENANT, null)).hasMessageContaining("nomme son usager");
        assertThatThrownBy(() -> new ConsigneDeSecurite(ID, null, GASPESIE, A_DEUX, "t", DEBUT, null, "a",
                MAINTENANT, null)).hasMessageContaining("nomme son usager");
        assertThatThrownBy(() -> new ConsigneDeSecurite(ID, USAGER, null, A_DEUX, "t", DEBUT, null, "a",
                MAINTENANT, null)).hasMessageContaining("nomme son usager");
        assertThatThrownBy(() -> new ConsigneDeSecurite(ID, USAGER, GASPESIE, A_DEUX, "t", DEBUT, null, "a",
                null, null)).hasMessageContaining("nomme son usager");
        assertThatThrownBy(() -> new ConsigneDeSecurite(ID, USAGER, GASPESIE, null, "t", DEBUT, null, "a",
                MAINTENANT, null)).hasMessageContaining("catégorie");
        assertThatThrownBy(() -> new ConsigneDeSecurite(ID, USAGER, GASPESIE, A_DEUX, "t", null, null, "a",
                MAINTENANT, null)).hasMessageContaining("catégorie");
        assertThatThrownBy(() -> new ConsigneDeSecurite(ID, USAGER, GASPESIE, A_DEUX, "", DEBUT, null, "a",
                MAINTENANT, null)).hasMessageContaining("texte");
        assertThatThrownBy(() -> new ConsigneDeSecurite(ID, USAGER, GASPESIE, A_DEUX, "t", DEBUT, null, null,
                MAINTENANT, null)).hasMessageContaining("auteur");
    }
}
