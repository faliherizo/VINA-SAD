package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.RepertoireRsipaDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.UsagerApparie;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC du répertoire des usagers qu'un fichier du RSIPA désigne (addenda 1, Q13; ADR-0177) : par le NAM du
 * registre, ou par l'identifiant source de la fiche dont le système (référentiel {@code systeme-source}) porte ce code
 * ou ce code externe — comme la transmission à I-CLSC retrouve le sien (ADR-0170). Aucune recherche par nom.
 */
@Repository
public class RepertoireRsipaDesUsagersJdbc implements RepertoireRsipaDesUsagers {

    /** Les valeurs cherchées par paquets : un fichier en porte jusqu'à cinq mille. */
    private static final int PAQUET = 1_000;

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public RepertoireRsipaDesUsagersJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<NumeroAssuranceMaladie, UsagerApparie> parNams(ContexteAutorisation contexte,
                                                             Collection<NumeroAssuranceMaladie> nams) {
        Map<NumeroAssuranceMaladie, UsagerApparie> trouves = new HashMap<>();
        for (List<String> paquet : paquets(nams.stream().map(NumeroAssuranceMaladie::valeur).toList())) {
            jdbc.query("select identifiant, nam, nom, prenom, date_naissance from usager "
                    + "where etablissement = :etablissement and nam in (:nams)",
                    new MapSqlParameterSource("etablissement", contexte.etablissement().code()).addValue("nams", paquet),
                    ligne -> {
                        trouves.put(new NumeroAssuranceMaladie(ligne.getString("nam")), usager(ligne));
                    });
        }
        return trouves;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<UsagerApparie>> parIdentifiantsSources(ContexteAutorisation contexte, String systemeSource,
                                                                  Collection<String> identifiants) {
        Map<String, List<UsagerApparie>> trouves = new HashMap<>();
        for (List<String> paquet : paquets(identifiants)) {
            jdbc.query("select i.valeur, u.identifiant, u.nom, u.prenom, u.date_naissance "
                    + "from fiche_usager_identifiant_source i "
                    + "join valeur_referentiel v on v.id = i.systeme_valeur_id "
                    + "join usager u on u.identifiant = i.usager_id and u.etablissement = i.etablissement "
                    + "where i.etablissement = :etablissement and v.type_cle = 'systeme-source' "
                    + "and (upper(v.code) = :systeme or upper(v.code_externe) = :systeme) and i.valeur in (:valeurs) "
                    + "order by i.valeur, u.nom, u.prenom, u.identifiant",
                    new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                            .addValue("systeme", systemeSource).addValue("valeurs", paquet),
                    ligne -> {
                        trouves.computeIfAbsent(ligne.getString("valeur"), valeur -> new ArrayList<>())
                                .add(usager(ligne));
                    });
        }
        return trouves;
    }

    private static List<List<String>> paquets(Collection<String> valeurs) {
        List<String> distinctes = new ArrayList<>(new HashSet<>(valeurs));
        List<List<String>> paquets = new ArrayList<>();
        for (int debut = 0; debut < distinctes.size(); debut += PAQUET) {
            paquets.add(distinctes.subList(debut, Math.min(debut + PAQUET, distinctes.size())));
        }
        return paquets;
    }

    private UsagerApparie usager(ResultSet ligne) throws SQLException {
        return new UsagerApparie(new IdentifiantUsager(dialecte.lireUuid(ligne, "identifiant")),
                ligne.getString("nom"), ligne.getString("prenom"), ligne.getObject("date_naissance", LocalDate.class));
    }
}
