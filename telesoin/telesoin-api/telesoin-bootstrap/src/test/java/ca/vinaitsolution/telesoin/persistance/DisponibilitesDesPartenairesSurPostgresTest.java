package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotDisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Disponibilités des partenaires sur PostgreSQL (critère 8.4; ADR-0077, Liquibase 119). */
@DisplayName("Disponibilités des partenaires sur PostgreSQL (critère 8.4; Liquibase 119)")
class DisponibilitesDesPartenairesSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotDisponibilitesDesPartenaires disponibilites;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("les déclarations non échues se lisent, la plus récente d'abord; rien ne se réécrit")
    void declarations() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID partenaire = UUID.randomUUID();
        jdbc.update("insert into partenaire (identifiant, etablissement, inscrit_par, inscrit_le) values (?, ?, 'pil', ?)",
                partenaire, ici.code(), Timestamp.from(Instant.now()));
        LocalDate lundi = LocalDate.of(2026, 11, 23);
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        DisponibiliteDuPartenaire mois = new DisponibiliteDuPartenaire(UUID.randomUUID(), ici, partenaire, lundi,
                lundi.plusDays(30), 4, "Jour", "julie", le);
        DisponibiliteDuPartenaire echue = new DisponibiliteDuPartenaire(UUID.randomUUID(), ici, partenaire,
                lundi.minusDays(10), lundi.minusDays(1), 2, null, "julie", le.plusSeconds(1));
        DisponibiliteDuPartenaire semaine = new DisponibiliteDuPartenaire(UUID.randomUUID(), ici, partenaire, lundi,
                lundi.plusDays(6), 0, null, "julie", le.plusSeconds(2));
        disponibilites.ajouter(mois);
        disponibilites.ajouter(echue);
        disponibilites.ajouter(semaine);

        ContexteAutorisation contexte = new ContexteAutorisation("pil", ici, Set.of(), Set.of());
        assertThat(disponibilites.depuis(contexte, partenaire, lundi)).containsExactly(semaine, mois);
        assertThat(disponibilites.depuis(new ContexteAutorisation("x", nouvelEtablissement(), Set.of(), Set.of()),
                partenaire, lundi)).isEmpty();
        assertThatThrownBy(() -> jdbc.update("update disponibilite_partenaire set places = 9 where identifiant = ?",
                mois.identifiant())).hasMessageContaining("ajout seul");
    }
}
