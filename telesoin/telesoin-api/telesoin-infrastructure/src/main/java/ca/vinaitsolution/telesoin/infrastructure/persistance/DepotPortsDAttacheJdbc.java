package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des ports d'attache (critère 1.3). Chaque requête est filtrée sur l'établissement
 * du contexte : un intervenant d'un établissement n'est jamais lu depuis un autre.
 */
@Repository
public class DepotPortsDAttacheJdbc implements DepotPortsDAttache {

    private static final RowMapper<PortDAttache> LIGNE = (ligne, rang) -> new PortDAttache(
            new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("intervenant"),
            ligne.getString("code_point_de_service"));

    private final NamedParameterJdbcTemplate jdbc;

    public DepotPortsDAttacheJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(PortDAttache port) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", port.etablissement().code())
                .addValue("intervenant", port.intervenant())
                .addValue("unite", port.codeUnite());
        int modifiees = jdbc.update("update port_d_attache set code_point_de_service = :unite "
                + "where etablissement = :etablissement and intervenant = :intervenant", parametres);
        if (modifiees == 0) {
            jdbc.update("insert into port_d_attache (etablissement, intervenant, code_point_de_service) "
                    + "values (:etablissement, :intervenant, :unite)", parametres);
        }
    }

    @Override
    @Transactional
    public void retirer(ContexteAutorisation contexte, String intervenant) {
        jdbc.update("delete from port_d_attache where etablissement = :etablissement and intervenant = :intervenant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("intervenant", intervenant.trim()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PortDAttache> de(ContexteAutorisation contexte, String intervenant) {
        return jdbc.query("select etablissement, intervenant, code_point_de_service from port_d_attache "
                        + "where etablissement = :etablissement and intervenant = :intervenant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("intervenant", intervenant.trim()), LIGNE).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PortDAttache> tous(ContexteAutorisation contexte) {
        return jdbc.query("select etablissement, intervenant, code_point_de_service from port_d_attache "
                        + "where etablissement = :etablissement order by intervenant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code()), LIGNE);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> intervenantsParUnite(ContexteAutorisation contexte) {
        Map<String, Long> parUnite = new TreeMap<>();
        jdbc.query("select code_point_de_service, count(*) as nombre from port_d_attache "
                        + "where etablissement = :etablissement group by code_point_de_service",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code()),
                ligne -> {
                    parUnite.put(ligne.getString("code_point_de_service"), ligne.getLong("nombre"));
                });
        return parUnite;
    }
}
