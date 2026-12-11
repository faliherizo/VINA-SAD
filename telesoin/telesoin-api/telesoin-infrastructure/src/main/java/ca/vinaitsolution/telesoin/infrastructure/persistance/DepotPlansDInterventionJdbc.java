package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EntreeDeRegistre;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.RegistresDeLaVersion;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import com.fasterxml.jackson.core.type.TypeReference;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des plans d'intervention (critères 4.2 et 4.11, Liquibase 077 et 194; ADR-0030, ADR-0142). On
 * n'y fait qu'insérer : la base refuse toute réécriture (déclencheurs en ajout seul). Chaque lecture est bornée à
 * l'établissement par sa clause, et les requêtes ne concatènent aucune valeur : seules des clauses
 * constantes se composent, les valeurs passent en paramètres liés.
 */
@Repository
public class DepotPlansDInterventionJdbc implements DepotPlansDIntervention {

    private static final String PAR_PLAN = "identifiant = :plan";
    private static final String PAR_USAGER = "usager_id = :usager";
    private static final TypeReference<Map<String, String>> VALEURS = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotPlansDInterventionJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ouvrir(PlanDIntervention plan) {
        PlanDIntervention.Designation designation = plan.entete().designation();
        jdbc.update("insert into plan_intervention (identifiant, etablissement, usager_id, type_valeur_id, titre, "
                        + "demande_service_id) values (:plan, :etablissement, :usager, :type, :titre, :demande)",
                parametres(plan).addValue("type", designation.type().valeur())
                        .addValue("titre", designation.titre())
                        .addValue("demande", designation.demandeDeService().orElse(null)));
        inserer(plan, plan.premiere());
    }

    @Override
    @Transactional
    public void ajouterVersion(PlanDIntervention plan, VersionDuPlan version) {
        try {
            inserer(plan, version);
        } catch (DuplicateKeyException concurrente) {
            throw new RegleMetierViolee("refus.infrastructure.persistance.autre-version-plan-vient-etre-enregistree-relisez",
                    "Une autre version de ce plan vient d'être enregistrée : relisez le plan "
                    + "avant de le réviser.");
        }
    }

    private void inserer(PlanDIntervention plan, VersionDuPlan version) {
        UUID identifiant = UUID.randomUUID();
        MapSqlParameterSource communs = parametres(plan).addValue("version", identifiant);
        Optional<ReferenceDeGabarit> gabarit = version.registres().gabarit();
        jdbc.update("insert into plan_intervention_version (identifiant, plan_id, etablissement, usager_id, numero, "
                        + "en_vigueur_le, auteur, enregistree_a, motif, gabarit_code, gabarit_version) values (:version, "
                        + ":plan, :etablissement, :usager, :numero, :enVigueurLe, :auteur, :enregistreeA, :motif, "
                        + ":gabaritCode, :gabaritVersion)",
                new MapSqlParameterSource(communs.getValues()).addValue("numero", version.numero())
                        .addValue("enVigueurLe", version.enVigueurLe())
                        .addValue("auteur", version.auteur())
                        .addValue("enregistreeA", LocalDateTime.ofInstant(version.enregistreeA(), ZoneOffset.UTC))
                        .addValue("motif", version.motif().orElse(null), Types.VARCHAR)
                        .addValue("gabaritCode", gabarit.map(ReferenceDeGabarit::code).orElse(null), Types.VARCHAR)
                        .addValue("gabaritVersion", gabarit.map(ReferenceDeGabarit::version).orElse(null),
                                Types.INTEGER));
        int rang = 0;
        for (ElementDuPlan element : version.elements()) {
            rang++;
            insererElement(communs, rang, element);
        }
        int rangDInscription = 0;
        for (EntreeDeRegistre entree : version.registres().entrees()) {
            rangDInscription++;
            insererInscription(communs, rangDInscription, entree);
        }
    }

