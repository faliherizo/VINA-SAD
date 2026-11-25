package ca.vinaitsolution.telesoin.infrastructure.cles;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotSelsEnveloppes} (ADR-0101), exécuté contre le double en mémoire et l'adaptateur JDBC
 * sur PostgreSQL : même comportement observable (LSP).
 */
public abstract class ContratDuDepotDesSelsEnveloppes {

    private static final Instant LE = Instant.parse("2027-03-01T15:00:00Z").truncatedTo(ChronoUnit.MILLIS);

    protected abstract DepotSelsEnveloppes depot();

    /** Un établissement existant, que le dépôt n'a encore jamais vu. */
    protected abstract IdentifiantEtablissement nouvelEtablissement();

    private static SelEnveloppe sel(IdentifiantEtablissement etablissement, int version, byte octet) {
        return new SelEnveloppe(etablissement, version, new CleEnveloppee("cle-v" + version, new byte[] {octet, 7}),
                "systeme", LE);
    }

    @Test
    @DisplayName("les versions se relisent telles qu'ajoutées, de la plus ancienne à la plus récente")
    void relecture() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        DepotSelsEnveloppes depot = depot();

        assertThat(depot.versions(ici)).isEmpty();
        assertThat(depot.ajouterSiAbsente(sel(ici, 2, (byte) 2))).isTrue();
        assertThat(depot.ajouterSiAbsente(sel(ici, 1, (byte) 1))).isTrue();

        assertThat(depot.versions(ici)).containsExactly(sel(ici, 1, (byte) 1), sel(ici, 2, (byte) 2));
    }

    @Test
    @DisplayName("une version déjà présente n'est pas remplacée : la première fait foi")
    void premiereFaitFoi() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        DepotSelsEnveloppes depot = depot();
        depot.ajouterSiAbsente(sel(ici, 1, (byte) 1));

        assertThat(depot.ajouterSiAbsente(sel(ici, 1, (byte) 9))).isFalse();
        assertThat(depot.versions(ici)).containsExactly(sel(ici, 1, (byte) 1));
    }

    @Test
    @DisplayName("les versions d'un établissement ne se lisent pas depuis un autre")
    void cloisonnement() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        depot().ajouterSiAbsente(sel(ici, 1, (byte) 1));

        assertThat(depot().versions(ailleurs)).isEmpty();
    }
}
