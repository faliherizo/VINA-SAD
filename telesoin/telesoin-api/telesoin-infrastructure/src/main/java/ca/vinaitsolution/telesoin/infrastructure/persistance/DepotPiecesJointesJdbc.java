package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.FormatDeFichier;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pièces jointes et leurs retraits (critère 3.7, ADR-0061, Liquibase 105), en ajout seul; avec le verdict de
 * l'analyse antivirus à la réception (ADR-0094, Liquibase 135).
 */
@Repository
public class DepotPiecesJointesJdbc implements DepotPiecesJointes {

    private static final String LECTURE = "select p.identifiant, p.etablissement, p.usager_id, p.categorie_valeur_id, "
            + "p.titre, p.nom_du_fichier, p.format, p.taille, p.empreinte, p.deposee_par, p.deposee_le, "
            + "p.verdict_analyse, p.detail_analyse, "
            + "r.retiree_par, r.retiree_le, r.motif from piece_jointe p "
            + "left join piece_jointe_retrait r on r.piece_id = p.identifiant where p.etablissement = :etablissement ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotPiecesJointesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void deposer(PieceJointe piece) {
        PieceJointe.Fichier fichier = piece.fichier();
        jdbc.update("insert into piece_jointe (identifiant, etablissement, usager_id, categorie_valeur_id, titre, "
                        + "nom_du_fichier, format, taille, empreinte, deposee_par, deposee_le, verdict_analyse, "
                        + "detail_analyse) values (:piece, :etablissement, :usager, :categorie, :titre, :nom, :format, "
                        + ":taille, :empreinte, :par, :le, :verdict, :detail)",
                communs(piece).addValue("categorie", piece.description().categorie().valeur())
                        .addValue("titre", piece.description().titre()).addValue("nom", fichier.nom())
                        .addValue("format", fichier.format().name()).addValue("taille", fichier.taille())
                        .addValue("empreinte", fichier.empreinte()).addValue("par", piece.depot().par())
                        .addValue("le", utc(piece.depot().le().toEpochMilli()))
                        .addValue("verdict", piece.depot().analyse().etat().name())
                        .addValue("detail", piece.depot().analyse().detail()));
    }

    @Override
    @Transactional
    public void retirer(PieceJointe retiree) {
        PieceJointe.Retrait retrait = retiree.retrait().orElseThrow();
        jdbc.update("insert into piece_jointe_retrait (piece_id, etablissement, usager_id, retiree_par, retiree_le, "
                        + "motif) values (:piece, :etablissement, :usager, :par, :le, :motif)",
                communs(retiree).addValue("par", retrait.par()).addValue("le", utc(retrait.le().toEpochMilli()))
                        .addValue("motif", retrait.motif()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PieceJointe> piece(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(LECTURE + "and p.identifiant = :piece", new MapSqlParameterSource("piece", identifiant)
                .addValue("etablissement", contexte.etablissement().code()), this::lire)
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PieceJointe> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return jdbc.query(LECTURE + "and p.usager_id = :usager order by p.deposee_le desc, p.identifiant",
                new MapSqlParameterSource("usager", usager.valeur())
                        .addValue("etablissement", contexte.etablissement().code()), this::lire);
    }

    private static MapSqlParameterSource communs(PieceJointe piece) {
        return new MapSqlParameterSource("piece", piece.identifiant())
                .addValue("etablissement", piece.etablissement().code()).addValue("usager", piece.usager().valeur());
    }

    private static LocalDateTime utc(long millisecondes) {
        return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millisecondes), ZoneOffset.UTC);
    }

    private PieceJointe lire(ResultSet ligne, int rang) throws SQLException {
        String retireePar = ligne.getString("retiree_par");
        Optional<PieceJointe.Retrait> retrait = retireePar == null ? Optional.empty()
                : Optional.of(new PieceJointe.Retrait(retireePar,
                        ligne.getObject("retiree_le", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        ligne.getString("motif")));
        return new PieceJointe(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                new PieceJointe.Description(new IdentifiantValeur(dialecte.lireUuid(ligne, "categorie_valeur_id")),
                        ligne.getString("titre")),
                new PieceJointe.Fichier(ligne.getString("nom_du_fichier"),
                        FormatDeFichier.valueOf(ligne.getString("format")), ligne.getLong("taille"),
                        ligne.getString("empreinte")),
                new PieceJointe.Depot(ligne.getString("deposee_par"),
                        ligne.getObject("deposee_le", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        new Analyse(EtatDAnalyse.valueOf(ligne.getString("verdict_analyse")),
                                ligne.getString("detail_analyse"))),
                retrait);
    }
}
