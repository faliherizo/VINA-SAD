package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Pièces ouvertes aux partenaires sur PostgreSQL (critère 8.2; ADR-0080, Liquibase 121). */
@DisplayName("Partages de pièces sur PostgreSQL (critère 8.2; Liquibase 121)")
class PartagesDePiecesSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotPartagesDePieces partages;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("un partage s'ajoute, se retire une fois, se lit par mandat dans son seul établissement; rien ne se réécrit")
    void partagerEtRetirer() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = UUID.randomUUID();
        PartenairesDEssai.peupler(jdbc, ici, louise, "partage");
        Map<String, Object> mandat = jdbc.queryForMap("select identifiant, partenaire_id from mandat_partenaire "
                + "where usager_id = ?", louise);
        UUID leMandat = (UUID) mandat.get("identifiant");
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        PartageDePiece ancien = new PartageDePiece(UUID.randomUUID(), ici, leMandat,
                (UUID) mandat.get("partenaire_id"), new IdentifiantUsager(louise), UUID.randomUUID(), "inf.a", le,
                Optional.empty());
        PartageDePiece recent = new PartageDePiece(UUID.randomUUID(), ici, leMandat,
                (UUID) mandat.get("partenaire_id"), new IdentifiantUsager(louise), UUID.randomUUID(), "inf.a",
                le.plusSeconds(60), null);
        partages.ajouter(ancien);
        partages.ajouter(recent);
        PartageDePiece retire = ancien.retirer(new PartageDePiece.Retrait("inf.b", le.plusSeconds(120), "Plus utile"));
        partages.retirer(retire);

        ContexteAutorisation contexte = new ContexteAutorisation("inf.a", ici, Set.of(), Set.of());
        assertThat(partages.partage(contexte, ancien.identifiant())).contains(retire);
        assertThat(partages.desMandats(contexte, List.of(leMandat))).filteredOn(un -> !un.par().startsWith("interv"))
                .containsExactly(recent, retire);
        assertThat(partages.desMandats(contexte, List.of())).isEmpty();
        ContexteAutorisation ailleurs = new ContexteAutorisation("x", nouvelEtablissement(), Set.of(), Set.of());
        assertThat(partages.partage(ailleurs, recent.identifiant())).isEmpty();
        assertThat(partages.desMandats(ailleurs, List.of(leMandat))).isEmpty();
        assertThatThrownBy(() -> partages.retirer(retire)).as("un retrait ne se consigne qu'une fois")
                .hasMessageContaining("retrait_partage_piece");
        assertThatThrownBy(() -> jdbc.update("update partage_piece_partenaire set piece_id = ? where identifiant = ?",
                UUID.randomUUID(), recent.identifiant())).hasMessageContaining("en ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from retrait_partage_piece where partage_id = ?",
                ancien.identifiant())).hasMessageContaining("en ajout seul");
    }
}
