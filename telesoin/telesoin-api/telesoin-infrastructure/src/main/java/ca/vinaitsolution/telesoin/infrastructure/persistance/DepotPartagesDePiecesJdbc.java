package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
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

/** Pièces jointes ouvertes aux partenaires (critères 8.2 et 8.4; ADR-0080, Liquibase 121), en ajout seul. */
@Repository
public class DepotPartagesDePiecesJdbc implements DepotPartagesDePieces {

    private static final String SELECTION = "select p.identifiant, p.etablissement, p.mandat_id, p.partenaire_id, "
            + "p.usager_id, p.piece_id, p.partage_par, p.partage_le, r.retire_par, r.retire_le, r.motif "
            + "from partage_piece_partenaire p left join retrait_partage_piece r on r.partage_id = p.identifiant "
            + "where p.etablissement = :etab ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotPartagesDePiecesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ajouter(PartageDePiece partage) {
        jdbc.update("insert into partage_piece_partenaire (identifiant, etablissement, mandat_id, partenaire_id, "
                        + "usager_id, piece_id, partage_par, partage_le) values (:id, :etab, :mandat, :partenaire, "
                        + ":usager, :piece, :par, :le)",
                new MapSqlParameterSource("id", partage.identifiant()).addValue("etab", partage.etablissement().code())
                        .addValue("mandat", partage.mandat()).addValue("partenaire", partage.partenaire())
                        .addValue("usager", partage.usager().valeur()).addValue("piece", partage.piece())
                        .addValue("par", partage.par()).addValue("le", utc(partage.le())));
    }

    @Override
    @Transactional
    public void retirer(PartageDePiece retire) {
        PartageDePiece.Retrait retrait = retire.retrait().orElseThrow();
        jdbc.update("insert into retrait_partage_piece (partage_id, etablissement, usager_id, retire_par, retire_le, "
                        + "motif) values (:id, :etab, :usager, :par, :le, :motif)",
                new MapSqlParameterSource("id", retire.identifiant()).addValue("etab", retire.etablissement().code())
                        .addValue("usager", retire.usager().valeur()).addValue("par", retrait.par())
                        .addValue("le", utc(retrait.le()))
                        .addValue("motif", retrait.motif()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PartageDePiece> partage(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(SELECTION + "and p.identifiant = :id", new MapSqlParameterSource("etab",
                contexte.etablissement().code()).addValue("id", identifiant), this::lire)
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartageDePiece> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats) {
        if (mandats.isEmpty()) {
            return List.of();
        }
        return jdbc.query(SELECTION + "and p.mandat_id in (:mandats) order by p.partage_le desc, p.identifiant",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("mandats", mandats),
                this::lire);
    }

    private PartageDePiece lire(ResultSet ligne, int rang) throws SQLException {
        String retirePar = ligne.getString("retire_par");
        Optional<PartageDePiece.Retrait> retrait = retirePar == null ? Optional.empty()
                : Optional.of(new PartageDePiece.Retrait(retirePar, instant(ligne, "retire_le"),
                ligne.getString("motif")));
        return new PartageDePiece(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                dialecte.lireUuid(ligne, "mandat_id"), dialecte.lireUuid(ligne, "partenaire_id"),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                dialecte.lireUuid(ligne, "piece_id"), ligne.getString("partage_par"),
                instant(ligne, "partage_le"), retrait);
    }

    private static LocalDateTime utc(java.time.Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static java.time.Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
