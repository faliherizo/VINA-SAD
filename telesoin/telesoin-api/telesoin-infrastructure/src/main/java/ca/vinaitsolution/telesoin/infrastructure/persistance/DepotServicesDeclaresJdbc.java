package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Decision;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Prestation;
import ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares.Rattachement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Services déclarés par les partenaires et décisions (critère 8.5; ADR-0081, Liquibase 122), en ajout seul. */
@Repository
public class DepotServicesDeclaresJdbc implements DepotServicesDeclares {

    private static final String SELECTION = "select s.identifiant, s.etablissement, s.mandat_id, s.partenaire_id, "
            + "s.usager_id, s.rendu, s.duree_minutes, s.description, s.declare_par, s.declare_le, d.reconnu, d.motif, "
            + "d.decide_par, d.decide_le from service_declare_partenaire s left join decision_service_declare d "
            + "on d.service_id = s.identifiant where s.etablissement = :etab ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotServicesDeclaresJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void declarer(ServiceDeclareParLePartenaire service) {
        Prestation prestation = service.prestation();
        jdbc.update("insert into service_declare_partenaire (identifiant, etablissement, mandat_id, partenaire_id, "
                        + "usager_id, rendu, duree_minutes, description, declare_par, declare_le) values (:id, :etab, "
                        + ":mandat, :partenaire, :usager, :rendu, :duree, :description, :par, :le)",
                new MapSqlParameterSource("id", service.identifiant()).addValue("etab", service.etablissement().code())
                        .addValue("mandat", service.mandat()).addValue("partenaire", service.partenaire())
                        .addValue("usager", service.usager().valeur()).addValue("rendu", prestation.rendu())
                        .addValue("duree", prestation.dureeEnMinutes())
                        .addValue("description", prestation.description()).addValue("par", service.declarePar())
                        .addValue("le", utc(service.declareLe())));
    }

    @Override
    @Transactional
    public void decider(ServiceDeclareParLePartenaire decide) {
        Decision decision = decide.decision().orElseThrow();
        jdbc.update("insert into decision_service_declare (service_id, etablissement, usager_id, reconnu, motif, "
                        + "decide_par, decide_le) values (:id, :etab, :usager, :reconnu, :motif, :par, :le)",
                new MapSqlParameterSource("id", decide.identifiant()).addValue("etab", decide.etablissement().code())
                        .addValue("usager", decide.usager().valeur()).addValue("reconnu", decision.reconnu())
                        .addValue("motif", decision.motif()).addValue("par", decision.par())
                        .addValue("le", utc(decision.le())));
    }

    /** ADR-0135, Liquibase 182 : une fois par service reconnu, et un service rendu ne porte qu'une déclaration. */
    @Override
    @Transactional
    public void rattacher(ServiceDeclareParLePartenaire reconnu, Rattachement rattachement) {
        jdbc.update("insert into service_declare_rattache (service_id, etablissement, usager_id, occurrence_id, "
                        + "service_rendu_id, rattache_le) values (:id, :etab, :usager, :occurrence, :serviceRendu, :le)",
                new MapSqlParameterSource("id", reconnu.identifiant()).addValue("etab", reconnu.etablissement().code())
                        .addValue("usager", reconnu.usager().valeur())
                        .addValue("occurrence", rattachement.occurrence())
                        .addValue("serviceRendu", rattachement.serviceRendu())
                        .addValue("le", utc(reconnu.decision().orElseThrow().le())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceDeclareParLePartenaire> service(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(SELECTION + "and s.identifiant = :id", new MapSqlParameterSource("etab",
                contexte.etablissement().code()).addValue("id", identifiant), this::lire)
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceDeclareParLePartenaire> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats) {
        if (mandats.isEmpty()) {
            return List.of();
        }
        return jdbc.query(SELECTION + "and s.mandat_id in (:mandats) order by s.declare_le desc, s.identifiant",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("mandats", mandats),
                this::lire);
    }

    private ServiceDeclareParLePartenaire lire(ResultSet ligne, int rang) throws SQLException {
        String decidePar = ligne.getString("decide_par");
        Optional<Decision> decision = decidePar == null ? Optional.empty()
                : Optional.of(new Decision(ligne.getBoolean("reconnu"), ligne.getString("motif"), decidePar,
                instant(ligne, "decide_le")));
        return new ServiceDeclareParLePartenaire(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                dialecte.lireUuid(ligne, "mandat_id"), dialecte.lireUuid(ligne, "partenaire_id"),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                new Prestation(ligne.getObject("rendu", LocalDate.class), ligne.getInt("duree_minutes"),
                        ligne.getString("description")),
                ligne.getString("declare_par"), instant(ligne, "declare_le"), decision);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
