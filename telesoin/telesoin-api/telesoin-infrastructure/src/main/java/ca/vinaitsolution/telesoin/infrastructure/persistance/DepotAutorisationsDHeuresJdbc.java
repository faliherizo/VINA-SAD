package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AutorisationDHeures;
import ca.vinaitsolution.telesoin.domain.usager.DepotAutorisationsDHeures;
import ca.vinaitsolution.telesoin.domain.usager.Periodicite;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des heures autorisées en allocation directe (addenda 1, Q27; Liquibase 214; ADR-0174). Une
 * autorisation s'insère et ne se réécrit jamais : sur PostgreSQL, la base refuse toute mise à jour ou suppression hors
 * destruction sur instruction, et son index unique garantit qu'une autorisation ne se remplace qu'une fois — deux
 * décisions concurrentes ne peuvent prétendre la suivre toutes deux.
 */
@Repository
public class DepotAutorisationsDHeuresJdbc implements DepotAutorisationsDHeures {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotAutorisationsDHeuresJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void autoriser(AutorisationDHeures autorisation) {
        AutorisationDHeures.Termes termes = autorisation.termes();
        AutorisationDHeures.Decision decision = autorisation.decision();
        MapSqlParameterSource parametres = new MapSqlParameterSource("identifiant", autorisation.identifiant())
                .addValue("etablissement", autorisation.etablissement().code())
                .addValue("usager", autorisation.usager().valeur())
                .addValue("heures", termes.heures().heures())
                .addValue("periodicite", termes.heures().periodicite().name())
                .addValue("service", termes.visee().service().valeur())
                .addValue("besoins", termes.visee().besoins().orElse(null), Types.VARCHAR)
                .addValue("du", termes.validite().du())
                .addValue("au", termes.validite().au().orElse(null), Types.DATE)
                .addValue("decideeLe", decision.renduLe())
                .addValue("reference", decision.reference().orElse(null), Types.VARCHAR)
                .addValue("remplace", dialecte.versBase(autorisation.remplace().orElse(null)), dialecte.typeUuid())
                .addValue("par", decision.par())
                .addValue("le", LocalDateTime.ofInstant(decision.le(), ZoneOffset.UTC));
        try {
            jdbc.update("insert into heures_autorisees (identifiant, etablissement, usager_id, heures, periodicite, "
                    + "service_valeur_id, besoins, valide_du, valide_au, decidee_le, reference_decision, remplace_id, "
                    + "inscrite_par, inscrite_le) values (:identifiant, :etablissement, :usager, :heures, :periodicite, "
                    + ":service, :besoins, :du, :au, :decideeLe, :reference, :remplace, :par, :le)", parametres);
        } catch (DuplicateKeyException dejaRemplacee) {
            throw new RegleMetierViolee("refus.domaine.usager.autorisation-d-heures-deja-remplacee",
                    "Cette autorisation est déjà remplacée : remplacez la plus récente.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AutorisationDHeures> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return jdbc.query("select identifiant, usager_id, heures, periodicite, service_valeur_id, besoins, valide_du, "
                + "valide_au, decidee_le, reference_decision, remplace_id, inscrite_par, inscrite_le "
                + "from heures_autorisees where etablissement = :etablissement and usager_id = :usager "
                + "order by valide_du, inscrite_le, identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("usager", usager.valeur()), lecture(contexte.etablissement()));
    }

    private RowMapper<AutorisationDHeures> lecture(IdentifiantEtablissement etablissement) {
        return (ligne, rang) -> new AutorisationDHeures(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")), etablissement,
                new AutorisationDHeures.Termes(
                        new AutorisationDHeures.HeuresParPeriode(ligne.getBigDecimal("heures"),
                                Periodicite.valueOf(ligne.getString("periodicite"))),
                        new AutorisationDHeures.Validite(ligne.getObject("valide_du", LocalDate.class),
                                Optional.ofNullable(ligne.getObject("valide_au", LocalDate.class))),
                        new AutorisationDHeures.Visee(new IdentifiantValeur(
                                dialecte.lireUuid(ligne, "service_valeur_id")),
                                Optional.ofNullable(ligne.getString("besoins")))),
                new AutorisationDHeures.Decision(ligne.getObject("decidee_le", LocalDate.class),
                        Optional.ofNullable(ligne.getString("reference_decision")), ligne.getString("inscrite_par"),
                        ligne.getObject("inscrite_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)),
                Optional.ofNullable(dialecte.lireUuid(ligne, "remplace_id")));
    }
}
