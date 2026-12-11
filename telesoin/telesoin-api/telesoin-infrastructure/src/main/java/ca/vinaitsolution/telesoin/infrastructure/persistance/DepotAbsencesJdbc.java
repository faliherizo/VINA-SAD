package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Absence;
import ca.vinaitsolution.telesoin.domain.horaire.DepotAbsences;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des absences des intervenants (critère 5.1, Liquibase 080). Une absence s'écrit, puis
 * ne reçoit que son annulation : la base, sur PostgreSQL, refuse toute autre écriture.
 */
@Repository
public class DepotAbsencesJdbc implements DepotAbsences {

    private static final String COLONNES = "select identifiant, intervenant, type_valeur_id, debut, fin, motif, "
            + "declaree_par, declaree_a, annulee_par, annulee_a, motif_annulation from absence_intervenant ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotAbsencesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(Absence absence) {
        MapSqlParameterSource valeurs = new MapSqlParameterSource("identifiant", absence.identifiant())
                .addValue("etablissement", absence.etablissement().code());
        DepotExceptionsDHoraireJdbc.annuler(valeurs, absence.annulationEventuelle());
        Long existe = jdbc.queryForObject("select count(*) from absence_intervenant where identifiant = :identifiant "
                + "and etablissement = :etablissement", valeurs, Long.class);
        if (existe != null && existe > 0) {
            if (absence.annulationEventuelle().isPresent()) {
                jdbc.update("update absence_intervenant set annulee_par = :annuleePar, annulee_a = :annuleeA, "
                        + "motif_annulation = :motifAnnulation where identifiant = :identifiant "
                        + "and etablissement = :etablissement and annulee_a is null", valeurs);
            }
            return;
        }
        jdbc.update("insert into absence_intervenant (identifiant, etablissement, intervenant, type_valeur_id, debut, "
                + "fin, motif, declaree_par, declaree_a, annulee_par, annulee_a, motif_annulation) values (:identifiant, "
                + ":etablissement, :intervenant, :type, :debut, :fin, :motif, :declareePar, :declareeA, :annuleePar, "
                + ":annuleeA, :motifAnnulation)", valeurs.addValue("intervenant", absence.intervenant())
                .addValue("type", absence.type().valeur())
                .addValue("debut", InstantsEnBase.versBase(absence.periode().debut()))
                .addValue("fin", InstantsEnBase.versBase(absence.periode().fin()))
                .addValue("motif", absence.motif()).addValue("declareePar", absence.declareePar())
                .addValue("declareeA", InstantsEnBase.versBase(absence.declareeA())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Absence> absence(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and identifiant = :identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("identifiant", identifiant), lecture(contexte)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Absence> sur(ContexteAutorisation contexte, Collection<String> intervenants, Intervalle periode) {
        if (intervenants.isEmpty()) {
            return List.of();
        }
        return jdbc.query(COLONNES + "where etablissement = :etablissement and intervenant in (:intervenants) "
                + "and debut < :fin and fin > :debut order by debut, identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("intervenants", intervenants)
                        .addValue("debut", InstantsEnBase.versBase(periode.debut()))
                        .addValue("fin", InstantsEnBase.versBase(periode.fin())), lecture(contexte));
    }

    private RowMapper<Absence> lecture(ContexteAutorisation contexte) {
        return (ligne, rang) -> new Absence(dialecte.lireUuid(ligne, "identifiant"), contexte.etablissement(),
                ligne.getString("intervenant"), new IdentifiantValeur(dialecte.lireUuid(ligne, "type_valeur_id")),
                new Intervalle(InstantsEnBase.lire(ligne, "debut"), InstantsEnBase.lire(ligne, "fin")),
                ligne.getString("motif"), ligne.getString("declaree_par"), InstantsEnBase.lire(ligne, "declaree_a"),
                DepotExceptionsDHoraireJdbc.annulation(ligne));
    }
}
