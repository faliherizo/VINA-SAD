package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.CiblageDuTypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.DepotCiblagesDesTypesDePlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des ciblages des types de plan (critère 4.9, Liquibase 099), en ajout seul — la base le
 * garantit par déclencheur sous PostgreSQL. Cibler un type ajoute une définition; la plus récente de chaque
 * type fait foi. Les codes s'enregistrent une ligne par dimension et par code, sous le nom de dimension de
 * {@link Applicabilite#dimensions()}.
 */
@Repository
public class DepotCiblagesDesTypesDePlanJdbc implements DepotCiblagesDesTypesDePlan {

    private static final String EN_VIGUEUR = "select c.* from type_de_plan_ciblage c where c.etablissement = "
            + ":etablissement and not exists (select 1 from type_de_plan_ciblage plus_recent "
            + "where plus_recent.etablissement = c.etablissement and plus_recent.type_valeur_id = c.type_valeur_id "
            + "and plus_recent.defini_a > c.defini_a) order by c.defini_a";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotCiblagesDesTypesDePlanJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void definir(CiblageDuTypeDePlan ciblage) {
        UUID identifiant = UUID.randomUUID();
        // Seul un ciblage défini par l'établissement s'enregistre : le ciblage universel n'a pas de signature.
        SignatureDeVersion signature = ciblage.definition().orElseThrow();
        jdbc.update("insert into type_de_plan_ciblage (identifiant, etablissement, type_valeur_id, defini_par, "
                        + "defini_a) values (:identifiant, :etablissement, :type, :par, :le)",
                new MapSqlParameterSource("identifiant", identifiant)
                        .addValue("etablissement", ciblage.etablissement().code())
                        .addValue("type", ciblage.type().valeur())
                        .addValue("par", signature.par())
                        .addValue("le", InstantsEnBase.versBase(signature.le())));
        ciblage.applicabilite().dimensions().forEach((dimension, codes) -> codes.forEach(code ->
                jdbc.update("insert into type_de_plan_ciblage_code (ciblage_id, etablissement, dimension, code) "
                                + "values (:ciblage, :etablissement, :dimension, :code)",
                        new MapSqlParameterSource("ciblage", identifiant)
                                .addValue("etablissement", ciblage.etablissement().code())
                                .addValue("dimension", dimension)
                                .addValue("code", code))));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CiblageDuTypeDePlan> enVigueur(IdentifiantEtablissement etablissement) {
        Map<UUID, LigneDeCiblage> lignes = new LinkedHashMap<>();
        jdbc.query(EN_VIGUEUR, new MapSqlParameterSource("etablissement", etablissement.code()), ligne -> {
            lignes.put(dialecte.lireUuid(ligne, "identifiant"), new LigneDeCiblage(
                    new IdentifiantValeur(dialecte.lireUuid(ligne, "type_valeur_id")),
                    new SignatureDeVersion(ligne.getString("defini_par"), InstantsEnBase.lire(ligne, "defini_a"))));
        });
        Map<UUID, Map<String, Set<String>>> codes = new HashMap<>();
        if (!lignes.isEmpty()) {
            jdbc.query("select ciblage_id, dimension, code from type_de_plan_ciblage_code "
                            + "where ciblage_id in (:ciblages)",
                    new MapSqlParameterSource("ciblages", lignes.keySet()), ligne -> {
                        codes.computeIfAbsent(dialecte.lireUuid(ligne, "ciblage_id"), cle -> new HashMap<>())
                                .computeIfAbsent(ligne.getString("dimension"), cle -> new HashSet<>())
                                .add(ligne.getString("code"));
                    });
        }
        List<CiblageDuTypeDePlan> ciblages = new ArrayList<>();
        lignes.forEach((identifiant, ligne) -> ciblages.add(new CiblageDuTypeDePlan(etablissement, ligne.type(),
                applicabilite(codes.getOrDefault(identifiant, Map.of())), Optional.of(ligne.signature()))));
        return ciblages;
    }

    private static Applicabilite applicabilite(Map<String, Set<String>> codes) {
        return new Applicabilite(codes.get("professions"), codes.get("roles"), codes.get("services"),
                codes.get("programmes"), codes.get("territoires"), codes.get("contextes"));
    }

    private record LigneDeCiblage(IdentifiantValeur type, SignatureDeVersion signature) {
    }
}
