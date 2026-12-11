package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des rattachements des usagers (critères 1.3 et 5.10). Les décomptes par territoire
 * et par programme se font en base, par les index de la migration 071 : la charge des territoires se
 * lit sur des milliers d'usagers sans en charger un seul.
 */
@Repository
public class DepotRattachementsDesUsagersJdbc implements DepotRattachementsDesUsagers {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotRattachementsDesUsagersJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(RattachementDeLUsager rattachement) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("usager", rattachement.usager().valeur())
                .addValue("etablissement", rattachement.etablissement().code())
                .addValue("territoire", rattachement.territoire().orElse(null), java.sql.Types.VARCHAR);
        int modifiees = jdbc.update("update rattachement_usager set code_territoire = :territoire "
                + "where usager_id = :usager and etablissement = :etablissement", parametres);
        if (modifiees == 0) {
            jdbc.update("insert into rattachement_usager (usager_id, etablissement, code_territoire) "
                    + "values (:usager, :etablissement, :territoire)", parametres);
        }
        jdbc.update("delete from usager_programme where usager_id = :usager and etablissement = :etablissement",
                parametres);
        for (IdentifiantValeur programme : rattachement.programmes()) {
            jdbc.update("insert into usager_programme (usager_id, etablissement, programme_valeur_id) "
                    + "values (:usager, :etablissement, :programme)",
                    new MapSqlParameterSource(parametres.getValues()).addValue("programme", programme.valeur()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<RattachementDeLUsager> deCes(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers) {
        if (usagers.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("usagers", usagers.stream().map(IdentifiantUsager::valeur).toList());
        Map<UUID, Set<IdentifiantValeur>> programmes = new HashMap<>();
        jdbc.query("select usager_id, programme_valeur_id from usager_programme "
                + "where etablissement = :etablissement and usager_id in (:usagers)", parametres, ligne -> {
                    programmes.computeIfAbsent(dialecte.lireUuid(ligne, "usager_id"), cle -> new HashSet<>())
                            .add(new IdentifiantValeur(dialecte.lireUuid(ligne, "programme_valeur_id")));
                });
        return jdbc.query("select usager_id, code_territoire from rattachement_usager "
                + "where etablissement = :etablissement and usager_id in (:usagers)", parametres, (ligne, rang) -> {
                    UUID usager = dialecte.lireUuid(ligne, "usager_id");
                    return new RattachementDeLUsager(new IdentifiantUsager(usager), contexte.etablissement(),
                            Optional.ofNullable(ligne.getString("code_territoire")),
                            programmes.getOrDefault(usager, Set.of()));
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> usagersParTerritoire(ContexteAutorisation contexte) {
        Map<String, Long> parTerritoire = new TreeMap<>();
        jdbc.query("select code_territoire, count(*) as nombre from rattachement_usager "
                        + "where etablissement = :etablissement and code_territoire is not null group by code_territoire",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code()),
                ligne -> {
                    parTerritoire.put(ligne.getString("code_territoire"), ligne.getLong("nombre"));
                });
        return parTerritoire;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Map<IdentifiantValeur, Long>> usagersParTerritoireEtProgramme(ContexteAutorisation contexte) {
        Map<String, Map<IdentifiantValeur, Long>> repartition = new TreeMap<>();
        jdbc.query("select r.code_territoire, p.programme_valeur_id, count(*) as nombre from usager_programme p "
                        + "join rattachement_usager r on r.usager_id = p.usager_id and r.etablissement = p.etablissement "
                        + "where p.etablissement = :etablissement and r.code_territoire is not null "
                        + "group by r.code_territoire, p.programme_valeur_id",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code()),
                ligne -> {
                    repartition.computeIfAbsent(ligne.getString("code_territoire"), cle -> new HashMap<>())
                            .put(new IdentifiantValeur(dialecte.lireUuid(ligne, "programme_valeur_id")),
                                    ligne.getLong("nombre"));
                });
        return repartition;
    }
}
