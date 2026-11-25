package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Revocation;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Trace;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.clientexterne.IdentifiantDeClient;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotClientsExternes} (ADR-0096), exécuté contre chaque implémentation — le double en
 * mémoire et l'adaptateur PostgreSQL : même comportement observable, cloisonnement et refus compris.
 */
public abstract class ContratDuDepotDesClientsExternes {

    protected abstract DepotClientsExternes depot();

    /** Un établissement que le dépôt n'a encore jamais vu. */
    protected abstract IdentifiantEtablissement nouvelEtablissement();

    private static final Instant MIDI = Instant.parse("2026-11-24T17:00:00Z").truncatedTo(ChronoUnit.MILLIS);

    public static ClientExterne client(IdentifiantEtablissement etablissement, String identifiant,
                                          Instant le) {
        return new ClientExterne(UUID.randomUUID(), etablissement, new IdentifiantDeClient(identifiant), "svc.alpha",
                EnumSet.of(ScopeDEchange.DEMANDES_LIRE, ScopeDEchange.PIECES_DEPOSER), true, new Trace("admin", le),
                Optional.empty());
    }

    private static ContexteAutorisation contexte(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("admin", etablissement, Set.of(), Set.of());
    }

    @Test
    @DisplayName("un client enregistré se relit dans son établissement, et par son identifiant de client de partout")
    void enregistrerEtRelire() {
        DepotClientsExternes depot = depot();
        IdentifiantEtablissement ici = nouvelEtablissement();
        String identifiant = "contrat-" + UUID.randomUUID();
        ClientExterne ancien = client(ici, identifiant, MIDI);
        ClientExterne recent = client(ici, identifiant + "-2", MIDI.plusSeconds(60));

        depot.enregistrer(ancien);
        depot.enregistrer(recent);

        assertThat(depot.deLEtablissement(contexte(ici))).containsExactly(recent, ancien);
        assertThat(depot.client(contexte(ici), ancien.identifiant())).contains(ancien);
        assertThat(depot.parIdentifiantDeClient(new IdentifiantDeClient(identifiant))).contains(ancien);
        assertThat(depot.identifiantPris(new IdentifiantDeClient(identifiant))).isTrue();
        assertThat(depot.identifiantPris(new IdentifiantDeClient(identifiant + "-inconnu"))).isFalse();
        assertThat(depot.parIdentifiantDeClient(new IdentifiantDeClient(identifiant + "-inconnu"))).isEmpty();
        assertThat(depot.client(contexte(ici), UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("un autre établissement ne voit rien, mais l'identifiant de client reste pris pour lui")
    void cloisonnement() {
        DepotClientsExternes depot = depot();
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        String identifiant = "contrat-" + UUID.randomUUID();
        ClientExterne alpha = client(ici, identifiant, MIDI);
        depot.enregistrer(alpha);

        assertThat(depot.deLEtablissement(contexte(ailleurs))).isEmpty();
        assertThat(depot.client(contexte(ailleurs), alpha.identifiant())).isEmpty();
        assertThat(depot.identifiantPris(new IdentifiantDeClient(identifiant))).isTrue();
    }

    @Test
    @DisplayName("une révocation s'inscrit une fois; la seconde est refusée")
    void revoquerUneFois() {
        DepotClientsExternes depot = depot();
        IdentifiantEtablissement ici = nouvelEtablissement();
        ClientExterne alpha = client(ici, "contrat-" + UUID.randomUUID(), MIDI);
        depot.enregistrer(alpha);
        ClientExterne revoque = alpha.revoquer(new Revocation(new Trace("admin", MIDI.plusSeconds(120)), "Fin"));

        assertThat(depot.revoquer(revoque)).isTrue();
        assertThat(depot.revoquer(revoque)).isFalse();
        assertThat(depot.client(contexte(ici), alpha.identifiant())).contains(revoque);
        assertThat(depot.parIdentifiantDeClient(alpha.client())).contains(revoque);
    }
}
