package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Analyse;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Fichier;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Trace;
import java.nio.charset.StandardCharsets;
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

/** Pièces déposées par les partenaires sur PostgreSQL (critère 8.4; ADR-0089, Liquibase 129). */
@DisplayName("Pièces déposées par les partenaires sur PostgreSQL (critère 8.4; Liquibase 129)")
class PiecesDeposeesSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotPiecesDeposees depots;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("une pièce se dépose, se décide une fois, se lit par mandat dans son seul établissement; rien ne se réécrit")
    void deposerEtDecider() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID louise = UUID.randomUUID();
        PartenairesDEssai.peupler(jdbc, ici, louise, "depose");
        Map<String, Object> mandat = jdbc.queryForMap("select identifiant, partenaire_id from mandat_partenaire "
                + "where usager_id = ?", louise);
        UUID leMandat = (UUID) mandat.get("identifiant");
        Instant le = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        Fichier fichier = Fichier.recu("Rapport de visite", "rapport.pdf", "application/pdf",
                "%PDF-1.7 rapport".getBytes(StandardCharsets.UTF_8));
        PieceDeposeeParLePartenaire rapport = new PieceDeposeeParLePartenaire(UUID.randomUUID(), ici, leMandat,
                (UUID) mandat.get("partenaire_id"), new IdentifiantUsager(louise), fichier,
                new Analyse(EtatDAnalyse.NON_ANALYSE, "Aucun analyseur"), new Trace("julie", le), Optional.empty());
        PieceDeposeeParLePartenaire photo = new PieceDeposeeParLePartenaire(UUID.randomUUID(), ici, leMandat,
                (UUID) mandat.get("partenaire_id"), new IdentifiantUsager(louise), fichier,
                new Analyse(EtatDAnalyse.SAIN, null), new Trace("julie", le.plusSeconds(60)), null);
        depots.ajouter(rapport);
        depots.ajouter(photo);
        PieceDeposeeParLePartenaire accepte = rapport.accepter(UUID.randomUUID(), UUID.randomUUID(), "inf.a",
                le.plusSeconds(120));
        PieceDeposeeParLePartenaire refuse = photo.refuser("Illisible", "inf.a", le.plusSeconds(180));
        depots.decider(accepte);
        depots.decider(refuse);

        ContexteAutorisation contexte = new ContexteAutorisation("inf.a", ici, Set.of(), Set.of());
        assertThat(depots.depot(contexte, rapport.identifiant())).contains(accepte);
        assertThat(depots.desMandats(contexte, List.of(leMandat)))
                .filteredOn(un -> un.depot().par().equals("julie")).containsExactly(refuse, accepte);
        assertThat(depots.desMandats(contexte, List.of())).isEmpty();
        ContexteAutorisation ailleurs = new ContexteAutorisation("x", nouvelEtablissement(), Set.of(), Set.of());
        assertThat(depots.depot(ailleurs, photo.identifiant())).isEmpty();
        assertThat(depots.desMandats(ailleurs, List.of(leMandat))).isEmpty();
        assertThatThrownBy(() -> depots.decider(refuse)).as("une décision ne se consigne qu'une fois")
                .hasMessageContaining("decision_piece_deposee");
        assertThatThrownBy(() -> jdbc.update("update piece_deposee_partenaire set titre = 'x' where identifiant = ?",
                rapport.identifiant())).hasMessageContaining("en ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from decision_piece_deposee where depot_id = ?",
                rapport.identifiant())).hasMessageContaining("en ajout seul");
        assertThatThrownBy(() -> jdbc.update("update piece_deposee_partenaire set format = 'EXE' where identifiant = ?",
                photo.identifiant())).hasMessageContaining("en ajout seul");
        UUID autre = UUID.randomUUID();
        assertThatThrownBy(() -> jdbc.update("insert into piece_deposee_partenaire (identifiant, etablissement, "
                + "mandat_id, partenaire_id, usager_id, titre, nom_du_fichier, format, taille, empreinte, verdict_analyse, "
                + "depose_par, depose_le) values (?, ?, ?, ?, ?, 't', 'a.exe', 'EXE', 1, ?, 'NON_ANALYSE', 'j', now())",
                autre, ici.code(), leMandat, mandat.get("partenaire_id"), louise, "0".repeat(64)))
                .as("format hors liste blanche").hasMessageContaining("ck_piece_deposee_format");
        assertThatThrownBy(() -> jdbc.update("insert into decision_piece_deposee (depot_id, etablissement, usager_id, "
                + "acceptee, decide_par, decide_le) values (?, ?, ?, false, 'x', now())", rapport.identifiant(),
                ici.code(), louise)).as("refus sans motif").hasMessageContaining("ck_decision_piece_deposee");
    }
}
