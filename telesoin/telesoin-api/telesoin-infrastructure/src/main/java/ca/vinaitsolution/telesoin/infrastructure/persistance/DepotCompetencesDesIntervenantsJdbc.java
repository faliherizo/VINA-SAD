package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.DepotCompetencesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des compétences reconnues aux intervenants (critère 5.3, Liquibase 086). Le retrait
 * efface la ligne : le journal d'utilisation garde qui l'a reconnue ou retirée, et quand.
 */
@Repository
public class DepotCompetencesDesIntervenantsJdbc implements DepotCompetencesDesIntervenants {

    private final NamedParameterJdbcTemplate jdbc;

    public DepotCompetencesDesIntervenantsJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompetenceDIntervenant> de(ContexteAutorisation contexte, String intervenant) {
        return jdbc.query("select competence_valeur_id, attribuee_par, attribuee_a from competence_intervenant "
                + "where etablissement = :etablissement and intervenant = :intervenant order by attribuee_a, "
                + "competence_valeur_id", new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("intervenant", intervenant), (ligne, rang) -> new CompetenceDIntervenant(
                contexte.etablissement(), intervenant,
                new IdentifiantValeur(ligne.getObject("competence_valeur_id", UUID.class)),
                ligne.getString("attribuee_par"), InstantsEnBase.lire(ligne, "attribuee_a")));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Set<IdentifiantValeur>> deChacun(ContexteAutorisation contexte, Collection<String> intervenants) {
        Map<String, Set<IdentifiantValeur>> resultat = new TreeMap<>();
        intervenants.forEach(intervenant -> resultat.put(intervenant, new HashSet<>()));
        if (intervenants.isEmpty()) {
            return resultat;
        }
        jdbc.query("select intervenant, competence_valeur_id from competence_intervenant where etablissement = "
                + ":etablissement and intervenant in (:intervenants)", new MapSqlParameterSource("etablissement",
                contexte.etablissement().code()).addValue("intervenants", intervenants), ligne -> {
                    resultat.get(ligne.getString("intervenant"))
                            .add(new IdentifiantValeur(ligne.getObject("competence_valeur_id", UUID.class)));
                });
        return resultat;
    }

    @Override
    @Transactional
    public void attribuer(CompetenceDIntervenant competence) {
        MapSqlParameterSource valeurs = new MapSqlParameterSource("etablissement", competence.etablissement().code())
                .addValue("intervenant", competence.intervenant())
                .addValue("competence", competence.competence().valeur());
        Long existe = jdbc.queryForObject("select count(*) from competence_intervenant where etablissement = "
                + ":etablissement and intervenant = :intervenant and competence_valeur_id = :competence", valeurs,
                Long.class);
        if (existe != null && existe > 0) {
            return;
        }
        jdbc.update("insert into competence_intervenant (identifiant, etablissement, intervenant, competence_valeur_id, "
                + "attribuee_par, attribuee_a) values (:identifiant, :etablissement, :intervenant, :competence, "
                + ":attribueePar, :attribueeA)", valeurs.addValue("identifiant", UUID.randomUUID())
                .addValue("attribueePar", competence.attribueePar())
                .addValue("attribueeA", InstantsEnBase.versBase(competence.attribueeA())));
    }

    @Override
    @Transactional
    public boolean retirer(ContexteAutorisation contexte, String intervenant, IdentifiantValeur competence) {
        return jdbc.update("delete from competence_intervenant where etablissement = :etablissement and intervenant = "
                + ":intervenant and competence_valeur_id = :competence", new MapSqlParameterSource("etablissement",
                contexte.etablissement().code()).addValue("intervenant", intervenant)
                .addValue("competence", competence.valeur())) > 0;
    }
}
