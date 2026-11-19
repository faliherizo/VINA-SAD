package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Une ligne dans chaque table de la planification (Liquibase 086, ADR-0040), pour que l'export complet et
 * les destructions s'éprouvent sur elles : une intervention de l'usager et sa compétence requise, son
 * occurrence, un participant et l'avertissement qu'il a accepté, et une compétence reconnue à un
 * intervenant — celle-ci ne nomme aucun usager.
 *
 * <p>Les valeurs de référentiel sont insérées ici plutôt que semées : leurs clés étrangères éprouvent
 * l'ordre de la destruction.
 */
final class PlanificationDEssai {

    private PlanificationDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String ici = etablissement.code();
        UUID valeur = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'competence', ?, null, 99, true)", valeur, ici, ("COMPETENCE-" + marque).toUpperCase());
        UUID intervention = UUID.randomUUID();
        LocalDateTime planifiee = LocalDateTime.of(2027, 1, 10, 9, 0);
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, fenetre_fin, "
                + "premier_jour, frequence, intervalle, jours_semaine, nombre, creee_par, creee_a) values (?, ?, ?, ?, ?, "
                + "?, ?, ?, 45, ?, ?, ?, 'HEBDOMADAIRE', 1, '2', 1, ?, ?)", intervention, ici, UUID.randomUUID(), usager,
                valeur, valeur, valeur, "lieu-" + marque, LocalTime.of(9, 0), LocalTime.of(11, 0),
                LocalDate.of(2027, 1, 12), "planificateur-" + marque, planifiee);
        jdbc.update("insert into intervention_competence_requise (identifiant, intervention_id, etablissement, usager_id, "
                + "competence_valeur_id) values (?, ?, ?, ?, ?)", UUID.randomUUID(), intervention, ici, usager, valeur);
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, ?, ?, ?, ?, false)", occurrence,
                intervention, ici, UUID.randomUUID(), usager, LocalDate.of(2027, 1, 12),
                LocalDateTime.of(2027, 1, 12, 14, 0), LocalDateTime.of(2027, 1, 12, 14, 45));
        UUID participant = UUID.randomUUID();
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, assigne_par, assigne_a, motif_acceptation) values (?, ?, ?, ?, ?, ?, ?, ?)", participant,
                occurrence, ici, usager, "intervenant-" + marque, "planificateur-" + marque, planifiee,
                "acceptation-" + marque);
        jdbc.update("insert into avertissement_accepte (identifiant, participant_id, etablissement, usager_id, rang, "
                + "nature, periodes) values (?, ?, ?, ?, 1, 'INDISPONIBILITE', ?)", UUID.randomUUID(), participant, ici,
                usager, "2027-01-12T14:00:00Z/2027-01-12T14:45:00Z");
        jdbc.update("insert into competence_intervenant (identifiant, etablissement, intervenant, competence_valeur_id, "
                + "attribuee_par, attribuee_a) values (?, ?, ?, ?, ?, ?)", UUID.randomUUID(), ici,
                "intervenant-" + marque, valeur, "planificateur-" + marque, planifiee);
    }
}
