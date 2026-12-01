package ca.vinaitsolution.telesoin.application.rapport;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.CibleDIndicateur;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.rapport.IndicateurCible;
import ca.vinaitsolution.telesoin.domain.rapport.NiveauDeRegroupement;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDeCible;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiqueCiblee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotCiblesDIndicateurs} (ADR-0175), exécuté contre chaque implémentation — en mémoire et JDBC
 * sur PostgreSQL — pour qu'elles se substituent l'une à l'autre (LSP) : une version se relit à l'identique,
 * facultatifs compris; rien ne franchit l'établissement; rien ne se remplace, tout s'ajoute.
 */
public abstract class ContratDuDepotDesCiblesDIndicateurs {

    private static final Instant LE = Instant.parse("2026-11-01T14:00:00Z");

    /** Le dépôt essayé. */
    protected abstract DepotCiblesDIndicateurs depot();

    /** Un établissement neuf, où le dépôt n'a encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    /** Un service offert de cet établissement. */
    protected abstract IdentifiantValeur service(IdentifiantEtablissement etablissement);

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    @Test
    @DisplayName("une version se relit à l'identique, valeur, fin et source comprises ou absentes")
    void relue() {
        IdentifiantEtablissement ici = etablissement();
        CibleDIndicateur complete = new CibleDIndicateur(UUID.randomUUID(), ici,
                IndicateurCible.DUREE_DE_L_ATTENTE, StatistiqueCiblee.PERCENTILE_90,
                new PorteeDeCible(NiveauDeRegroupement.SERVICE, service(ici)), new BigDecimal("45.5"),
                new CibleDIndicateur.Validite(LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31)),
                "Entente de gestion 2026-2027", new CibleDIndicateur.Declaration("pilote.sad", LE));
        CibleDIndicateur aFixer = new CibleDIndicateur(UUID.randomUUID(), ici, IndicateurCible.USAGERS_EN_ATTENTE,
                StatistiqueCiblee.NOMBRE, PorteeDeCible.ETABLISSEMENT, null,
                new CibleDIndicateur.Validite(LocalDate.of(2026, 1, 1), null), null,
                new CibleDIndicateur.Declaration("pilote.sad", LE.plusSeconds(60)));

        depot().declarer(complete);
        depot().declarer(aFixer);

        assertThat(depot().versions(dans(ici))).usingRecursiveFieldByFieldElementComparator(
                        org.assertj.core.api.recursive.comparison.RecursiveComparisonConfiguration.builder()
                                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class).build())
                .containsExactlyInAnyOrder(complete, aFixer);
    }

    @Test
    @DisplayName("deux versions de même portée s'ajoutent l'une à l'autre; rien ne franchit l'établissement")
    void ajoutSeulEtCloisonnement() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        for (String valeur : new String[] {"5", "3"}) {
            depot().declarer(new CibleDIndicateur(UUID.randomUUID(), ici, IndicateurCible.USAGERS_EN_ATTENTE,
                    StatistiqueCiblee.NOMBRE, PorteeDeCible.ETABLISSEMENT, new BigDecimal(valeur),
                    new CibleDIndicateur.Validite(LocalDate.of(2026, 1, 1), null), null,
                    new CibleDIndicateur.Declaration("pilote.sad", LE)));
        }

        assertThat(depot().versions(dans(ici))).hasSize(2);
        assertThat(depot().versions(dans(ailleurs))).isEmpty();
    }
}
