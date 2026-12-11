package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.DecisionSurCorrection;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.Justification;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.Signature;
import ca.vinaitsolution.telesoin.domain.servicerendu.Statut;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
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
 * Adaptateur JDBC des services rendus (critères 7.1 à 7.5, Liquibase 089). Tout s'insère, rien ne se met
 * à jour : la base, sur PostgreSQL, refuse de réécrire une version, une tâche ou une décision.
 */
@Repository
public class DepotServicesRendusJdbc implements DepotServicesRendus {

    private static final String ENTETES = "select identifiant, usager_id, equipe_id, occurrence_id, intervention_id "
            + "from service_rendu ";
    private static final String VERSIONS = "select identifiant, service_rendu_id, numero, statut_valeur_id, nature, "
            + "service_valeur_id, debut, fin, duree_minutes, lieu, motif_valeur_id, precision_motif, auteur, signee_a, "
            + "mecanisme, provenance, motif_correction from service_rendu_version "
            + "where etablissement = :etablissement and service_rendu_id in (:services)";

    private final NamedParameterJdbcTemplate jdbc;
    private final PreuvesDeConfirmationJdbc preuves;
    private final DialecteSql dialecte;

    public DepotServicesRendusJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.preuves = new PreuvesDeConfirmationJdbc(jdbc, dialecte);
    }

    @Override
    @Transactional
    public void confirmer(ServiceRendu service) {
        ServiceRendu.Entete entete = service.entete();
        jdbc.update("insert into service_rendu (identifiant, etablissement, usager_id, equipe_id, occurrence_id, "
                + "intervention_id) values (:identifiant, :etablissement, :usager, :equipe, :occurrence, :intervention)",
                cle(service).addValue("identifiant", entete.identifiant()).addValue("equipe", entete.equipe().valeur())
                        .addValue("occurrence", entete.occurrence()).addValue("intervention", entete.intervention()));
        service.versions().forEach(version -> inserer(service, version));
    }

    @Override
    @Transactional
    public void ajouter(ServiceRendu service, VersionDuServiceRendu correction) {
        inserer(service, correction);
    }

    @Override
    @Transactional
    public void ajouter(ServiceRendu service, DecisionSurCorrection decision) {
        jdbc.update("insert into decision_correction_service (identifiant, version_id, etablissement, usager_id, "
                + "approuvee, decidee_par, decidee_a, motif) values (:identifiant, :version, :etablissement, :usager, "
                + ":approuvee, :par, :le, :motif)", cle(service).addValue("identifiant", decision.identifiant())
                .addValue("version", decision.version()).addValue("approuvee", decision.approuvee())
                .addValue("par", decision.par()).addValue("le", InstantsEnBase.versBase(decision.le()))
                .addValue("motif", decision.motif().orElse(null)));
    }

    private void inserer(ServiceRendu service, VersionDuServiceRendu version) {
        ConstatDuService constat = version.constat();
        Optional<Realisation> rendu = constat.realisation();
        Optional<Justification> justification = constat.justification();
        Signature signature = version.signature();
        jdbc.update("insert into service_rendu_version (identifiant, service_rendu_id, etablissement, usager_id, "
                + "numero, statut_valeur_id, nature, service_valeur_id, debut, fin, duree_minutes, lieu, "
                + "motif_valeur_id, precision_motif, auteur, signee_a, mecanisme, provenance, motif_correction) "
                + "values (:identifiant, :service, :etablissement, :usager, :numero, :statut, :nature, :rendu, :debut, "
                + ":fin, :duree, :lieu, :motif, :precision, :auteur, :signeeA, :mecanisme, :provenance, :correction)",
                cle(service).addValue("identifiant", version.identifiant()).addValue("service", service.identifiant())
                        .addValue("numero", version.numero()).addValue("statut", constat.statut().valeur().valeur())
                        .addValue("nature", constat.nature().name()).addValue("rendu", constat.service().valeur())
                        .addValue("debut", rendu.map(r -> InstantsEnBase.versBase(r.periode().debut())).orElse(null))
                        .addValue("fin", rendu.map(r -> InstantsEnBase.versBase(r.periode().fin())).orElse(null))
                        .addValue("duree", rendu.map(r -> (int) r.duree().toMinutes()).orElse(null))
                        .addValue("lieu", rendu.map(Realisation::lieu).orElse(null))
                        .addValue("motif", justification.map(j -> j.motif().valeur()).orElse(null))
                        .addValue("precision", justification.flatMap(Justification::precision).orElse(null))
                        .addValue("auteur", signature.auteur())
                        .addValue("signeeA", InstantsEnBase.versBase(signature.le()))
                        .addValue("mecanisme", signature.mode().name())
                        .addValue("provenance", signature.provenance().orElse(null))
                        .addValue("correction", version.motifDeCorrection().orElse(null)));
        signature.preuve().ifPresent(preuve -> preuves.inserer(cle(service), version.identifiant(), preuve));
        for (IdentifiantValeur tache : rendu.map(Realisation::taches).orElse(Set.of())) {
            jdbc.update("insert into service_rendu_tache (identifiant, version_id, etablissement, usager_id, "
                    + "tache_valeur_id) values (:ligne, :version, :etablissement, :usager, :tache)", cle(service)
                    .addValue("ligne", UUID.randomUUID()).addValue("version", version.identifiant())
                    .addValue("tache", tache.valeur()));
        }
    }

    private static MapSqlParameterSource cle(ServiceRendu service) {
        return new MapSqlParameterSource("etablissement", service.entete().etablissement().code())
                .addValue("usager", service.entete().usager().map(IdentifiantUsager::valeur).orElse(null));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceRendu> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return lire(contexte, "and identifiant = :cle", identifiant).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceRendu> deLOccurrence(ContexteAutorisation contexte, UUID occurrence) {
        return lire(contexte, "and occurrence_id = :cle", occurrence).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, ServiceRendu> desOccurrences(ContexteAutorisation contexte, Collection<UUID> occurrences) {
        Map<UUID, ServiceRendu> parOccurrence = new HashMap<>();
        if (!occurrences.isEmpty()) {
            lire(contexte, "and occurrence_id in (:cle)", occurrences)
                    .forEach(service -> parOccurrence.put(service.entete().occurrence(), service));
        }
        return parOccurrence;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRendu> aCorrectionEnAttente(ContexteAutorisation contexte) {
        return lire(contexte, "and identifiant in (select v.service_rendu_id from service_rendu_version v "
                + "where v.etablissement = :etablissement and v.numero > 1 and not exists (select 1 from "
                + "decision_correction_service d where d.version_id = v.identifiant))", null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRendu> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return lire(contexte, "and usager_id = :cle", usager.valeur());
    }

    private List<ServiceRendu> lire(ContexteAutorisation contexte, String filtre, Object cle) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("cle", cle);
        Map<UUID, ServiceRendu.Entete> entetes = new LinkedHashMap<>();
        jdbc.query(ENTETES + "where etablissement = :etablissement " + filtre + " order by identifiant", parametres,
                ligne -> {
                    UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
                    entetes.put(identifiant, new ServiceRendu.Entete(identifiant, contexte.etablissement(),
                            dialecte.lireUuid(ligne, "occurrence_id"), dialecte.lireUuid(ligne, "intervention_id"),
                            new IdentifiantEquipe(dialecte.lireUuid(ligne, "equipe_id")),
                            Optional.ofNullable(dialecte.lireUuid(ligne, "usager_id")).map(IdentifiantUsager::new)));
                });
        if (entetes.isEmpty()) {
            return List.of();
        }
        parametres.addValue("services", entetes.keySet());
        Map<UUID, Set<IdentifiantValeur>> taches = taches(parametres);
        Map<UUID, PreuveDeConfirmation> prouvees = preuves.desServices(parametres);
        Map<UUID, List<VersionDuServiceRendu>> versions = new HashMap<>();
        jdbc.query(VERSIONS, parametres, ligne -> {
            versions.computeIfAbsent(dialecte.lireUuid(ligne, "service_rendu_id"), id -> new ArrayList<>())
                    .add(version(ligne, taches, prouvees));
        });
        Map<UUID, List<DecisionSurCorrection>> decisions = decisions(parametres, versions);
        return entetes.values().stream().map(entete -> ServiceRendu.reconstituer(entete,
                versions.get(entete.identifiant()), decisions.getOrDefault(entete.identifiant(), List.of()))).toList();
    }

    private Map<UUID, Set<IdentifiantValeur>> taches(MapSqlParameterSource parametres) {
        Map<UUID, Set<IdentifiantValeur>> taches = new HashMap<>();
        jdbc.query("select t.version_id, t.tache_valeur_id from service_rendu_tache t join service_rendu_version v "
                + "on v.identifiant = t.version_id where v.etablissement = :etablissement "
                + "and v.service_rendu_id in (:services)", parametres, ligne -> {
                    taches.computeIfAbsent(dialecte.lireUuid(ligne, "version_id"), id -> new HashSet<>())
                            .add(new IdentifiantValeur(dialecte.lireUuid(ligne, "tache_valeur_id")));
                });
        return taches;
    }

    private Map<UUID, List<DecisionSurCorrection>> decisions(MapSqlParameterSource parametres,
                                                             Map<UUID, List<VersionDuServiceRendu>> versions) {
        Map<UUID, UUID> serviceDeLaVersion = new HashMap<>();
        versions.forEach((service, liste) -> liste.forEach(version -> serviceDeLaVersion.put(version.identifiant(),
                service)));
        Map<UUID, List<DecisionSurCorrection>> decisions = new HashMap<>();
        jdbc.query("select d.identifiant, d.version_id, d.approuvee, d.decidee_par, d.decidee_a, d.motif "
                + "from decision_correction_service d join service_rendu_version v on v.identifiant = d.version_id "
                + "where v.etablissement = :etablissement and v.service_rendu_id in (:services)", parametres, ligne -> {
                    UUID version = dialecte.lireUuid(ligne, "version_id");
                    decisions.computeIfAbsent(serviceDeLaVersion.get(version), id -> new ArrayList<>())
                            .add(new DecisionSurCorrection(dialecte.lireUuid(ligne, "identifiant"), version,
                                    ligne.getBoolean("approuvee"), ligne.getString("decidee_par"),
                                    InstantsEnBase.lire(ligne, "decidee_a"),
                                    Optional.ofNullable(ligne.getString("motif"))));
                });
        return decisions;
    }

    private VersionDuServiceRendu version(ResultSet ligne, Map<UUID, Set<IdentifiantValeur>> taches,
                                                 Map<UUID, PreuveDeConfirmation> prouvees) throws SQLException {
        UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
        Optional<Realisation> rendu = Optional.ofNullable(ligne.getObject("debut")).isEmpty() ? Optional.empty()
                : Optional.of(new Realisation(new Intervalle(InstantsEnBase.lire(ligne, "debut"),
                InstantsEnBase.lire(ligne, "fin")), Duration.ofMinutes(ligne.getInt("duree_minutes")),
                ligne.getString("lieu"), taches.getOrDefault(identifiant, Set.of())));
        Optional<String> precision = Optional.ofNullable(ligne.getString("precision_motif"));
        Optional<Justification> justification = Optional.ofNullable(dialecte.lireUuid(ligne, "motif_valeur_id"))
                .map(motif -> new Justification(new IdentifiantValeur(motif), precision));
        ConstatDuService constat = new ConstatDuService(new Statut(new IdentifiantValeur(dialecte.lireUuid(ligne, "statut_valeur_id")), NatureDeRealisation.valueOf(ligne.getString("nature"))),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")), rendu, justification);
        return new VersionDuServiceRendu(identifiant, ligne.getInt("numero"), constat,
                new Signature(ligne.getString("auteur"), InstantsEnBase.lire(ligne, "signee_a"),
                        ModeDeConfirmation.valueOf(ligne.getString("mecanisme")),
                        Optional.ofNullable(ligne.getString("provenance")),
                        Optional.ofNullable(prouvees.get(identifiant))),
                Optional.ofNullable(ligne.getString("motif_correction")));
    }
}
