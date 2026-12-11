package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.charge.AttributionDeCas;
import ca.vinaitsolution.telesoin.domain.charge.DepotAttributionsDeCas;
import ca.vinaitsolution.telesoin.domain.charge.RoleAupresDeLUsager;
import ca.vinaitsolution.telesoin.domain.charge.Trace;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des attributions de cas (critère 5.10, Liquibase 091). Tout s'insère, rien ne se met à jour :
 * la base, sur PostgreSQL, refuse de réécrire une attribution ou sa fin. Le caractère exclusif du rôle se lit
 * dans l'attribut de la valeur de référentiel, comme le cas d'utilisation le lit.
 */
@Repository
public class DepotAttributionsDeCasJdbc implements DepotAttributionsDeCas {

    private static final String LECTURE = "select a.identifiant, a.usager_id, a.intervenant, a.role_valeur_id, a.debut, "
            + "a.attribuee_par, a.attribuee_a, f.fin, f.motif, f.terminee_par, f.terminee_a, "
            + "(select v.valeur from attribut_referentiel v where v.valeur_id = a.role_valeur_id "
            + "and v.cle = 'exclusif') as exclusif "
            + "from attribution_de_cas a left join fin_attribution_de_cas f on f.attribution_id = a.identifiant "
            + "where a.etablissement = :etablissement ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotAttributionsDeCasJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void attribuer(AttributionDeCas attribution) {
        jdbc.update("insert into attribution_de_cas (identifiant, etablissement, usager_id, intervenant, role_valeur_id, "
                + "debut, attribuee_par, attribuee_a) values (:identifiant, :etablissement, :usager, :intervenant, "
                + ":role, :debut, :par, :le)", cle(attribution).addValue("intervenant", attribution.intervenant())
                .addValue("role", attribution.role().valeur().valeur()).addValue("debut", attribution.debut())
                .addValue("par", attribution.attribuee().par())
                .addValue("le", InstantsEnBase.versBase(attribution.attribuee().le())));
    }

    @Override
    @Transactional
    public void terminer(AttributionDeCas terminee) {
        AttributionDeCas.Fin fin = terminee.fin().orElseThrow();
        jdbc.update("insert into fin_attribution_de_cas (identifiant, attribution_id, etablissement, usager_id, fin, "
                + "motif, terminee_par, terminee_a) values (:ligne, :identifiant, :etablissement, :usager, :fin, :motif, "
                + ":par, :le)", cle(terminee).addValue("ligne", UUID.randomUUID()).addValue("fin", fin.le())
                .addValue("motif", fin.motif()).addValue("par", fin.terminee().par())
                .addValue("le", InstantsEnBase.versBase(fin.terminee().le())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AttributionDeCas> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return lire(contexte, "and a.identifiant = :cle", identifiant).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttributionDeCas> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return lire(contexte, "and a.usager_id = :cle", usager.valeur());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttributionDeCas> activesLe(ContexteAutorisation contexte, LocalDate jour) {
        return lire(contexte, "and a.debut <= :cle and (f.fin is null or f.fin > :cle)", jour);
    }

    private List<AttributionDeCas> lire(ContexteAutorisation contexte, String filtre, Object cle) {
        return jdbc.query(LECTURE + filtre + " order by a.debut, a.attribuee_a, a.identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code()).addValue("cle", cle),
                (ligne, rang) -> attribution(contexte, ligne));
    }

    private AttributionDeCas attribution(ContexteAutorisation contexte, ResultSet ligne) throws SQLException {
        Optional<AttributionDeCas.Fin> fin = ligne.getObject("fin") == null ? Optional.empty()
                : Optional.of(new AttributionDeCas.Fin(ligne.getObject("fin", LocalDate.class), ligne.getString("motif"),
                new Trace(ligne.getString("terminee_par"), InstantsEnBase.lire(ligne, "terminee_a"))));
        return new AttributionDeCas(dialecte.lireUuid(ligne, "identifiant"), contexte.etablissement(),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")), ligne.getString("intervenant"),
                new RoleAupresDeLUsager(new IdentifiantValeur(dialecte.lireUuid(ligne, "role_valeur_id")),
                        Boolean.parseBoolean(ligne.getString("exclusif"))), ligne.getObject("debut", LocalDate.class),
                new Trace(ligne.getString("attribuee_par"), InstantsEnBase.lire(ligne, "attribuee_a")), fin);
    }

    private static MapSqlParameterSource cle(AttributionDeCas attribution) {
        return new MapSqlParameterSource("identifiant", attribution.identifiant())
                .addValue("etablissement", attribution.etablissement().code())
                .addValue("usager", attribution.usager().valeur());
    }
}
