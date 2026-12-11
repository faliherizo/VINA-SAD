package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.Caracteristiques;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.Deplacement;
import ca.vinaitsolution.telesoin.domain.planification.EcartALaRegleDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.FenetreHoraire;
import ca.vinaitsolution.telesoin.domain.planification.FrequenceDeRecurrence;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeRecurrence;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
 * Adaptateur JDBC des interventions planifiées et de leurs occurrences (critères 5.2, 5.3 et 5.8,
 * Liquibase 086). L'intervention et ses compétences requises s'écrivent une fois; l'occurrence se
 * met à jour (période, annulation); ses participants et leurs avertissements acceptés s'ajoutent, comme ses
 * déplacements et les conflits qu'ils acceptent (Liquibase 241) — la base, sur PostgreSQL, refuse de les réécrire.
 */
@Repository
public class DepotInterventionsPlanifieesJdbc implements DepotInterventionsPlanifiees {

    private static final String INTERVENTIONS = "select identifiant, equipe_id, usager_id, service_valeur_id, "
            + "mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, fenetre_fin, premier_jour, "
            + "frequence, intervalle, jours_semaine, jusqu_au, nombre, demande_service_id, plan_intervention_id, "
            + "creee_par, creee_a from intervention_planifiee ";
    private static final String OCCURRENCES = "select o.identifiant, o.intervention_id, o.equipe_id, o.usager_id, "
            + "o.jour, o.debut, o.fin, o.deplacee, o.annulee_par, o.annulee_a, o.motif_annulation, o.suspension_id "
            + "from occurrence_intervention o ";
    private static final String SEPARATEUR = ";";
    private static final String LIGNE = "\n";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotInterventionsPlanifieesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void planifier(InterventionPlanifiee intervention, List<OccurrenceDIntervention> occurrences) {
        Caracteristiques c = intervention.caracteristiques();
        Optional<RegleDeRecurrence> regle = intervention.recurrence();
        MapSqlParameterSource valeurs = new MapSqlParameterSource("identifiant", intervention.identifiant())
                .addValue("etablissement", intervention.etablissement().code())
                .addValue("equipe", intervention.equipe().valeur())
                .addValue("usager", intervention.usager().map(IdentifiantUsager::valeur).orElse(null))
                .addValue("service", c.service().valeur()).addValue("mode", c.mode().valeur())
                .addValue("priorite", c.priorite().valeur()).addValue("lieu", c.lieu())
                .addValue("duree", (int) c.duree().toMinutes()).addValue("fenetreDebut", c.fenetre().debut())
                .addValue("fenetreFin", c.fenetre().fin()).addValue("premierJour", intervention.premierJour())
                .addValue("frequence", regle.map(r -> r.frequence().name()).orElse(null))
                .addValue("intervalle", regle.map(RegleDeRecurrence::intervalle).orElse(null))
                .addValue("jours", regle.map(r -> r.jours().isEmpty() ? null : r.jours().stream().sorted()
                        .map(jour -> String.valueOf(jour.getValue())).collect(Collectors.joining(","))).orElse(null))
                .addValue("jusquAu", regle.map(RegleDeRecurrence::jusquAu).orElse(null))
                .addValue("nombre", regle.map(RegleDeRecurrence::nombre).orElse(null))
                .addValue("demande", intervention.rattachement().demande().orElse(null))
                .addValue("plan", intervention.rattachement().plan().orElse(null))
                .addValue("creeePar", intervention.creeePar())
                .addValue("creeeA", InstantsEnBase.versBase(intervention.creeeA()));
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, frequence, intervalle, jours_semaine, jusqu_au, nombre, "
                + "demande_service_id, plan_intervention_id, creee_par, creee_a) values (:identifiant, :etablissement, "
                + ":equipe, :usager, :service, :mode, :priorite, :lieu, :duree, :fenetreDebut, :fenetreFin, "
                + ":premierJour, :frequence, :intervalle, :jours, :jusquAu, :nombre, :demande, :plan, :creeePar, "
                + ":creeeA)", valeurs);
        for (IdentifiantValeur competence : c.competencesRequises()) {
            jdbc.update("insert into intervention_competence_requise (identifiant, intervention_id, etablissement, "
                    + "usager_id, competence_valeur_id) values (:ligne, :identifiant, :etablissement, :usager, "
                    + ":competence)", new MapSqlParameterSource(valeurs.getValues()).addValue("ligne", UUID.randomUUID())
                    .addValue("competence", competence.valeur()));
        }
        occurrences.forEach(this::inserer);
    }

    private void inserer(OccurrenceDIntervention occurrence) {
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (:identifiant, :intervention, :etablissement, :equipe, "
                + ":usager, :jour, :debut, :fin, :deplacee)", etat(occurrence)
                .addValue("intervention", occurrence.intervention())
                .addValue("equipe", occurrence.equipe().valeur())
                .addValue("usager", occurrence.usager().map(IdentifiantUsager::valeur).orElse(null)));
        ajouterLesParticipants(occurrence);
    }

    @Override
    @Transactional
    public void enregistrer(OccurrenceDIntervention occurrence) {
        jdbc.update("update occurrence_intervention set jour = :jour, debut = :debut, fin = :fin, deplacee = :deplacee, "
                + "annulee_par = :annuleePar, annulee_a = :annuleeA, motif_annulation = :motifAnnulation, "
                + "suspension_id = :suspension where identifiant = :identifiant and etablissement = :etablissement",
                etat(occurrence).addValue("suspension", occurrence.suspension()));
        ajouterLesParticipants(occurrence);
        ajouterLesRetraits(occurrence);
    }

    @Override
    @Transactional
    public void deplacer(OccurrenceDIntervention deplacee, Deplacement deplacement) {
        enregistrer(deplacee);
        UUID ligne = UUID.randomUUID();
        MapSqlParameterSource cle = new MapSqlParameterSource("etablissement", deplacee.etablissement().code())
                .addValue("usager", deplacee.usager().map(IdentifiantUsager::valeur).orElse(null));
        jdbc.update("insert into deplacement_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "debut_quitte, fin_quittee, nouveau_debut, nouvelle_fin, deplace_par, deplace_a, motif_acceptation) "
                + "values (:ligne, :occurrence, :etablissement, :usager, :debutQuitte, :finQuittee, :nouveauDebut, "
                + ":nouvelleFin, :par, :le, :motif)", new MapSqlParameterSource(cle.getValues())
                .addValue("ligne", ligne).addValue("occurrence", deplacee.identifiant())
                .addValue("debutQuitte", InstantsEnBase.versBase(deplacement.de().debut()))
                .addValue("finQuittee", InstantsEnBase.versBase(deplacement.de().fin()))
                .addValue("nouveauDebut", InstantsEnBase.versBase(deplacement.vers().debut()))
                .addValue("nouvelleFin", InstantsEnBase.versBase(deplacement.vers().fin()))
                .addValue("par", deplacement.deplacePar())
                .addValue("le", InstantsEnBase.versBase(deplacement.deplaceA()))
                .addValue("motif", deplacement.motifDAcceptation()));
        ajouterLesConflitsAcceptes(ligne, cle, deplacement.conflitsAcceptes());
    }

    /** Les conflits qu'un déplacement accepte ou lève, dans l'ordre du contrôle, avec leur intervenant (ADR-0184). */
    private void ajouterLesConflitsAcceptes(UUID deplacement, MapSqlParameterSource cle, List<Conflit> conflits) {
        int rang = 0;
        for (Conflit conflit : conflits) {
            jdbc.update("insert into conflit_accepte_au_deplacement (identifiant, deplacement_id, etablissement, "
                    + "usager_id, rang, intervenant, nature, gravite, periodes, competences, consignes, ecarts) values "
                    + "(:identifiant, :deplacement, :etablissement, :usager, :rang, :intervenant, :nature, :gravite, "
                    + ":periodes, :competences, :consignes, :ecarts)", preuve(conflit, cle)
                    .addValue("identifiant", UUID.randomUUID()).addValue("deplacement", deplacement)
                    .addValue("rang", ++rang).addValue("intervenant", conflit.intervenant()));
        }
    }

    /** Les retraits que la base n'a pas encore (Liquibase 090, ADR-0044) : un retrait ne se réécrit jamais. */
    private void ajouterLesRetraits(OccurrenceDIntervention occurrence) {
        if (occurrence.retraits().isEmpty()) {
            return;
        }
        MapSqlParameterSource cle = new MapSqlParameterSource("occurrence", occurrence.identifiant())
                .addValue("etablissement", occurrence.etablissement().code())
                .addValue("usager", occurrence.usager().map(IdentifiantUsager::valeur).orElse(null));
        Set<String> inscrits = Set.copyOf(jdbc.queryForList("select intervenant from retrait_participant "
                + "where occurrence_id = :occurrence and etablissement = :etablissement", cle, String.class));
        occurrence.retraits().stream().filter(retrait -> !inscrits.contains(retrait.intervenant())).forEach(retrait ->
                jdbc.update("insert into retrait_participant (identifiant, occurrence_id, etablissement, usager_id, "
                        + "intervenant, remplacant, motif_valeur_id, precision_motif, retire_par, retire_a, transfert_id) "
                        + "values (:ligne, :occurrence, :etablissement, :usager, :intervenant, :remplacant, :motif, "
                        + ":precision, :par, :le, :transfert)", new MapSqlParameterSource(cle.getValues())
                        .addValue("ligne", UUID.randomUUID()).addValue("intervenant", retrait.intervenant())
                        .addValue("remplacant", retrait.remplacant())
                        .addValue("motif", retrait.motif().motif().valeur())
                        .addValue("precision", retrait.motif().precision().orElse(null))
                        .addValue("par", retrait.par()).addValue("le", InstantsEnBase.versBase(retrait.le()))
                        .addValue("transfert", retrait.transfert().orElse(null))));
    }

    private static MapSqlParameterSource etat(OccurrenceDIntervention occurrence) {
        Optional<Annulation> annulation = occurrence.annulationEventuelle();
        return new MapSqlParameterSource("identifiant", occurrence.identifiant())
                .addValue("etablissement", occurrence.etablissement().code())
                .addValue("jour", occurrence.jour())
                .addValue("debut", InstantsEnBase.versBase(occurrence.periode().debut()))
                .addValue("fin", InstantsEnBase.versBase(occurrence.periode().fin()))
                .addValue("deplacee", occurrence.deplacee())
                .addValue("annuleePar", annulation.map(Annulation::par).orElse(null))
                .addValue("annuleeA", annulation.map(a -> InstantsEnBase.versBase(a.le())).orElse(null))
                .addValue("motifAnnulation", annulation.map(Annulation::motif).orElse(null));
    }

    /** Les participants que la base n'a pas encore : un participant ne se réécrit jamais. */
    private void ajouterLesParticipants(OccurrenceDIntervention occurrence) {
        MapSqlParameterSource cle = new MapSqlParameterSource("occurrence", occurrence.identifiant())
                .addValue("etablissement", occurrence.etablissement().code())
                .addValue("usager", occurrence.usager().map(IdentifiantUsager::valeur).orElse(null));
        Set<String> presents = Set.copyOf(jdbc.queryForList("select intervenant from participant_occurrence "
                + "where occurrence_id = :occurrence and etablissement = :etablissement", cle, String.class));
        for (Participant participant : occurrence.participants()) {
            if (presents.contains(participant.intervenant())) {
                continue;
            }
            UUID ligne = UUID.randomUUID();
            jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                    + "intervenant, assigne_par, assigne_a, motif_acceptation) values (:ligne, :occurrence, "
                    + ":etablissement, :usager, :intervenant, :assignePar, :assigneA, :motif)",
                    new MapSqlParameterSource(cle.getValues()).addValue("ligne", ligne)
                            .addValue("intervenant", participant.intervenant())
                            .addValue("assignePar", participant.assignePar())
                            .addValue("assigneA", InstantsEnBase.versBase(participant.assigneA()))
                            .addValue("motif", participant.motifDAcceptation()));
            int rang = 0;
            for (Conflit conflit : participant.avertissementsAcceptes()) {
                jdbc.update("insert into avertissement_accepte (identifiant, participant_id, etablissement, usager_id, "
                        + "rang, nature, gravite, periodes, competences, consignes, ecarts) values (:identifiant, "
                        + ":participant, :etablissement, :usager, :rang, :nature, :gravite, :periodes, :competences, "
                        + ":consignes, :ecarts)", preuve(conflit, cle).addValue("identifiant", UUID.randomUUID())
                        .addValue("participant", ligne).addValue("rang", ++rang));
            }
        }
    }

    /**
     * La nature, la gravité et la preuve d'un conflit accepté, telles que les gardent {@code avertissement_accepte}
     * et {@code conflit_accepte_au_deplacement} : périodes, compétences, consignes, écarts.
     */
    private static MapSqlParameterSource preuve(Conflit conflit, MapSqlParameterSource cle) {
        return new MapSqlParameterSource(cle.getValues())
                .addValue("nature", conflit.nature().name())
                .addValue("gravite", conflit.gravite().name())
                .addValue("periodes", texteOuRien(conflit.periodes().stream()
                        .map(periode -> periode.debut() + "/" + periode.fin()).toList()))
                .addValue("competences", texteOuRien(conflit.competences().stream()
                        .map(competence -> competence.valeur().toString()).sorted().toList()))
                .addValue("consignes", conflit.consignes().isEmpty() ? null : String.join(LIGNE, conflit.consignes()))
                .addValue("ecarts", texteOuRien(conflit.ecarts().stream()
                        .map(DepotInterventionsPlanifieesJdbc::ecartEnBase).toList()));
    }

    /** « HEURES_PAR_JOUR|480|510|2026-11-24 » : la règle, la limite et le constaté en minutes, le jour (US-583). */
    private static String ecartEnBase(EcartALaRegleDeTravail ecart) {
        return String.join("|", ecart.regle().name(), Long.toString(ecart.limite().toMinutes()),
                Long.toString(ecart.constate().toMinutes()), ecart.jour().toString());
    }

    private static List<EcartALaRegleDeTravail> ecarts(String texte) {
        if (texte == null) {
            return List.of();
        }
        return Arrays.stream(texte.split(SEPARATEUR)).map(ecart -> ecart.split("\\|"))
                .map(parties -> new EcartALaRegleDeTravail(RegleDeTravail.valueOf(parties[0]),
                        java.time.Duration.ofMinutes(Long.parseLong(parties[1])),
                        java.time.Duration.ofMinutes(Long.parseLong(parties[2])), java.time.LocalDate.parse(parties[3])))
                .toList();
    }

    private static String texteOuRien(List<String> parties) {
        return parties.isEmpty() ? null : String.join(SEPARATEUR, parties);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InterventionPlanifiee> intervention(ContexteAutorisation contexte, UUID identifiant) {
        return interventions(contexte, List.of(identifiant)).values().stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, InterventionPlanifiee> interventions(ContexteAutorisation contexte, Collection<UUID> identifiants) {
        if (identifiants.isEmpty()) {
            return Map.of();
        }
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("identifiants", identifiants);
        Map<UUID, Set<IdentifiantValeur>> requises = new HashMap<>();
        jdbc.query("select intervention_id, competence_valeur_id from intervention_competence_requise "
                + "where etablissement = :etablissement and intervention_id in (:identifiants)", parametres, ligne -> {
                    requises.computeIfAbsent(dialecte.lireUuid(ligne, "intervention_id"), cle -> new java.util.HashSet<>())
                            .add(new IdentifiantValeur(dialecte.lireUuid(ligne, "competence_valeur_id")));
                });
        Map<UUID, InterventionPlanifiee> resultat = new LinkedHashMap<>();
        jdbc.query(INTERVENTIONS + "where etablissement = :etablissement and identifiant in (:identifiants)",
                parametres, ligne -> {
                    InterventionPlanifiee lue = intervention(contexte, ligne, requises);
                    resultat.put(lue.identifiant(), lue);
                });
        return resultat;
    }

    private InterventionPlanifiee intervention(ContexteAutorisation contexte, ResultSet ligne,
                                                      Map<UUID, Set<IdentifiantValeur>> requises) throws SQLException {
        UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
        Caracteristiques caracteristiques = new Caracteristiques(valeur(ligne, "service_valeur_id"),
                valeur(ligne, "mode_valeur_id"), valeur(ligne, "priorite_valeur_id"), ligne.getString("lieu"),
                Duration.ofMinutes(ligne.getInt("duree_minutes")),
                new FenetreHoraire(ligne.getObject("fenetre_debut", LocalTime.class),
                        ligne.getObject("fenetre_fin", LocalTime.class)),
                requises.getOrDefault(identifiant, Set.of()));
        return new InterventionPlanifiee(identifiant, contexte.etablissement(),
                new IdentifiantEquipe(dialecte.lireUuid(ligne, "equipe_id")), usager(ligne), caracteristiques,
                ligne.getObject("premier_jour", LocalDate.class), regle(ligne),
                new InterventionPlanifiee.Rattachement(
                        Optional.ofNullable(dialecte.lireUuid(ligne, "demande_service_id")), Optional.ofNullable(dialecte.lireUuid(ligne, "plan_intervention_id"))),
                ligne.getString("creee_par"), InstantsEnBase.lire(ligne, "creee_a"));
    }

    private static Optional<RegleDeRecurrence> regle(ResultSet ligne) throws SQLException {
        String frequence = ligne.getString("frequence");
        if (frequence == null) {
            return Optional.empty();
        }
        String jours = ligne.getString("jours_semaine");
        Set<DayOfWeek> semaine = jours == null ? Set.of() : Arrays.stream(jours.split(","))
                .map(jour -> DayOfWeek.of(Integer.parseInt(jour))).collect(Collectors.toSet());
        return Optional.of(new RegleDeRecurrence(FrequenceDeRecurrence.valueOf(frequence), ligne.getInt("intervalle"),
                semaine, ligne.getObject("jusqu_au", LocalDate.class), ligne.getObject("nombre", Integer.class)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OccurrenceDIntervention> occurrence(ContexteAutorisation contexte, UUID identifiant) {
        return occurrences(contexte, "where o.etablissement = :etablissement and o.identifiant = :identifiant",
                new MapSqlParameterSource("identifiant", identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Deplacement> deplacementsDe(ContexteAutorisation contexte, UUID occurrence) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("occurrence", occurrence);
        Map<UUID, List<Conflit>> conflits = new HashMap<>();
        jdbc.query("select c.deplacement_id, c.intervenant, c.nature, c.gravite, c.periodes, c.competences, "
                + "c.consignes, c.ecarts from conflit_accepte_au_deplacement c join deplacement_occurrence d "
                + "on d.identifiant = c.deplacement_id and d.etablissement = c.etablissement "
                + "where c.etablissement = :etablissement and d.occurrence_id = :occurrence order by c.rang",
                parametres, ligne -> {
                    conflits.computeIfAbsent(dialecte.lireUuid(ligne, "deplacement_id"), cle -> new ArrayList<>())
                            .add(new Conflit(ligne.getString("intervenant"),
                                    NatureDeConflit.valueOf(ligne.getString("nature")),
                                    GraviteDeConflit.valueOf(ligne.getString("gravite")),
                                    periodes(ligne.getString("periodes")), competences(ligne.getString("competences")),
                                    consignes(ligne.getString("consignes")), ecarts(ligne.getString("ecarts"))));
                });
        return jdbc.query("select identifiant, debut_quitte, fin_quittee, nouveau_debut, nouvelle_fin, deplace_par, "
                + "deplace_a, motif_acceptation from deplacement_occurrence where etablissement = :etablissement "
                + "and occurrence_id = :occurrence order by deplace_a, identifiant", parametres,
                (ligne, rang) -> new Deplacement(
                        new Intervalle(InstantsEnBase.lire(ligne, "debut_quitte"),
                                InstantsEnBase.lire(ligne, "fin_quittee")),
                        new Intervalle(InstantsEnBase.lire(ligne, "nouveau_debut"),
                                InstantsEnBase.lire(ligne, "nouvelle_fin")),
                        ligne.getString("deplace_par"), InstantsEnBase.lire(ligne, "deplace_a"),
                        ligne.getString("motif_acceptation"),
                        conflits.getOrDefault(dialecte.lireUuid(ligne, "identifiant"), List.of())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OccurrenceDIntervention> occurrencesDe(ContexteAutorisation contexte, UUID intervention) {
        return occurrences(contexte, "where o.etablissement = :etablissement and o.intervention_id = :intervention",
                new MapSqlParameterSource("intervention", intervention));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OccurrenceDIntervention> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return occurrences(contexte, "where o.etablissement = :etablissement and o.usager_id = :usager",
                new MapSqlParameterSource("usager", usager.valeur()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OccurrenceDIntervention> deParticipants(ContexteAutorisation contexte, Collection<String> intervenants,
                                                        Intervalle periode) {
        if (intervenants.isEmpty()) {
            return List.of();
        }
        // Un participant remplacé n'y participe plus (ADR-0044) : son agenda ne montre plus l'occurrence.
        return occurrences(contexte, "where o.etablissement = :etablissement and o.debut < :fin and o.fin > :debut "
                + "and o.identifiant in (select p.occurrence_id from participant_occurrence p where p.etablissement "
                + "= :etablissement and p.intervenant in (:intervenants) and not exists (select 1 from "
                + "retrait_participant r where r.occurrence_id = p.occurrence_id and r.intervenant = p.intervenant))",
                periode(periode)
                .addValue("intervenants", intervenants));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OccurrenceDIntervention> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                                                   Intervalle periode) {
        return occurrences(contexte, "where o.etablissement = :etablissement and o.equipe_id = :equipe "
                + "and o.debut < :fin and o.fin > :debut", periode(periode).addValue("equipe", equipe.valeur()));
    }

    private static MapSqlParameterSource periode(Intervalle periode) {
        return new MapSqlParameterSource("debut", InstantsEnBase.versBase(periode.debut()))
                .addValue("fin", InstantsEnBase.versBase(periode.fin()));
    }

    /** Les occurrences choisies, avec leurs participants et leurs avertissements, lus en deux requêtes de plus. */
    private List<OccurrenceDIntervention> occurrences(ContexteAutorisation contexte, String clause,
                                                      MapSqlParameterSource parametres) {
        parametres.addValue("etablissement", contexte.etablissement().code());
        List<OccurrenceLue> lues = jdbc.query(OCCURRENCES + clause + " order by o.debut, o.identifiant", parametres,
                (ligne, rang) -> new OccurrenceLue(dialecte.lireUuid(ligne, "identifiant"),
                        dialecte.lireUuid(ligne, "intervention_id"),
                        new IdentifiantEquipe(dialecte.lireUuid(ligne, "equipe_id")), usager(ligne),
                        ligne.getObject("jour", LocalDate.class),
                        new Intervalle(InstantsEnBase.lire(ligne, "debut"), InstantsEnBase.lire(ligne, "fin")),
                        ligne.getBoolean("deplacee"), annulation(ligne), dialecte.lireUuid(ligne, "suspension_id")));
        if (lues.isEmpty()) {
            return List.of();
        }
        List<UUID> identifiants = lues.stream().map(OccurrenceLue::identifiant).toList();
        Map<UUID, List<Participant>> participants = participants(contexte, identifiants);
        Map<UUID, List<Retrait>> retraits = retraits(contexte, identifiants);
        return lues.stream().map(lue -> {
            List<Retrait> siens = retraits.getOrDefault(lue.identifiant(), List.of());
            Set<String> retires = siens.stream().map(Retrait::intervenant).collect(Collectors.toSet());
            return new OccurrenceDIntervention(lue.identifiant(), lue.intervention(), contexte.etablissement(),
                    lue.equipe(), lue.usager(), lue.jour(), lue.periode(), lue.deplacee(), lue.annulation(),
                    participants.getOrDefault(lue.identifiant(), List.of()).stream()
                            .filter(participant -> !retires.contains(participant.intervenant())).toList(),
                    lue.suspension(), siens);
        }).toList();
    }

    private record OccurrenceLue(UUID identifiant, UUID intervention, IdentifiantEquipe equipe,
                                 Optional<IdentifiantUsager> usager, LocalDate jour, Intervalle periode,
                                 boolean deplacee, Annulation annulation, UUID suspension) {
    }

    /** Les participants remplacés de ces occurrences, dans l'ordre de leur retrait (ADR-0044). */
    private Map<UUID, List<Retrait>> retraits(ContexteAutorisation contexte, List<UUID> occurrences) {
        Map<UUID, List<Retrait>> resultat = new HashMap<>();
        jdbc.query("select occurrence_id, intervenant, remplacant, motif_valeur_id, precision_motif, retire_par, "
                + "retire_a, transfert_id from retrait_participant where etablissement = :etablissement "
                + "and occurrence_id in (:occurrences) order by retire_a, intervenant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("occurrences", occurrences), ligne -> {
                    resultat.computeIfAbsent(dialecte.lireUuid(ligne, "occurrence_id"), cle -> new ArrayList<>())
                            .add(new Retrait(ligne.getString("intervenant"), ligne.getString("remplacant"),
                                    MotifDeChangement.de(valeur(ligne, "motif_valeur_id"),
                                            ligne.getString("precision_motif")),
                                    ligne.getString("retire_par"), InstantsEnBase.lire(ligne, "retire_a"),
                                    Optional.ofNullable(dialecte.lireUuid(ligne, "transfert_id"))));
                });
        return resultat;
    }

    private record ParticipantLu(UUID ligne, UUID occurrence, String intervenant, String assignePar, Instant assigneA,
                                 String motif) {
    }

    private Map<UUID, List<Participant>> participants(ContexteAutorisation contexte, List<UUID> occurrences) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("occurrences", occurrences);
        List<ParticipantLu> lus = jdbc.query("select identifiant, occurrence_id, intervenant, assigne_par, assigne_a, "
                + "motif_acceptation from participant_occurrence where etablissement = :etablissement "
                + "and occurrence_id in (:occurrences) order by assigne_a, intervenant", parametres,
                (ligne, rang) -> new ParticipantLu(dialecte.lireUuid(ligne, "identifiant"),
                        dialecte.lireUuid(ligne, "occurrence_id"), ligne.getString("intervenant"),
                        ligne.getString("assigne_par"), InstantsEnBase.lire(ligne, "assigne_a"),
                        ligne.getString("motif_acceptation")));
        Map<UUID, List<Conflit>> avertissements = new HashMap<>();
        if (!lus.isEmpty()) {
            jdbc.query("select participant_id, nature, gravite, periodes, competences, consignes, ecarts "
                    + "from avertissement_accepte "
                    + "where etablissement = :etablissement and participant_id in (:participants) order by rang",
                    new MapSqlParameterSource(parametres.getValues()).addValue("participants",
                            lus.stream().map(ParticipantLu::ligne).toList()), ligne -> {
                        UUID participant = dialecte.lireUuid(ligne, "participant_id");
                        String intervenant = lus.stream().filter(lu -> lu.ligne().equals(participant)).findFirst()
                                .orElseThrow().intervenant();
                        avertissements.computeIfAbsent(participant, cle -> new ArrayList<>()).add(new Conflit(
                                intervenant, NatureDeConflit.valueOf(ligne.getString("nature")),
                                GraviteDeConflit.valueOf(ligne.getString("gravite")),
                                periodes(ligne.getString("periodes")),
                                competences(ligne.getString("competences")), consignes(ligne.getString("consignes")),
                                ecarts(ligne.getString("ecarts"))));
                    });
        }
        Map<UUID, List<Participant>> resultat = new HashMap<>();
        for (ParticipantLu lu : lus) {
            resultat.computeIfAbsent(lu.occurrence(), cle -> new ArrayList<>()).add(new Participant(lu.intervenant(),
                    lu.assignePar(), lu.assigneA(), lu.motif(), avertissements.getOrDefault(lu.ligne(), List.of())));
        }
        return resultat;
    }

    private static List<Intervalle> periodes(String texte) {
        if (texte == null) {
            return List.of();
        }
        return Arrays.stream(texte.split(SEPARATEUR)).map(periode -> periode.split("/"))
                .map(bornes -> new Intervalle(Instant.parse(bornes[0]), Instant.parse(bornes[1]))).toList();
    }

    /** Les consignes en cause, une par ligne : leur texte, ramené sur une ligne, peut contenir des points-virgules. */
    private static List<String> consignes(String texte) {
        return texte == null ? List.of() : List.of(texte.split(LIGNE));
    }

    private static Set<IdentifiantValeur> competences(String texte) {
        if (texte == null) {
            return Set.of();
        }
        return Arrays.stream(texte.split(SEPARATEUR)).map(UUID::fromString).map(IdentifiantValeur::new)
                .collect(Collectors.toSet());
    }

    private IdentifiantValeur valeur(ResultSet ligne, String colonne) throws SQLException {
        return new IdentifiantValeur(dialecte.lireUuid(ligne, colonne));
    }

    private Optional<IdentifiantUsager> usager(ResultSet ligne) throws SQLException {
        return Optional.ofNullable(dialecte.lireUuid(ligne, "usager_id")).map(IdentifiantUsager::new);
    }

    private static Annulation annulation(ResultSet ligne) throws SQLException {
        String par = ligne.getString("annulee_par");
        return par == null ? null : new Annulation(par, InstantsEnBase.lire(ligne, "annulee_a"),
                ligne.getString("motif_annulation"));
    }
}
