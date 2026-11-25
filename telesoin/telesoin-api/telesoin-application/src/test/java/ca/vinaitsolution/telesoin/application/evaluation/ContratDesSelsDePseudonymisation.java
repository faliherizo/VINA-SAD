package ca.vinaitsolution.telesoin.application.evaluation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.evaluation.Pseudonyme;
import ca.vinaitsolution.telesoin.domain.evaluation.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.evaluation.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link SelsDePseudonymisation} (ADR-0101), exécuté contre chaque implémentation — le sel au coffre
 * (double en mémoire, émulateur Lowkey Vault) et le repli de développement : même comportement observable (LSP).
 */
public abstract class ContratDesSelsDePseudonymisation {

    /** Les sels à éprouver. */
    protected abstract SelsDePseudonymisation sels();

    /** Un établissement que l'implémentation n'a encore jamais vu. */
    protected abstract IdentifiantEtablissement nouvelEtablissement();

    @Test
    @DisplayName("le sel rendu compte au moins 16 caractères et une version positive ou nulle")
    void selValable() {
        SelDePseudonymisation sel = sels().courant(nouvelEtablissement());

        assertThat(sel.valeur()).hasSizeGreaterThanOrEqualTo(SelDePseudonymisation.LONGUEUR_MINIMALE);
        assertThat(sel.version()).isNotNegative();
    }

    @Test
    @DisplayName("tant qu'il n'est pas renouvelé, le sel est le même : deux extractions se recoupent")
    void stable() {
        SelsDePseudonymisation sels = sels();
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());

        SelDePseudonymisation premier = sels.courant(ici);
        SelDePseudonymisation second = sels.courant(ici);

        assertThat(second).isEqualTo(premier);
        assertThat(Pseudonyme.sous(usager, second)).isEqualTo(Pseudonyme.sous(usager, premier));
    }

    @Test
    @DisplayName("le sel ne s'écrit jamais en clair dans une trace")
    void masque() {
        SelDePseudonymisation sel = sels().courant(nouvelEtablissement());

        assertThat(sel.toString()).doesNotContain(sel.valeur()).contains("masquée");
    }
}
