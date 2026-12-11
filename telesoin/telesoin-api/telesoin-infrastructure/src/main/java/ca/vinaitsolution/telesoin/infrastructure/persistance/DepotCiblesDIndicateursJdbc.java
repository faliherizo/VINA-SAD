package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.CibleDIndicateur;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.rapport.IndicateurCible;
import ca.vinaitsolution.telesoin.domain.rapport.NiveauDeRegroupement;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDeCible;
import ca.vinaitsolution.telesoin.domain.rapport.StatistiqueCiblee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des cibles d'indicateurs (addenda 1, Q33; Liquibase 216; ADR-0175). Une version s'insère et ne se
 * réécrit jamais : la base, sur PostgreSQL, refuse toute mise à jour ou suppression hors destruction de fin de contrat.
 */
@Repository
public class DepotCiblesDIndicateursJdbc implements DepotCiblesDIndicateurs {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotCiblesDIndicateursJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void declarer(CibleDIndicateur cible) {
        jdbc.update("insert into cible_indicateur (identifiant, etablissement, indicateur, statistique, niveau, "
                + "valeur_referentiel_id, valeur, valide_du, valide_au, source, declaree_par, declaree_le) values "
                + "(:identifiant, :etablissement, :indicateur, :statistique, :niveau, :regroupement, :valeur, :du, "
                + ":au, :source, :par, :le)",
                new MapSqlParameterSource("identifiant", cible.identifiant())
                        .addValue("etablissement", cible.etablissement().code())
                        .addValue("indicateur", cible.indicateur().name())
                        .addValue("statistique", cible.statistique().name())
                        .addValue("niveau", cible.portee().niveau().name())
                        .addValue("regroupement", dialecte.versBase(cible.portee().valeurEventuelle().map(IdentifiantValeur::valeur)
                                .orElse(null)), dialecte.typeUuid())
                        .addValue("valeur", cible.valeur(), Types.NUMERIC)
                        .addValue("du", cible.validite().du())
                        .addValue("au", cible.validite().au(), Types.DATE)
                        .addValue("source", cible.source(), Types.VARCHAR)
                        .addValue("par", cible.declaration().par())
                        .addValue("le", InstantsEnBase.versBase(cible.declaration().le())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CibleDIndicateur> versions(ContexteAutorisation contexte) {
        return jdbc.query("select identifiant, indicateur, statistique, niveau, valeur_referentiel_id, valeur, "
                + "valide_du, valide_au, source, declaree_par, declaree_le from cible_indicateur "
                + "where etablissement = :etablissement order by declaree_le, identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code()),
                lecture(contexte.etablissement()));
    }

    private RowMapper<CibleDIndicateur> lecture(IdentifiantEtablissement etablissement) {
        return (ligne, rang) -> new CibleDIndicateur(dialecte.lireUuid(ligne, "identifiant"), etablissement,
                IndicateurCible.valueOf(ligne.getString("indicateur")),
                StatistiqueCiblee.valueOf(ligne.getString("statistique")),
                new PorteeDeCible(NiveauDeRegroupement.valueOf(ligne.getString("niveau")),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "valeur_referentiel_id"))
                                .map(IdentifiantValeur::new).orElse(null)),
                ligne.getBigDecimal("valeur"),
                new CibleDIndicateur.Validite(ligne.getObject("valide_du", LocalDate.class),
                        ligne.getObject("valide_au", LocalDate.class)),
                ligne.getString("source"),
                new CibleDIndicateur.Declaration(ligne.getString("declaree_par"),
                        InstantsEnBase.lire(ligne, "declaree_le")));
    }
}
