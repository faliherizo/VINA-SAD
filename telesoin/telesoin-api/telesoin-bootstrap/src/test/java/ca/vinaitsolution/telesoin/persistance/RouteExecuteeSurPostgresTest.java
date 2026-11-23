package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.DepotJustificationsDEcart;
import ca.vinaitsolution.telesoin.domain.route.JustificationDEcart;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Motifs des écarts de route sur PostgreSQL (critère 6.6; ADR-0070, Liquibase 114) : la plus récente fait foi, rien
 * ne se réécrit, un autre établissement ne les lit pas.
 */
@DisplayName("Route exécutée sur PostgreSQL (critère 6.6; Liquibase 114)")
class RouteExecuteeSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotJustificationsDEcart justifications;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels referentiels;

    @Test
    @DisplayName("la justification la plus récente fait foi; elle ne se réécrit pas; elle reste dans son établissement")
    void justifications() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation pilote = new ContexteAutorisation("pilote", ici, Set.of(), Set.of());
        // Un référentiel se sème au premier chargement pour l'établissement.
        referentiels.referentiel(ici, "motif-d-ecart-de-route");
        List<UUID> motifs = jdbc.queryForList("select id from valeur_referentiel where etablissement = ? and "
                + "type_cle = 'motif-d-ecart-de-route' order by ordre", UUID.class, ici.code());
        assertThat(motifs).as("le référentiel est semé").hasSizeGreaterThanOrEqualTo(2);
        UUID visite = UUID.randomUUID();
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        JustificationDEcart premiere = new JustificationDEcart(UUID.randomUUID(), ici, visite,
                new IdentifiantValeur(motifs.get(0)), "Pont fermé", "pilote", le);
        justifications.ajouter(premiere);
        justifications.ajouter(new JustificationDEcart(UUID.randomUUID(), ici, visite,
                new IdentifiantValeur(motifs.get(1)), null, "pilote.b", le.plusSeconds(60)));

        JustificationDEcart lue = justifications.desOccurrences(pilote, List.of(visite, UUID.randomUUID())).get(visite);
        assertThat(lue.motif().valeur()).isEqualTo(motifs.get(1));
        assertThat(lue.precision()).isNull();
        assertThat(lue.par()).isEqualTo("pilote.b");
        assertThat(lue.le()).isEqualTo(le.plusSeconds(60));
        assertThat(justifications.desOccurrences(pilote, List.of())).isEmpty();
        assertThat(justifications.desOccurrences(new ContexteAutorisation("autre", nouvelEtablissement(), Set.of(),
                Set.of()), List.of(visite))).isEmpty();
        assertThatThrownBy(() -> jdbc.update("update justification_d_ecart_de_route set justifie_par = 'x' "
                + "where identifiant = ?", premiere.identifiant())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from justification_d_ecart_de_route where identifiant = ?",
                premiere.identifiant())).hasMessageContaining("ajout seul");
    }
}
