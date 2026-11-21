package ca.vinaitsolution.telesoin.infrastructure.debit;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Compteur de quotas de l'instance (ADR-0049)")
class CompteurParFenetreEnMemoireTest implements ContratDuCompteurParFenetre {

    private final CompteurParFenetreEnMemoire compteur = new CompteurParFenetreEnMemoire();

    @Override
    public CompteurParFenetre compteur() {
        return compteur;
    }

    @Test
    @DisplayName("rend exactement le nombre de fenêtres oubliées, et zéro quand il n'y a rien à oublier")
    void nombreOublie() {
        Instant t = Instant.parse("2026-11-20T10:00:00Z");
        compteur.incrementer("a", new FenetreDeQuota(t, t.plusSeconds(60)));
        compteur.incrementer("b", new FenetreDeQuota(t, t.plusSeconds(60)));
        compteur.incrementer("c", new FenetreDeQuota(t.plusSeconds(60), t.plusSeconds(120)));

        assertThat(compteur.oublierLesFenetresCloses(t.plusSeconds(60))).isEqualTo(2);
        assertThat(compteur.oublierLesFenetresCloses(t.plusSeconds(60))).isZero();
    }
}
