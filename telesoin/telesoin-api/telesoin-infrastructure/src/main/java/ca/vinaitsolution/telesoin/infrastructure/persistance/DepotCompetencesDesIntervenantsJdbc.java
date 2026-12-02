package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.DepotCompetencesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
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
 * Adaptateur JDBC des compétences reconnues aux intervenants (critère 5.3, Liquibase 086), avec leur date de
 * validité (US-582, Liquibase 226). Le retrait efface la ligne, et un renouvellement en réécrit la date : le journal
 * d'utilisation garde qui l'a reconnue, renouvelée ou retirée, et quand.
 */
@Repository
public class DepotCompetencesDesIntervenantsJdbc implements DepotCompetencesDesIntervenants {

    private final NamedParameterJdbcTemplate jdbc;

    public DepotCompetencesDesIntervenantsJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String COLONNES = "intervenant, competence_valeur_id, attribuee_par, attribuee_a, "
            + "valide_jusqu_au";

    @Override
    @Transactional(readOnly = true)
    public List<CompetenceDIntervenant> de(ContexteAutorisation contexte, String intervenant) {
        return jdbc.query("select " + COLONNES + " from competence_intervenant where etablissement = :etablissement "
                + "and intervenant = :intervenant order by attribuee_a, competence_valeur_id",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("intervenant", intervenant), (ligne, rang) -> lue(contexte, ligne));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<CompetenceDIntervenant>> reconnuesDeChacun(ContexteAutorisation contexte,
                                                                      Collection<String> intervenants) {
        Map<String, List<CompetenceDIntervenant>> resultat = new TreeMap<>();
        intervenants.forEach(intervenant -> resultat.put(intervenant, new ArrayList<>()));
        if (intervenants.isEmpty()) {
            return resultat;
        }
        jdbc.query("select " + COLONNES + " from competence_intervenant where etablissement = :etablissement "
                + "and intervenant in (:intervenants) order by attribuee_a, competence_valeur_id",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("intervenants", intervenants),
                ligne -> {
                    resultat.get(ligne.getString("intervenant")).add(lue(contexte, ligne));
                });
        return resultat;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompetenceDIntervenant> echeantAuPlusTard(ContexteAutorisation contexte, LocalDate limite) {
        return jdbc.query("select " + COLONNES + " from competence_intervenant where etablissement = :etablissement "
                + "and valide_jusqu_au is not null and valide_jusqu_au <= :limite order by valide_jusqu_au, "
                + "intervenant", new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("limite", limite), (ligne, rang) -> lue(contexte, ligne));
    }

    private static CompetenceDIntervenant lue(ContexteAutorisation contexte, ResultSet ligne) throws SQLException {
        return new CompetenceDIntervenant(contexte.etablissement(), ligne.getString("intervenant"),
                new IdentifiantValeur(ligne.getObject("competence_valeur_id", UUID.class)),
                ligne.getString("attribuee_par"), InstantsEnBase.lire(ligne, "attribuee_a"),
                Optional.ofNullable(ligne.getObject("valide_jusqu_au", LocalDate.class)));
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
        LocalDate valideJusquau = competence.valideJusquau().orElse(null);
        if (existe != null && existe > 0) {
            // Reconnue de nouveau : seule sa validité change (renouvellement d'un permis, d'une formation).
            jdbc.update("update competence_intervenant set valide_jusqu_au = :valideJusquau where etablissement = "
                    + ":etablissement and intervenant = :intervenant and competence_valeur_id = :competence",
                    valeurs.addValue("valideJusquau", valideJusquau));
            return;
        }
        jdbc.update("insert into competence_intervenant (identifiant, etablissement, intervenant, competence_valeur_id, "
                + "attribuee_par, attribuee_a, valide_jusqu_au) values (:identifiant, :etablissement, :intervenant, "
                + ":competence, :attribueePar, :attribueeA, :valideJusquau)", valeurs
                .addValue("identifiant", UUID.randomUUID())
                .addValue("attribueePar", competence.attribueePar())
                .addValue("attribueeA", InstantsEnBase.versBase(competence.attribueeA()))
                .addValue("valideJusquau", valideJusquau));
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
