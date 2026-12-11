package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.demande.CategorieDeFile;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.DepotDemandes;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.NatureDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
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
 * Adaptateur JDBC des demandes de services (critères 2.1 à 2.3, Liquibase 076). La demande se met à
 * jour sur place; son historique ne reçoit que des lignes nouvelles, et la base, sur PostgreSQL, refuse
 * toute autre écriture.
 *
 * <p>La file et ses compteurs se filtrent en base, par des fragments SQL constants dont les valeurs sont
 * toujours liées : la catégorie choisit un fragment, jamais un texte saisi.
 */
@Repository
public class DepotDemandesJdbc implements DepotDemandes {

    /** Ne désigne aucune ligne : remplace une liste vide dans une clause « in », que SQL refuse. */
    static final UUID AUCUNE = new UUID(0, 0);

    private static final String COLONNES = "select d.identifiant, d.usager_id, d.service_valeur_id, "
            + "d.programme_valeur_id, d.code_territoire, d.provenance_valeur_id, d.priorite_valeur_id, d.objet, "
            + "d.elements_manquants, d.recue_a, d.echeance, d.equipe_id, d.intervenant, d.etat, d.nature, "
            + "d.version_du_cycle, d.premiere_intervention_a from demande_service d ";
    private static final String OUVERTES = "where d.etablissement = :etablissement "
            + "and d.nature not in ('FERMEE', 'REFUSEE', 'ANNULEE') and (:tous = :oui or d.equipe_id in (:equipes)) ";
    private static final Map<CategorieDeFile, String> CATEGORIES = new EnumMap<>(Map.of(
            CategorieDeFile.OUVERTES, "",
            CategorieDeFile.NOUVELLES, "and d.nature = 'NOUVELLE' ",
            CategorieDeFile.URGENTES, "and d.priorite_valeur_id in (:urgentes) ",
            CategorieDeFile.INCOMPLETES, "and d.elements_manquants is not null ",
            CategorieDeFile.ASSIGNEES, "and d.intervenant is not null ",
            CategorieDeFile.EN_ATTENTE, "and d.nature = 'EN_ATTENTE' ",
            CategorieDeFile.ECHUES, "and d.echeance < :maintenant "));
    /**
     * Rang de la priorité, lu de son attribut; une priorité qui n'en déclare pas passe après les autres. Une demande
     * sans échéance passe après celles qui en ont une, par un {@code case} : SQL Server ignore {@code nulls last}.
     */
    private static final String ORDRE = "order by coalesce((select cast(a.valeur as integer) from "
            + "attribut_referentiel a where a.valeur_id = d.priorite_valeur_id and a.cle = '"
            + ReferentielsDesDemandes.RANG + "'), 99), case when d.echeance is null then 1 else 0 end, d.echeance, "
            + "d.recue_a, d.identifiant ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotDemandesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(DemandeDeService demande) {
        MapSqlParameterSource valeurs = valeurs(demande);
        int modifiees = jdbc.update("update demande_service set priorite_valeur_id = :priorite, "
                + "elements_manquants = :manquants, echeance = :echeance, equipe_id = :equipe, intervenant = "
                + ":intervenant, etat = :etat, nature = :nature, premiere_intervention_a = :premiereIntervention "
                + "where identifiant = :identifiant and etablissement = :etablissement", valeurs);
        if (modifiees == 0) {
            jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                    + "programme_valeur_id, code_territoire, provenance_valeur_id, priorite_valeur_id, objet, "
                    + "elements_manquants, recue_a, echeance, equipe_id, intervenant, etat, nature, version_du_cycle, "
                    + "premiere_intervention_a) values (:identifiant, :etablissement, :usager, :service, :programme, "
                    + ":territoire, :provenance, :priorite, :objet, :manquants, :recueA, :echeance, :equipe, "
                    + ":intervenant, :etat, :nature, :version, :premiereIntervention)", valeurs);
        }
        ajouterLesLignesNouvelles(demande);
    }

    private void ajouterLesLignesNouvelles(DemandeDeService demande) {
        MapSqlParameterSource cle = new MapSqlParameterSource("demande", demande.identifiant());
        Set<UUID> deja = new HashSet<>(jdbc.query(
                "select identifiant from demande_evenement where demande_id = :demande", cle,
                        (ligne, rang) -> dialecte.lireUuid(ligne, "identifiant")));
        Integer dernier = jdbc.queryForObject(
                "select coalesce(max(rang), 0) from demande_evenement where demande_id = :demande", cle, Integer.class);
        int rang = dernier == null ? 0 : dernier;
        for (EvenementDeDemande ligne : demande.nouveauxEvenements()) {
            if (deja.add(ligne.identifiant())) {
                rang++;
                jdbc.update("insert into demande_evenement (identifiant, demande_id, rang, etablissement, usager_id, "
                        + "nature, etat, nature_etat, transition, version_du_cycle, avant, apres, motif, auteur, "
                        + "survenue_a, consigne_a) values (:identifiant, :demande, :rang, :etablissement, :usager, "
                        + ":nature, :etat, :natureEtat, :transition, :version, :avant, :apres, :motif, :auteur, "
                        + ":survenueA, :consigneA)", new MapSqlParameterSource("identifiant", ligne.identifiant())
                        .addValue("demande", demande.identifiant()).addValue("rang", rang)
                        .addValue("etablissement", demande.etablissement().code())
                        .addValue("usager", demande.usager().valeur()).addValue("nature", ligne.nature().name())
                        .addValue("etat", ligne.etat()).addValue("natureEtat", ligne.natureEtat().name())
                        .addValue("transition", ligne.transition()).addValue("version", ligne.versionDuCycle())
                        .addValue("avant", ligne.changement().avant()).addValue("apres", ligne.changement().apres())
                        .addValue("motif", ligne.motif()).addValue("auteur", ligne.auteur())
                        .addValue("survenueA", InstantsEnBase.versBase(ligne.survenueA()))
                        .addValue("consigneA", InstantsEnBase.versBase(ligne.imputation().consigneA())));
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DemandeDeService> demande(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(COLONNES + "where d.etablissement = :etablissement and d.identifiant = :identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("identifiant", identifiant),
                (ligne, rang) -> lire(ligne, contexte.etablissement())).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvenementDeDemande> historique(ContexteAutorisation contexte, UUID demande) {
        return jdbc.query("select identifiant, nature, etat, nature_etat, transition, version_du_cycle, avant, apres, "
                + "motif, auteur, survenue_a, consigne_a from demande_evenement where etablissement = :etablissement "
                + "and demande_id = :demande order by rang", new MapSqlParameterSource("etablissement",
                contexte.etablissement().code()).addValue("demande", demande), (ligne, rang) -> new EvenementDeDemande(
                dialecte.lireUuid(ligne, "identifiant"), EvenementDeDemande.Nature.valueOf(ligne.getString("nature")),
                ligne.getString("etat"), NatureDeDemande.valueOf(ligne.getString("nature_etat")),
                ligne.getString("transition"), ligne.getInt("version_du_cycle"),
                new EvenementDeDemande.Changement(ligne.getString("avant"), ligne.getString("apres")),
                ligne.getString("motif"), new EvenementDeDemande.Imputation(ligne.getString("auteur"),
                InstantsEnBase.lire(ligne, "survenue_a"), InstantsEnBase.lire(ligne, "consigne_a"))));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeDeService> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return jdbc.query(COLONNES + "where d.etablissement = :etablissement and d.usager_id = :usager "
                        + "order by d.recue_a desc, d.identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("usager", usager.valeur()),
                (ligne, rang) -> lire(ligne, contexte.etablissement()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DemandeDeService> file(ContexteAutorisation contexte, Critere critere, PorteeDeLecture portee,
                                       Pagination pagination) {
        MapSqlParameterSource parametres = parametres(contexte, critere.lecture(), portee)
                .addValue("service", critere.service().map(IdentifiantValeur::valeur).orElse(null))
                .addValue("territoire", critere.territoire().orElse(null))
                .addValue("taille", pagination.taillePage()).addValue("decalage", pagination.decalage());
        String filtre = OUVERTES + CATEGORIES.get(critere.categorie())
                + (critere.service().isPresent() ? "and d.service_valeur_id = :service " : "")
                + (critere.territoire().isPresent() ? "and d.code_territoire = :territoire " : "");
        Long total = jdbc.queryForObject("select count(*) from demande_service d " + filtre, parametres, Long.class);
        List<DemandeDeService> demandes = jdbc.query(COLONNES + filtre + ORDRE
                + dialecte.paginer(":taille", ":decalage"),
                parametres, (ligne, rang) -> lire(ligne, contexte.etablissement()));
        return Page.de(demandes, pagination, total == null ? 0 : total);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<CategorieDeFile, Long> compteurs(ContexteAutorisation contexte, Lecture lecture, PorteeDeLecture portee) {
        MapSqlParameterSource parametres = parametres(contexte, lecture, portee);
        Map<CategorieDeFile, Long> compteurs = new EnumMap<>(CategorieDeFile.class);
        for (CategorieDeFile categorie : CategorieDeFile.values()) {
            Long nombre = jdbc.queryForObject("select count(*) from demande_service d " + OUVERTES
                    + CATEGORIES.get(categorie), parametres, Long.class);
            compteurs.put(categorie, nombre == null ? 0 : nombre);
        }
        return compteurs;
    }

    private static MapSqlParameterSource parametres(ContexteAutorisation contexte, Lecture lecture,
                                                    PorteeDeLecture portee) {
        return new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("tous", !portee.limiteeAuxEquipes()).addValue("oui", true)
                .addValue("equipes", ouAucune(portee.equipes().stream().map(IdentifiantEquipe::valeur).toList()))
                .addValue("urgentes", ouAucune(lecture.prioritesUrgentes().stream().map(IdentifiantValeur::valeur)
                        .toList()))
                .addValue("maintenant", InstantsEnBase.versBase(lecture.maintenant()));
    }

    static List<UUID> ouAucune(Collection<UUID> identifiants) {
        return identifiants.isEmpty() ? List.of(AUCUNE) : List.copyOf(identifiants);
    }

    private static MapSqlParameterSource valeurs(DemandeDeService demande) {
        DemandeDeService.Rattachements rattachements = demande.rattachements();
        return new MapSqlParameterSource("identifiant", demande.identifiant())
                .addValue("etablissement", demande.etablissement().code())
                .addValue("usager", demande.usager().valeur())
                .addValue("service", rattachements.service().valeur())
                .addValue("programme", rattachements.programme().map(IdentifiantValeur::valeur).orElse(null),
                        java.sql.Types.OTHER)
                .addValue("territoire", rattachements.territoire().orElse(null))
                .addValue("provenance", rattachements.provenance().valeur())
                .addValue("priorite", demande.priorite().valeur()).addValue("objet", demande.objet())
                .addValue("manquants", demande.elementsManquants().orElse(null))
                .addValue("recueA", InstantsEnBase.versBase(demande.recueA()))
                .addValue("echeance", demande.echeance().map(InstantsEnBase::versBase).orElse(null),
                        java.sql.Types.TIMESTAMP)
                .addValue("equipe", demande.equipe().valeur())
                .addValue("intervenant", demande.intervenant().orElse(null))
                .addValue("etat", demande.position().etat()).addValue("nature", demande.nature().name())
                .addValue("version", demande.position().version())
                .addValue("premiereIntervention", demande.premiereInterventionA().map(InstantsEnBase::versBase)
                        .orElse(null), java.sql.Types.TIMESTAMP);
    }

    private DemandeDeService lire(ResultSet ligne, IdentifiantEtablissement etablissement) throws SQLException {
        DemandeDeService.Priorisation priorisation = new DemandeDeService.Priorisation(
                new IdentifiantValeur(dialecte.lireUuid(ligne, "priorite_valeur_id")),
                InstantsEnBase.lireFacultatif(ligne, "echeance"));
        IdentifiantEquipe equipe = new IdentifiantEquipe(dialecte.lireUuid(ligne, "equipe_id"));
        DemandeDeService.Reception reception = new DemandeDeService.Reception(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")), etablissement,
                new DemandeDeService.Rattachements(new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "programme_valeur_id")).map(IdentifiantValeur::new),
                        Optional.ofNullable(ligne.getString("code_territoire")),
                        new IdentifiantValeur(dialecte.lireUuid(ligne, "provenance_valeur_id"))),
                priorisation, ligne.getString("objet"), ligne.getString("elements_manquants"), equipe,
                InstantsEnBase.lire(ligne, "recue_a"));
        return DemandeDeService.reconstituer(reception, new DemandeDeService.EtatPersiste(priorisation, equipe,
                ligne.getString("intervenant"), ligne.getString("elements_manquants"),
                NatureDeDemande.valueOf(ligne.getString("nature")),
                new PositionDansLeCycle(ligne.getString("etat"), ligne.getInt("version_du_cycle")),
                InstantsEnBase.lireFacultatif(ligne, "premiere_intervention_a")));
    }
}
