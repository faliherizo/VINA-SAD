package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures;
import ca.vinaitsolution.telesoin.domain.usager.DepotAutorisationsDHeures;
import ca.vinaitsolution.telesoin.domain.usager.Periodicite;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotAutorisationsDHeures} (ADR-0174), exécuté contre chaque implémentation — en mémoire et
 * JPA sur PostgreSQL et SQL Server — pour qu'elles se substituent l'une à l'autre (LSP) : une autorisation se relit à l'identique,
 * facultatifs compris; rien ne franchit l'usager ni l'établissement; une autorisation ne se remplace qu'une fois, et le
 * refus est le même partout.
 */
public abstract class ContratDuDepotDesHeuresAutorisees {

    private static final Instant LE = Instant.parse("2026-11-01T14:00:00Z");

    /** Le dépôt essayé. */
    protected abstract DepotAutorisationsDHeures depot();

    /** Un établissement neuf, où le dépôt n'a encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    /** Un usager inscrit dans cet établissement. */
    protected abstract IdentifiantUsager usager(IdentifiantEtablissement etablissement);

    /** Un service offert de cet établissement. */
    protected abstract IdentifiantValeur service(IdentifiantEtablissement etablissement);

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    private static AutorisationDHeures autorisation(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                                    AutorisationDHeures.Termes termes, Optional<UUID> remplace) {
        return new AutorisationDHeures(UUID.randomUUID(), usager, etablissement, termes,
                new AutorisationDHeures.Decision(LocalDate.of(2026, 10, 28), Optional.empty(), "inf.tremblay", LE),
                remplace);
    }

    private static AutorisationDHeures.Termes termes(IdentifiantValeur service, String heures) {
        return new AutorisationDHeures.Termes(new AutorisationDHeures.HeuresParPeriode(new BigDecimal(heures),
                Periodicite.SEMAINE), new AutorisationDHeures.Validite(LocalDate.of(2026, 11, 2), Optional.empty()),
                new AutorisationDHeures.Visee(service, Optional.empty()));
    }

    @Test
    @DisplayName("une autorisation se relit à l'identique, fin, besoins, référence et remplacement compris ou absents")
    void relue() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager usager = usager(ici);
        IdentifiantValeur service = service(ici);
        AutorisationDHeures simple = autorisation(ici, usager, termes(service, "12"), Optional.empty());
        AutorisationDHeures complete = new AutorisationDHeures(UUID.randomUUID(), usager, ici,
                new AutorisationDHeures.Termes(new AutorisationDHeures.HeuresParPeriode(new BigDecimal("37.75"),
                        Periodicite.MOIS), new AutorisationDHeures.Validite(LocalDate.of(2026, 12, 1),
                        Optional.of(LocalDate.of(2027, 5, 31))),
                        new AutorisationDHeures.Visee(service, Optional.of("Aide au bain, repas"))),
                new AutorisationDHeures.Decision(LocalDate.of(2026, 11, 20), Optional.of("D-2026-118"),
                        "inf.gagnon", LE.plusSeconds(3600)), Optional.of(simple.identifiant()));

        depot().autoriser(simple);
        depot().autoriser(complete);

        assertThat(depot().deLUsager(dans(ici), usager)).containsExactlyInAnyOrder(simple, complete);
    }

    @Test
    @DisplayName("une autorisation ne se remplace qu'une fois")
    void remplaceeUneFois() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager usager = usager(ici);
        IdentifiantValeur service = service(ici);
        AutorisationDHeures ancienne = autorisation(ici, usager, termes(service, "12"), Optional.empty());
        depot().autoriser(ancienne);
        depot().autoriser(autorisation(ici, usager, termes(service, "15"), Optional.of(ancienne.identifiant())));

        assertThatThrownBy(() -> depot().autoriser(autorisation(ici, usager, termes(service, "16"),
                Optional.of(ancienne.identifiant())))).isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Cette autorisation est déjà remplacée : remplacez la plus récente.");
        assertThat(depot().deLUsager(dans(ici), usager)).hasSize(2);
    }

    @Test
    @DisplayName("on ne lit que l'usager visé, dans l'établissement du contexte")
    void cloisonne() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        IdentifiantUsager usager = usager(ici);
        IdentifiantUsager autre = usager(ici);
        depot().autoriser(autorisation(ici, usager, termes(service(ici), "12"), Optional.empty()));

        assertThat(depot().deLUsager(dans(ici), autre)).isEmpty();
        assertThat(depot().deLUsager(dans(ailleurs), usager)).isEmpty();
    }
}
