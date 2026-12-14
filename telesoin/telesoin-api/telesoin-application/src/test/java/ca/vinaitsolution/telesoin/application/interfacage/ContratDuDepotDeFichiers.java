package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link DepotDeFichiers} (critère 19.3, ADR-0064, US-651) : un lot arrive entier au serveur de
 * dépôt, un redépôt du même nom le remplace, et un serveur injoignable lève une erreur sans rien laisser derrière.
 */
public abstract class ContratDuDepotDeFichiers {

    /** Le dépôt, joignable. */
    protected abstract DepotDeFichiers depot();

    /** Le même dépôt, vers un serveur qui ne répond pas. */
    protected abstract DepotDeFichiers depotInjoignable();

    /** Ce que le serveur a reçu sous ce nom, s'il a reçu quelque chose. */
    protected abstract Optional<byte[]> recu(String nom);

    @Test
    @DisplayName("contrat : le lot arrive entier, octet pour octet")
    void depotEntier() {
        depot().deposer("LOT-1.tsi", "EN|TSI1|é\n".getBytes(StandardCharsets.UTF_8));

        assertThat(recu("LOT-1.tsi")).hasValueSatisfying(contenu -> assertThat(new String(contenu,
                StandardCharsets.UTF_8)).isEqualTo("EN|TSI1|é\n"));
    }

    @Test
    @DisplayName("contrat : un redépôt du même nom remplace le premier")
    void redepot() {
        depot().deposer("LOT-1.tsi", "premier".getBytes(StandardCharsets.UTF_8));
        depot().deposer("LOT-1.tsi", "second".getBytes(StandardCharsets.UTF_8));

        assertThat(recu("LOT-1.tsi")).hasValueSatisfying(contenu -> assertThat(new String(contenu,
                StandardCharsets.UTF_8)).isEqualTo("second"));
    }

    @Test
    @DisplayName("contrat : un serveur injoignable lève une erreur, et rien n'est déposé")
    void injoignable() {
        assertThatThrownBy(() -> depotInjoignable().deposer("LOT-2.tsi", new byte[] {1, 2}))
                .isInstanceOf(IllegalStateException.class);
        assertThat(recu("LOT-2.tsi")).isEmpty();
    }
}
