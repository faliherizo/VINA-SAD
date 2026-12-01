package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.MilieuDeVie;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotMilieuxDeVie} (ADR-0172), exécuté contre chaque implémentation — en mémoire et JDBC sur
 * PostgreSQL — pour qu'elles se substituent l'une à l'autre (LSP) : une déclaration se relit à l'identique, facultatifs
 * compris; rien ne franchit l'usager ni l'établissement; rien ne se remplace, tout s'ajoute.
 */
public abstract class ContratDuDepotDesMilieuxDeVie {

    private static final Instant LE = Instant.parse("2026-11-01T14:00:00Z");

    /** Le dépôt essayé. */
    protected abstract DepotMilieuxDeVie depot();

    /** Un établissement neuf, où le dépôt n'a encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    /** Un usager inscrit dans cet établissement. */
    protected abstract IdentifiantUsager usager(IdentifiantEtablissement etablissement);

    /** Un type de milieu de vie de cet établissement. */
    protected abstract IdentifiantValeur type(IdentifiantEtablissement etablissement);

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    private static MilieuDeVie milieu(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                      IdentifiantValeur type, MilieuDeVie.Lieu lieu, LocalDate depuis) {
        return new MilieuDeVie(UUID.randomUUID(), usager, etablissement, lieu, depuis,
                new MilieuDeVie.Declaration("inf.tremblay", LE));
    }

    @Test
    @DisplayName("une déclaration se relit à l'identique, ressource et précision comprises ou absentes")
    void relue() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager usager = usager(ici);
        IdentifiantValeur type = type(ici);
        MilieuDeVie complet = milieu(ici, usager, type, new MilieuDeVie.Lieu(type, Optional.of(UUID.randomUUID()),
                Optional.of("Chambre 12"), "300, boulevard de Gaspé"), LocalDate.of(2026, 11, 2));
        MilieuDeVie simple = milieu(ici, usager, type, new MilieuDeVie.Lieu(type, Optional.empty(), Optional.empty(),
                "12, rue des Érables"), LocalDate.of(2026, 1, 5));

        depot().declarer(complet);
        depot().declarer(simple);

        assertThat(depot().deLUsager(dans(ici), usager)).containsExactlyInAnyOrder(complet, simple);
    }

    @Test
    @DisplayName("deux déclarations du même jour restent toutes deux : la correction s'ajoute")
    void correctionAjoutee() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager usager = usager(ici);
        IdentifiantValeur type = type(ici);
        MilieuDeVie.Lieu lieu = new MilieuDeVie.Lieu(type, Optional.empty(), Optional.empty(), "12, rue des Érables");
        LocalDate jour = LocalDate.of(2026, 11, 2);

        depot().declarer(milieu(ici, usager, type, lieu, jour));
        depot().declarer(milieu(ici, usager, type, lieu, jour));

        assertThat(depot().deLUsager(dans(ici), usager)).hasSize(2);
    }

    @Test
    @DisplayName("on ne lit que l'usager visé, dans l'établissement du contexte")
    void cloisonne() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        IdentifiantUsager usager = usager(ici);
        IdentifiantUsager autre = usager(ici);
        IdentifiantValeur type = type(ici);
        depot().declarer(milieu(ici, usager, type, new MilieuDeVie.Lieu(type, Optional.empty(), Optional.empty(),
                "12, rue des Érables"), LocalDate.of(2026, 1, 5)));

        assertThat(depot().deLUsager(dans(ici), autre)).isEmpty();
        assertThat(depot().deLUsager(dans(ailleurs), usager)).isEmpty();
    }
}
