package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partenaire.FormatDePieceDeposee;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Decision;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Fichier;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Trace;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Pièces déposées par les partenaires et décisions (critère 8.4; ADR-0089, Liquibase 129), en ajout seul. */
@Repository
public class DepotPiecesDeposeesJdbc implements DepotPiecesDeposees {

    private static final String SELECTION = "select p.identifiant, p.etablissement, p.mandat_id, p.partenaire_id, "
            + "p.usager_id, p.titre, p.nom_du_fichier, p.format, p.taille, p.empreinte, p.verdict_analyse, p.detail_analyse, "
            + "p.depose_par, p.depose_le, d.acceptee, d.motif, d.categorie_id, d.piece_id, d.decide_par, d.decide_le "
            + "from piece_deposee_partenaire p left join decision_piece_deposee d on d.depot_id = p.identifiant "
            + "where p.etablissement = :etab ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotPiecesDeposeesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ajouter(PieceDeposeeParLePartenaire depot) {
        Fichier fichier = depot.fichier();
        jdbc.update("insert into piece_deposee_partenaire (identifiant, etablissement, mandat_id, partenaire_id, "
                        + "usager_id, titre, nom_du_fichier, format, taille, empreinte, verdict_analyse, detail_analyse, "
                        + "depose_par, depose_le) values (:id, :etab, :mandat, :partenaire, :usager, :titre, :nom, "
                        + ":format, :taille, :empreinte, :analyse, :detail, :par, :le)",
                new MapSqlParameterSource("id", depot.identifiant()).addValue("etab", depot.etablissement().code())
                        .addValue("mandat", depot.mandat()).addValue("partenaire", depot.partenaire())
                        .addValue("usager", depot.usager().valeur()).addValue("titre", fichier.titre())
                        .addValue("nom", fichier.nom()).addValue("format", fichier.format().name())
                        .addValue("taille", fichier.taille()).addValue("empreinte", fichier.empreinte())
                        .addValue("analyse", depot.analyse().etat().name())
                        .addValue("detail", depot.analyse().detail()).addValue("par", depot.depot().par())
                        .addValue("le", utc(depot.depot().le())));
    }

    @Override
    @Transactional
    public void decider(PieceDeposeeParLePartenaire decide) {
        Decision decision = decide.decision().orElseThrow();
        jdbc.update("insert into decision_piece_deposee (depot_id, etablissement, usager_id, acceptee, motif, "
                        + "categorie_id, piece_id, decide_par, decide_le) values (:id, :etab, :usager, :acceptee, "
                        + ":motif, :categorie, :piece, :par, :le)",
                new MapSqlParameterSource("id", decide.identifiant()).addValue("etab", decide.etablissement().code())
                        .addValue("usager", decide.usager().valeur()).addValue("acceptee", decision.acceptee())
                        .addValue("motif", decision.motif()).addValue("categorie", decision.categorie())
                        .addValue("piece", decision.piece()).addValue("par", decision.par())
                        .addValue("le", utc(decision.le())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PieceDeposeeParLePartenaire> depot(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(SELECTION + "and p.identifiant = :id", new MapSqlParameterSource("etab",
                contexte.etablissement().code()).addValue("id", identifiant), this::lire)
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PieceDeposeeParLePartenaire> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats) {
        if (mandats.isEmpty()) {
            return List.of();
        }
        return jdbc.query(SELECTION + "and p.mandat_id in (:mandats) order by p.depose_le desc, p.identifiant",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("mandats", mandats),
                this::lire);
    }

    private PieceDeposeeParLePartenaire lire(ResultSet ligne, int rang) throws SQLException {
        String decidePar = ligne.getString("decide_par");
        Optional<Decision> decision = decidePar == null ? Optional.empty()
                : Optional.of(new Decision(ligne.getBoolean("acceptee"), ligne.getString("motif"),
                dialecte.lireUuid(ligne, "categorie_id"), dialecte.lireUuid(ligne, "piece_id"), decidePar,
                instant(ligne, "decide_le")));
        return new PieceDeposeeParLePartenaire(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                dialecte.lireUuid(ligne, "mandat_id"), dialecte.lireUuid(ligne, "partenaire_id"),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                new Fichier(ligne.getString("titre"), ligne.getString("nom_du_fichier"),
                        FormatDePieceDeposee.valueOf(ligne.getString("format")), ligne.getLong("taille"),
                        ligne.getString("empreinte")),
                new Analyse(EtatDAnalyse.valueOf(ligne.getString("verdict_analyse")), ligne.getString("detail_analyse")),
                new Trace(ligne.getString("depose_par"), instant(ligne, "depose_le")), decision);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
