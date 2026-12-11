package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.AddendumDeCorrection;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des administrations de médicaments consignées (addenda 1, Q40; Liquibase 218; ADR-0176). Une
 * administration s'insère et ne se réécrit jamais : sur PostgreSQL, la base refuse toute mise à jour ou suppression
 * hors destruction sur instruction, et ses index uniques garantissent qu'une prise prévue ne se documente qu'une fois
 * et qu'une administration ne se corrige qu'une fois — deux consignations concurrentes ne peuvent y prétendre toutes
 * deux.
 */
@Repository
public class DepotAdministrationsDeMedicamentJdbc implements DepotAdministrationsDeMedicament {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotAdministrationsDeMedicamentJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void consigner(AdministrationDeMedicament administration) {
        AdministrationDeMedicament.Geste geste = administration.geste();
        Optional<AddendumDeCorrection> addendum = administration.addendum();
        MapSqlParameterSource parametres = new MapSqlParameterSource("identifiant", administration.identifiant())
                .addValue("etablissement", administration.visee().etablissement().code())
                .addValue("usager", administration.visee().usager().valeur())
                .addValue("medicament", administration.visee().medicament())
                .addValue("issue", geste.issue().name())
                .addValue("prevueA", horodatage(geste.prevueA()), Types.TIMESTAMP)
                .addValue("administreeA", horodatage(geste.administreeA()), Types.TIMESTAMP)
                .addValue("dose", geste.dose().orElse(null), Types.VARCHAR)
                .addValue("voie", geste.voie().valeur())
                .addValue("motif", geste.motif().orElse(null), Types.VARCHAR)
                .addValue("realise", dialecte.versBase(administration.realise().orElse(null)), dialecte.typeUuid())
                .addValue("corrige", dialecte.versBase(addendum.map(AddendumDeCorrection::corrige).orElse(null)), dialecte.typeUuid())
                .addValue("motifCorrection", addendum.map(AddendumDeCorrection::motif).orElse(null), Types.VARCHAR)
                .addValue("par", administration.consignation().par())
                .addValue("le", LocalDateTime.ofInstant(administration.consignation().le(), ZoneOffset.UTC));
        try {
            jdbc.update("insert into administration_de_medicament (identifiant, etablissement, usager_id, "
                    + "medicament_id, issue, prevue_a, administree_a, dose, voie_valeur_id, motif, realise_id, "
                    + "corrige_id, motif_correction, consignee_par, consignee_le) values (:identifiant, :etablissement, "
                    + ":usager, :medicament, :issue, :prevueA, :administreeA, :dose, :voie, :motif, :realise, "
                    + ":corrige, :motifCorrection, :par, :le)", parametres);
        } catch (DuplicateKeyException dejaLiee) {
            throw new RegleMetierViolee("refus.domaine.sante.administration-deja-liee",
                    "Cette prise est déjà documentée, ou cette administration déjà corrigée : relisez le dossier.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdministrationDeMedicament> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return jdbc.query("select identifiant, usager_id, medicament_id, issue, prevue_a, administree_a, dose, "
                + "voie_valeur_id, motif, realise_id, corrige_id, motif_correction, consignee_par, consignee_le "
                + "from administration_de_medicament where etablissement = :etablissement and usager_id = :usager "
                + "order by consignee_le, identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("usager", usager.valeur()), lecture(contexte.etablissement()));
    }

    private RowMapper<AdministrationDeMedicament> lecture(IdentifiantEtablissement etablissement) {
        return (ligne, rang) -> {
            Optional<UUID> corrige = Optional.ofNullable(dialecte.lireUuid(ligne, "corrige_id"));
            String motifDeCorrection = ligne.getString("motif_correction");
            return new AdministrationDeMedicament(dialecte.lireUuid(ligne, "identifiant"),
                    new AdministrationDeMedicament.Visee(new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                            etablissement, dialecte.lireUuid(ligne, "medicament_id")),
                    new AdministrationDeMedicament.Geste(IssueDAdministration.valueOf(ligne.getString("issue")),
                            instant(ligne, "prevue_a"), instant(ligne, "administree_a"),
                            Optional.ofNullable(ligne.getString("dose")),
                            new IdentifiantValeur(dialecte.lireUuid(ligne, "voie_valeur_id")),
                            Optional.ofNullable(ligne.getString("motif"))),
                    new AdministrationDeMedicament.Consignation(ligne.getString("consignee_par"),
                            ligne.getObject("consignee_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)),
                    Optional.ofNullable(dialecte.lireUuid(ligne, "realise_id")),
                    corrige.map(identifiant -> new AddendumDeCorrection(identifiant, motifDeCorrection)));
        };
    }

    private static LocalDateTime horodatage(Optional<Instant> instant) {
        return instant.map(present -> LocalDateTime.ofInstant(present, ZoneOffset.UTC)).orElse(null);
    }

    private static Optional<Instant> instant(ResultSet ligne, String colonne) throws SQLException {
        return Optional.ofNullable(ligne.getObject(colonne, LocalDateTime.class))
                .map(lue -> lue.toInstant(ZoneOffset.UTC));
    }
}
