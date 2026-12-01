package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDEvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.ProfilIsoSmaf;
import ca.vinaitsolution.telesoin.domain.usager.ScoreSmaf;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotEvaluationsRsipa} (ADR-0177), exécuté contre chaque implémentation — en mémoire et JDBC
 * sur PostgreSQL — pour qu'elles se substituent l'une à l'autre (LSP) : une évaluation se relit à l'identique,
 * provenance comprise; une empreinte ne se verse qu'une fois par établissement; rien ne franchit l'usager ni
 * l'établissement; la plus récemment évaluée vient d'abord.
 */
public abstract class ContratDuDepotDesEvaluationsRsipa {

    private static final Instant LE = Instant.parse("2026-12-01T15:00:00Z");

    /** Le dépôt essayé. */
    protected abstract DepotEvaluationsRsipa depot();

    /** Un établissement neuf, où le dépôt n'a encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    /** Un usager inscrit dans cet établissement. */
    protected abstract IdentifiantUsager usager(IdentifiantEtablissement etablissement);

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    private static EvaluationRsipa evaluation(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                              LocalDate jour, String empreinte, ContenuDEvaluationRsipa.Precisions plus) {
        return new EvaluationRsipa(UUID.randomUUID(), usager, etablissement, new ContenuDEvaluationRsipa(jour,
                new ProfilIsoSmaf(7), Optional.of(new ScoreSmaf(new BigDecimal("-38.5"))), plus),
                new EvaluationRsipa.Provenance(new EvaluationRsipa.Origine("export-rsipa.csv", "f".repeat(64), 2, 1),
                        empreinte, "agent.accueil", LE));
    }

    private static String empreinte() {
        return UUID.randomUUID().toString().replace("-", "") + "0".repeat(32);
    }

    @Test
    @DisplayName("une évaluation versée se relit à l'identique, provenance comprise; la plus récente d'abord")
    void relue() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager louise = usager(ici);
        EvaluationRsipa complete = evaluation(ici, louise, LocalDate.of(2026, 11, 3), empreinte(),
                new ContenuDEvaluationRsipa.Precisions(Optional.of("Réévaluation"), Optional.of("E-77"),
                        Optional.of("Aide au bain")));
        EvaluationRsipa ancienne = new EvaluationRsipa(UUID.randomUUID(), louise, ici, new ContenuDEvaluationRsipa(
                LocalDate.of(2025, 5, 1), new ProfilIsoSmaf(4), Optional.empty(), null), complete.provenance()
                .avecEmpreinte(empreinte()));

        assertThat(depot().verser(List.of(ancienne, complete))).containsExactlyInAnyOrder(
                ancienne.provenance().empreinte(), complete.provenance().empreinte());

        assertThat(depot().deLUsager(dans(ici), louise)).containsExactly(complete, ancienne);
    }

    @Test
    @DisplayName("une empreinte déjà versée dans l'établissement ne l'est pas une seconde fois; ailleurs, elle l'est")
    void idempotent() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        IdentifiantUsager louise = usager(ici);
        String empreinte = empreinte();
        depot().verser(List.of(evaluation(ici, louise, LocalDate.of(2026, 11, 3), empreinte, null)));

        assertThat(depot().verser(List.of(evaluation(ici, louise, LocalDate.of(2026, 11, 3), empreinte, null))))
                .isEmpty();
        assertThat(depot().deLUsager(dans(ici), louise)).hasSize(1);
        assertThat(depot().dejaVersees(dans(ici), List.of(empreinte, empreinte()))).containsExactly(empreinte);
        assertThat(depot().dejaVersees(dans(ailleurs), List.of(empreinte))).isEmpty();
        IdentifiantUsager marc = usager(ailleurs);
        assertThat(depot().verser(List.of(evaluation(ailleurs, marc, LocalDate.of(2026, 11, 3), empreinte, null))))
                .containsExactly(empreinte);
        assertThat(depot().verser(List.of())).isEmpty();
        assertThat(depot().dejaVersees(dans(ici), List.of())).isEmpty();
    }

    @Test
    @DisplayName("rien ne franchit l'usager ni l'établissement")
    void cloisonne() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager louise = usager(ici);
        IdentifiantUsager marc = usager(ici);
        depot().verser(List.of(evaluation(ici, louise, LocalDate.of(2026, 11, 3), empreinte(), null)));

        assertThat(depot().deLUsager(dans(ici), marc)).isEmpty();
        assertThat(depot().deLUsager(dans(etablissement()), louise)).isEmpty();
    }
}
