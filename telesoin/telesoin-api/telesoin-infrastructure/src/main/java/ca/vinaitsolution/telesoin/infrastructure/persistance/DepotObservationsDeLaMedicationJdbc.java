package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.AddendumDeCorrection;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC du suivi infirmier de la médication (addenda 1, Q40; Liquibase 218; ADR-0176). Une observation
 * s'insère et ne se réécrit jamais; son index unique garantit qu'une observation ne se corrige qu'une fois.
 */
@Repository
public class DepotObservationsDeLaMedicationJdbc implements DepotObservationsDeLaMedication {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotObservationsDeLaMedicationJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void consigner(ObservationDeLaMedication observation) {
        ObservationDeLaMedication.Constat constat = observation.constat();
        Optional<AddendumDeCorrection> addendum = observation.addendum();
        MapSqlParameterSource parametres = new MapSqlParameterSource("identifiant", observation.identifiant())
                .addValue("etablissement", observation.sujet().etablissement().code())
                .addValue("usager", observation.sujet().usager().valeur())
                .addValue("medicament", dialecte.versBase(observation.sujet().medicament().orElse(null)), dialecte.typeUuid())
                .addValue("observeeA", LocalDateTime.ofInstant(constat.observeeA(), ZoneOffset.UTC))
                .addValue("adhesion", constat.adhesion().valeur())
                .addValue("effets", constat.effetsSecondaires().orElse(null), Types.VARCHAR)
                .addValue("reaction", constat.reaction().orElse(null), Types.VARCHAR)
                .addValue("intervention", constat.intervention().orElse(null), Types.VARCHAR)
                .addValue("allergie", dialecte.versBase(observation.suites().allergie().orElse(null)), dialecte.typeUuid())
                .addValue("tache", dialecte.versBase(observation.suites().tache().orElse(null)), dialecte.typeUuid())
                .addValue("corrige", dialecte.versBase(addendum.map(AddendumDeCorrection::corrige).orElse(null)), dialecte.typeUuid())
                .addValue("motifCorrection", addendum.map(AddendumDeCorrection::motif).orElse(null), Types.VARCHAR)
                .addValue("par", observation.consignation().par())
                .addValue("le", LocalDateTime.ofInstant(observation.consignation().le(), ZoneOffset.UTC));
        try {
            jdbc.update("insert into observation_de_la_medication (identifiant, etablissement, usager_id, "
                    + "medicament_id, observee_a, adhesion_valeur_id, effets_secondaires, reaction, intervention, "
                    + "allergie_id, tache_id, corrige_id, motif_correction, consignee_par, consignee_le) values "
                    + "(:identifiant, :etablissement, :usager, :medicament, :observeeA, :adhesion, :effets, :reaction, "
                    + ":intervention, :allergie, :tache, :corrige, :motifCorrection, :par, :le)", parametres);
        } catch (DuplicateKeyException dejaCorrige) {
            throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-deja-corrige",
                    "Ce suivi est déjà corrigé : corrigez l'addendum le plus récent.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ObservationDeLaMedication> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return jdbc.query("select identifiant, usager_id, medicament_id, observee_a, adhesion_valeur_id, "
                + "effets_secondaires, reaction, intervention, allergie_id, tache_id, corrige_id, motif_correction, "
                + "consignee_par, consignee_le from observation_de_la_medication where etablissement = :etablissement "
                + "and usager_id = :usager order by consignee_le, identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("usager", usager.valeur()), lecture(contexte.etablissement()));
    }

    private RowMapper<ObservationDeLaMedication> lecture(IdentifiantEtablissement etablissement) {
        return (ligne, rang) -> {
            Optional<UUID> corrige = Optional.ofNullable(dialecte.lireUuid(ligne, "corrige_id"));
            String motif = ligne.getString("motif_correction");
            return new ObservationDeLaMedication(dialecte.lireUuid(ligne, "identifiant"),
                    new ObservationDeLaMedication.Sujet(new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                            etablissement, Optional.ofNullable(dialecte.lireUuid(ligne, "medicament_id"))),
                    new ObservationDeLaMedication.Constat(
                            ligne.getObject("observee_a", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                            new IdentifiantValeur(dialecte.lireUuid(ligne, "adhesion_valeur_id")),
                            Optional.ofNullable(ligne.getString("effets_secondaires")),
                            Optional.ofNullable(ligne.getString("reaction")),
                            Optional.ofNullable(ligne.getString("intervention"))),
                    new ObservationDeLaMedication.Suites(Optional.ofNullable(dialecte.lireUuid(ligne, "allergie_id")),
                            Optional.ofNullable(dialecte.lireUuid(ligne, "tache_id"))),
                    new ObservationDeLaMedication.Consignation(ligne.getString("consignee_par"),
                            ligne.getObject("consignee_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)),
                    corrige.map(identifiant -> new AddendumDeCorrection(identifiant, motif)));
        };
    }
}