    private void insererInscription(MapSqlParameterSource communs, int rang, EntreeDeRegistre entree) {
        Optional<EntreeDeRegistre.Visa> cloture = entree.cloture();
        jdbc.update("insert into plan_intervention_inscription (version_id, etablissement, usager_id, rang, "
                        + "inscription_cle, section, numero, inscrite_le, initiales, valeurs, close_le, close_par) "
                        + "values (:version, :etablissement, :usager, :rang, :cle, :section, :numero, :inscriteLe, "
                        + ":initiales, :valeurs, :closeLe, :closePar)",
                new MapSqlParameterSource(communs.getValues()).addValue("rang", rang)
                        .addValue("cle", entree.cle())
                        .addValue("section", entree.section())
                        .addValue("numero", entree.numero())
                        .addValue("inscriteLe", entree.inscription().le())
                        .addValue("initiales", entree.inscription().initiales())
                        .addValue("valeurs", DocumentsJson.ecrire(new TreeMap<>(entree.valeurs())))
                        .addValue("closeLe", cloture.map(EntreeDeRegistre.Visa::le).orElse(null), Types.DATE)
                        .addValue("closePar", cloture.map(EntreeDeRegistre.Visa::initiales).orElse(null),
                                Types.VARCHAR));
    }

    private void insererElement(MapSqlParameterSource communs, int rang, ElementDuPlan element) {
        ElementDuPlan.Intention intention = element.intention();
        ElementDuPlan.Suivi suivi = element.suivi();
        jdbc.update("insert into plan_intervention_element (version_id, etablissement, usager_id, rang, element_cle, "
                        + "problematique, probleme_sante_id, objectif, moyens, echeance, resultat_attendu, "
                        + "resultat_atteint, etat, motif_cessation) values (:version, :etablissement, :usager, :rang, "
                        + ":cle, :problematique, :probleme, :objectif, :moyens, :echeance, :attendu, :atteint, :etat, "
                        + ":motif)",
                new MapSqlParameterSource(communs.getValues()).addValue("rang", rang)
                        .addValue("cle", element.cle())
                        .addValue("problematique", intention.problematique())
                        .addValue("probleme", intention.problemeDeSante().orElse(null))
                        .addValue("objectif", intention.objectif())
                        .addValue("moyens", intention.moyens())
                        .addValue("echeance", suivi.echeance().orElse(null), Types.DATE)
                        .addValue("attendu", suivi.resultats().attendu().orElse(null), Types.VARCHAR)
                        .addValue("atteint", suivi.resultats().atteint().orElse(null), Types.VARCHAR)
                        .addValue("etat", suivi.etat().name())
                        .addValue("motif", suivi.motifDeCessation().orElse(null), Types.VARCHAR));
        int rangDuResponsable = 0;
        for (Responsable responsable : element.responsables()) {
            rangDuResponsable++;
            jdbc.update("insert into plan_intervention_responsable (version_id, etablissement, usager_id, "
                            + "element_cle, rang, nature, reference, libelle) values (:version, :etablissement, "
                            + ":usager, :cle, :rang, :nature, :reference, :libelle)",
                    new MapSqlParameterSource(communs.getValues()).addValue("cle", element.cle())
                            .addValue("rang", rangDuResponsable)
                            .addValue("nature", responsable.nature().name())
                            .addValue("reference", responsable.reference(), Types.VARCHAR)
                            .addValue("libelle", responsable.libelle()));
        }
    }

