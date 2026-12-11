package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.continuite.DepotContinuite;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.Geste;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.continuite.Reprise;
import ca.vinaitsolution.telesoin.domain.continuite.SuspensionDesServices;
import ca.vinaitsolution.telesoin.domain.continuite.TransfertDeCharge;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des suspensions de services et des transferts de charge (critères 2.7, 5.11 et 5.12,
 * Liquibase 090, ADR-0044). Tout s'ajoute : la base, sur PostgreSQL, refuse de réécrire ou d'effacer
 * hors des destructions consignées.
 */
@Repository
public class DepotContinuiteJdbc implements DepotContinuite {

    private static final String SEPARATEUR = ";";
    private static final String SUSPENSIONS = "select s.identifiant, s.usager_id, s.motif_valeur_id, s.precision_motif, "
            + "s.du, s.au, s.services, s.suspendue_par, s.suspendue_a, r.le, r.note, r.reprise_par, r.reprise_a "
            + "from suspension_de_services s left join reprise_de_services r on r.suspension_id = s.identifiant ";
    private static final String TRANSFERTS = "select identifiant, usager_id, sortant, entrant, date_effet, "
            + "motif_valeur_id, precision_motif, motif_acceptation, transfere_par, transfere_a, jusqu_au, retour_de "
            + "from transfert_de_charge ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotContinuiteJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void suspendre(SuspensionDesServices suspension) {
        jdbc.update("insert into suspension_de_services (identifiant, etablissement, usager_id, motif_valeur_id, "
                + "precision_motif, du, au, services, suspendue_par, suspendue_a) values (:identifiant, :etablissement, "
                + ":usager, :motif, :precision, :du, :au, :services, :par, :le)", cle(suspension)
                .addValue("motif", suspension.motif().motif().valeur())
                .addValue("precision", suspension.motif().precision().orElse(null))
                .addValue("du", suspension.periode().du()).addValue("au", suspension.periode().au().orElse(null))
                .addValue("services", suspension.services().isEmpty() ? null : suspension.services().stream()
                        .map(service -> service.valeur().toString()).sorted().collect(Collectors.joining(SEPARATEUR)))
                .addValue("par", suspension.geste().par())
                .addValue("le", InstantsEnBase.versBase(suspension.geste().le())));
        toucher(suspension, suspension.suspendues(), "SUSPENSION");
    }

    @Override
    @Transactional
    public void reprendre(SuspensionDesServices reprise) {
        Reprise laReprise = reprise.reprise().orElseThrow();
        jdbc.update("insert into reprise_de_services (identifiant, suspension_id, etablissement, usager_id, le, note, "
                + "reprise_par, reprise_a) values (:ligne, :identifiant, :etablissement, :usager, :jour, :note, :par, "
                + ":le)", cle(reprise).addValue("ligne", UUID.randomUUID()).addValue("jour", laReprise.le())
                .addValue("note", laReprise.note().orElse(null)).addValue("par", laReprise.geste().par())
                .addValue("le", InstantsEnBase.versBase(laReprise.geste().le())));
        toucher(reprise, reprise.reprises(), "REPRISE");
    }

    private static MapSqlParameterSource cle(SuspensionDesServices suspension) {
        return new MapSqlParameterSource("identifiant", suspension.identifiant())
                .addValue("etablissement", suspension.etablissement().code())
                .addValue("usager", suspension.usager().valeur());
    }

    private void toucher(SuspensionDesServices suspension, List<UUID> occurrences, String geste) {
        for (UUID occurrence : occurrences) {
            jdbc.update("insert into occurrence_suspendue (identifiant, suspension_id, occurrence_id, etablissement, "
                    + "usager_id, geste) values (:ligne, :identifiant, :occurrence, :etablissement, :usager, :geste)",
                    cle(suspension).addValue("ligne", UUID.randomUUID()).addValue("occurrence", occurrence)
                            .addValue("geste", geste));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SuspensionDesServices> suspension(ContexteAutorisation contexte, UUID identifiant) {
        return suspensions(contexte, "where s.etablissement = :etablissement and s.identifiant = :identifiant",
                new MapSqlParameterSource("identifiant", identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SuspensionDesServices> suspensionsDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return suspensions(contexte, "where s.etablissement = :etablissement and s.usager_id = :usager",
                new MapSqlParameterSource("usager", usager.valeur()));
    }

    private List<SuspensionDesServices> suspensions(ContexteAutorisation contexte, String clause,
                                                    MapSqlParameterSource parametres) {
        parametres.addValue("etablissement", contexte.etablissement().code());
        List<SuspensionDesServices> lues = jdbc.query(SUSPENSIONS + clause
                + " order by s.suspendue_a desc, s.identifiant", parametres, (ligne, rang) -> suspension(contexte, ligne));
        if (lues.isEmpty()) {
            return lues;
        }
        Map<UUID, Map<String, List<UUID>>> touchees = new HashMap<>();
        jdbc.query("select suspension_id, occurrence_id, geste from occurrence_suspendue where etablissement = "
                + ":etablissement and suspension_id in (:suspensions) order by identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code()).addValue("suspensions",
                        lues.stream().map(SuspensionDesServices::identifiant).toList()), ligne -> {
                    touchees.computeIfAbsent(dialecte.lireUuid(ligne, "suspension_id"), cle -> new HashMap<>())
                            .computeIfAbsent(ligne.getString("geste"), cle -> new ArrayList<>())
                            .add(dialecte.lireUuid(ligne, "occurrence_id"));
                });
        return lues.stream().map(lue -> {
            Map<String, List<UUID>> siennes = touchees.getOrDefault(lue.identifiant(), Map.of());
            return new SuspensionDesServices(lue.identifiant(), lue.etablissement(), lue.usager(), lue.motif(),
                    lue.periode(), lue.services(), lue.geste(), lue.reprise(),
                    siennes.getOrDefault("SUSPENSION", List.of()), siennes.getOrDefault("REPRISE", List.of()));
        }).toList();
    }

    private SuspensionDesServices suspension(ContexteAutorisation contexte, ResultSet ligne) throws SQLException {
        LocalDate repriseLe = ligne.getObject("le", LocalDate.class);
        Optional<Reprise> reprise = repriseLe == null ? Optional.empty() : Optional.of(new Reprise(repriseLe,
                Optional.ofNullable(ligne.getString("note")), new Geste(ligne.getString("reprise_par"),
                InstantsEnBase.lire(ligne, "reprise_a"))));
        String services = ligne.getString("services");
        Set<IdentifiantValeur> vises = services == null ? Set.of() : Arrays.stream(services.split(SEPARATEUR))
                .map(UUID::fromString).map(IdentifiantValeur::new).collect(Collectors.toSet());
        return new SuspensionDesServices(dialecte.lireUuid(ligne, "identifiant"), contexte.etablissement(),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")), motif(ligne),
                new SuspensionDesServices.Periode(ligne.getObject("du", LocalDate.class),
                        Optional.ofNullable(ligne.getObject("au", LocalDate.class))), vises,
                new Geste(ligne.getString("suspendue_par"), InstantsEnBase.lire(ligne, "suspendue_a")), reprise,
                List.of(), List.of());
    }

    private MotifDeChangement motif(ResultSet ligne) throws SQLException {
        return MotifDeChangement.de(new IdentifiantValeur(dialecte.lireUuid(ligne, "motif_valeur_id")),
                ligne.getString("precision_motif"));
    }

    @Override
    @Transactional
    public void transferer(TransfertDeCharge transfert) {
        PerimetreDuTransfert perimetre = transfert.perimetre();
        MapSqlParameterSource cle = new MapSqlParameterSource("identifiant", transfert.identifiant())
                .addValue("etablissement", transfert.etablissement().code());
        jdbc.update("insert into transfert_de_charge (identifiant, etablissement, usager_id, sortant, entrant, "
                + "date_effet, motif_valeur_id, precision_motif, motif_acceptation, transfere_par, transfere_a, jusqu_au, "
                + "retour_de) values (:identifiant, :etablissement, :usager, :sortant, :entrant, :effet, :motif, "
                + ":precision, :acceptation, :par, :le, :jusquAu, :retourDe)", new MapSqlParameterSource(cle.getValues())
                .addValue("usager", perimetre.usager().map(IdentifiantUsager::valeur).orElse(null))
                .addValue("sortant", perimetre.sortant()).addValue("entrant", perimetre.entrant())
                .addValue("effet", perimetre.dateDEffet()).addValue("motif", transfert.motif().motif().valeur())
                .addValue("precision", transfert.motif().precision().orElse(null))
                .addValue("acceptation", transfert.motifDAcceptation().orElse(null))
                .addValue("par", transfert.geste().par())
                .addValue("le", InstantsEnBase.versBase(transfert.geste().le()))
                .addValue("jusquAu", perimetre.jusquAu().orElse(null))
                .addValue("retourDe", transfert.retourDe().orElse(null)));
        int rang = 0;
        for (ElementDeCharge element : transfert.elements()) {
            jdbc.update("insert into element_transfere (identifiant, transfert_id, etablissement, usager_id, rang, "
                    + "nature, element_id, libelle, empechement) values (:ligne, :identifiant, :etablissement, :usager, "
                    + ":rang, :nature, :element, :libelle, :empechement)", new MapSqlParameterSource(cle.getValues())
                    .addValue("ligne", UUID.randomUUID())
                    .addValue("usager", element.usager().map(IdentifiantUsager::valeur).orElse(null))
                    .addValue("rang", ++rang).addValue("nature", element.nature().name())
                    .addValue("element", element.identifiant()).addValue("libelle", element.libelle())
                    .addValue("empechement", element.empechement().orElse(null)));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransfertDeCharge> transferts(ContexteAutorisation contexte, Optional<IdentifiantUsager> usager) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("usager", usager.map(IdentifiantUsager::valeur).orElse(null));
        String clause = usager.isEmpty() ? "where etablissement = :etablissement "
                : "where etablissement = :etablissement and (usager_id = :usager or identifiant in (select e.transfert_id "
                        + "from element_transfere e where e.etablissement = :etablissement and e.usager_id = :usager)) ";
        return lire(contexte, TRANSFERTS + clause + "order by transfere_a desc, identifiant", parametres);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TransfertDeCharge> transfert(ContexteAutorisation contexte, UUID identifiant) {
        return lire(contexte, TRANSFERTS + "where etablissement = :etablissement and identifiant = :identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("identifiant", identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> rendus(ContexteAutorisation contexte) {
        return Set.copyOf(jdbc.query("select retour_de from transfert_de_charge where etablissement = "
                + ":etablissement and retour_de is not null", new MapSqlParameterSource("etablissement",
                contexte.etablissement().code()), (ligne, rang) -> dialecte.lireUuid(ligne, "retour_de")));
    }

    private List<TransfertDeCharge> lire(ContexteAutorisation contexte, String requete, MapSqlParameterSource parametres) {
        List<TransfertLu> lus = jdbc.query(requete, parametres,
                (ligne, rang) -> new TransfertLu(dialecte.lireUuid(ligne, "identifiant"),
                        new PerimetreDuTransfert(ligne.getString("sortant"), ligne.getString("entrant"),
                                Optional.ofNullable(dialecte.lireUuid(ligne, "usager_id")).map(IdentifiantUsager::new),
                                ligne.getObject("date_effet", LocalDate.class),
                                Optional.ofNullable(ligne.getObject("jusqu_au", LocalDate.class))), motif(ligne),
                        Optional.ofNullable(ligne.getString("motif_acceptation")),
                        new Geste(ligne.getString("transfere_par"), InstantsEnBase.lire(ligne, "transfere_a")),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "retour_de"))));
        if (lus.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<ElementDeCharge>> elements = new HashMap<>();
        jdbc.query("select transfert_id, usager_id, nature, element_id, libelle, empechement from element_transfere "
                + "where etablissement = :etablissement and transfert_id in (:transferts) order by transfert_id, rang",
                new MapSqlParameterSource(parametres.getValues()).addValue("transferts",
                        lus.stream().map(TransfertLu::identifiant).toList()), ligne -> {
                    elements.computeIfAbsent(dialecte.lireUuid(ligne, "transfert_id"), cle -> new ArrayList<>())
                            .add(new ElementDeCharge(NatureDeCharge.valueOf(ligne.getString("nature")),
                                    dialecte.lireUuid(ligne, "element_id"),
                                    Optional.ofNullable(dialecte.lireUuid(ligne, "usager_id"))
                                            .map(IdentifiantUsager::new), ligne.getString("libelle"),
                                    Optional.ofNullable(ligne.getString("empechement"))));
                });
        return lus.stream().map(lu -> new TransfertDeCharge(lu.identifiant(), contexte.etablissement(), lu.perimetre(),
                lu.motif(), lu.motifDAcceptation(), lu.geste(), elements.getOrDefault(lu.identifiant(), List.of()),
                lu.retourDe())).toList();
    }

    private record TransfertLu(UUID identifiant, PerimetreDuTransfert perimetre, MotifDeChangement motif,
                               Optional<String> motifDAcceptation, Geste geste, Optional<UUID> retourDe) {
    }
}