    private static MapSqlParameterSource parametres(PlanDIntervention plan) {
        return new MapSqlParameterSource("plan", plan.identifiant())
                .addValue("etablissement", plan.etablissement().code())
                .addValue("usager", plan.usager().valeur());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PlanDIntervention> parIdentifiant(IdentifiantEtablissement etablissement, UUID plan) {
        return charger(PAR_PLAN, new MapSqlParameterSource("plan", plan)
                .addValue("etablissement", etablissement.code())).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanDIntervention> deLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return charger(PAR_USAGER, new MapSqlParameterSource("usager", usager.valeur())
                .addValue("etablissement", etablissement.code()));
    }

    /** Les usagers dont la dernière version d'un plan nomme ce compte sur un élément actif (critère 5.12). */
    @Override
    @Transactional(readOnly = true)
    public List<IdentifiantUsager> usagersConfiesA(IdentifiantEtablissement etablissement, String compte) {
        return jdbc.query("select distinct v.usager_id from plan_intervention_version v "
                + "join plan_intervention_element e on e.version_id = v.identifiant and e.etat = 'ACTIF' "
                + "join plan_intervention_responsable r on r.version_id = v.identifiant "
                + "and r.element_cle = e.element_cle and r.nature = 'INTERVENANT' and r.reference = :compte "
                + "where v.etablissement = :etablissement and v.numero = (select max(d.numero) "
                + "from plan_intervention_version d where d.plan_id = v.plan_id) order by v.usager_id",
                new MapSqlParameterSource("compte", compte).addValue("etablissement", etablissement.code()),
                (ligne, rang) -> new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")));
    }

    /** Les plans retenus par une clause constante, avec toutes leurs versions. */
    private List<PlanDIntervention> charger(String clause, MapSqlParameterSource parametres) {
        List<PlanDIntervention.EnteteDuPlan> entetes = jdbc.query("select identifiant, etablissement, usager_id, "
                + "type_valeur_id, titre, demande_service_id from plan_intervention where etablissement = "
                + ":etablissement and " + clause, parametres, this::entete);
        if (entetes.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource parPlans = new MapSqlParameterSource("plans",
                entetes.stream().map(PlanDIntervention.EnteteDuPlan::identifiant).toList())
                .addValue("etablissement", parametres.getValue("etablissement"));
        Map<UUID, List<VersionDuPlan>> versions = versions(parPlans);
        return entetes.stream()
                .map(entete -> PlanDIntervention.reconstituer(entete, versions.get(entete.identifiant())))
                .toList();
    }

    private Map<UUID, List<VersionDuPlan>> versions(MapSqlParameterSource parPlans) {
        Map<UUID, List<ElementDuPlan>> elements = elements(parPlans, responsables(parPlans));
        Map<UUID, List<EntreeDeRegistre>> inscriptions = inscriptions(parPlans);
        Map<UUID, List<VersionDuPlan>> parPlan = new HashMap<>();
        jdbc.query("select identifiant, plan_id, numero, en_vigueur_le, auteur, enregistree_a, motif, gabarit_code, "
                + "gabarit_version from plan_intervention_version where etablissement = :etablissement and plan_id in "
                + "(:plans) order by numero", parPlans, ligne -> {
                    UUID version = dialecte.lireUuid(ligne, "identifiant");
                    String gabarit = ligne.getString("gabarit_code");
                    RegistresDeLaVersion registres = new RegistresDeLaVersion(gabarit == null ? Optional.empty()
                            : Optional.of(new ReferenceDeGabarit(gabarit, ligne.getInt("gabarit_version"))),
                            inscriptions.getOrDefault(version, List.of()));
                    parPlan.computeIfAbsent(dialecte.lireUuid(ligne, "plan_id"), cle -> new ArrayList<>())
                            .add(new VersionDuPlan(ligne.getInt("numero"), new VersionDuPlan.Enregistrement(
                                    ligne.getObject("en_vigueur_le", LocalDate.class), ligne.getString("auteur"),
                                    ligne.getObject("enregistree_a", LocalDateTime.class).toInstant(ZoneOffset.UTC)),
                                    Optional.ofNullable(ligne.getString("motif")), elements.get(version), registres));
                });
        return parPlan;
    }

    private Map<UUID, List<EntreeDeRegistre>> inscriptions(MapSqlParameterSource parPlans) {
        Map<UUID, List<EntreeDeRegistre>> parVersion = new HashMap<>();
        jdbc.query("select i.version_id, i.inscription_cle, i.section, i.numero, i.inscrite_le, i.initiales, "
                + "i.valeurs, i.close_le, i.close_par from plan_intervention_inscription i "
                + "join plan_intervention_version v on v.identifiant = i.version_id "
                + "where i.etablissement = :etablissement and v.plan_id in (:plans) order by i.rang", parPlans,
                ligne -> {
                    LocalDate closeLe = ligne.getObject("close_le", LocalDate.class);
                    Optional<EntreeDeRegistre.Visa> cloture = closeLe == null ? Optional.empty()
                            : Optional.of(new EntreeDeRegistre.Visa(closeLe, ligne.getString("close_par")));
                    parVersion.computeIfAbsent(dialecte.lireUuid(ligne, "version_id"), cle -> new ArrayList<>())
                            .add(new EntreeDeRegistre(dialecte.lireUuid(ligne, "inscription_cle"),
                                    ligne.getString("section"), ligne.getInt("numero"),
                                    new EntreeDeRegistre.Visa(ligne.getObject("inscrite_le", LocalDate.class),
                                            ligne.getString("initiales")),
                                    DocumentsJson.lire(ligne.getString("valeurs"), VALEURS), cloture));
                });
        return parVersion;
    }

    private Map<UUID, List<ElementDuPlan>> elements(MapSqlParameterSource parPlans,
                                                    Map<String, List<Responsable>> responsables) {
        Map<UUID, List<ElementDuPlan>> parVersion = new HashMap<>();
        jdbc.query("select e.version_id, e.element_cle, e.problematique, e.probleme_sante_id, e.objectif, e.moyens, "
                + "e.echeance, e.resultat_attendu, e.resultat_atteint, e.etat, e.motif_cessation "
                + "from plan_intervention_element e join plan_intervention_version v on v.identifiant = e.version_id "
                + "where e.etablissement = :etablissement and v.plan_id in (:plans) order by e.rang", parPlans,
                ligne -> {
                    UUID version = dialecte.lireUuid(ligne, "version_id");
                    UUID cle = dialecte.lireUuid(ligne, "element_cle");
                    parVersion.computeIfAbsent(version, inconnue -> new ArrayList<>()).add(element(ligne, cle,
                            responsables.getOrDefault(version + "/" + cle, List.of())));
                });
        return parVersion;
    }

    private Map<String, List<Responsable>> responsables(MapSqlParameterSource parPlans) {
        Map<String, List<Responsable>> parElement = new HashMap<>();
        jdbc.query("select r.version_id, r.element_cle, r.nature, r.reference, r.libelle "
                + "from plan_intervention_responsable r join plan_intervention_version v on v.identifiant = r.version_id "
                + "where r.etablissement = :etablissement and v.plan_id in (:plans) order by r.rang", parPlans,
                ligne -> {
                    parElement.computeIfAbsent(dialecte.lireUuid(ligne, "version_id") + "/"
                            + dialecte.lireUuid(ligne, "element_cle"), cle -> new ArrayList<>())
                            .add(new Responsable(Responsable.Nature.valueOf(ligne.getString("nature")),
                                    ligne.getString("reference"), ligne.getString("libelle")));
                });
        return parElement;
    }

    private ElementDuPlan element(ResultSet ligne, UUID cle, List<Responsable> responsables)
            throws SQLException {
        return new ElementDuPlan(cle,
                new ElementDuPlan.Intention(ligne.getString("problematique"),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "probleme_sante_id")),
                        ligne.getString("objectif"), ligne.getString("moyens")),
                responsables,
                new ElementDuPlan.Suivi(Optional.ofNullable(ligne.getObject("echeance", LocalDate.class)),
                        new ElementDuPlan.Resultats(Optional.ofNullable(ligne.getString("resultat_attendu")),
                                Optional.ofNullable(ligne.getString("resultat_atteint"))),
                        EtatDeLElement.valueOf(ligne.getString("etat")),
                        Optional.ofNullable(ligne.getString("motif_cessation"))));
    }

    private PlanDIntervention.EnteteDuPlan entete(ResultSet ligne, int rang) throws SQLException {
        return new PlanDIntervention.EnteteDuPlan(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                new PlanDIntervention.Designation(new IdentifiantValeur(dialecte.lireUuid(ligne, "type_valeur_id")),
                        ligne.getString("titre"),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "demande_service_id"))));
    }
}
