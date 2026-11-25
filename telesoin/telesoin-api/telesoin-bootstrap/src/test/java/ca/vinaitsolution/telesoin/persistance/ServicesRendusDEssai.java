package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Un service rendu d'un usager, tel que le lot G (Liquibase 089, ADR-0043) l'écrit : sa confirmation avec
 * une tâche réalisée et la preuve de l'appel qui l'a confirmée (Liquibase 143, ADR-0103), une correction refusée,
 * et la décision qui la refuse. Toutes ces lignes nomment
 * l'usager : la destruction ciblée les efface malgré leurs verrous en ajout seul, la destruction de fin de
 * contrat aussi.
 */
final class ServicesRendusDEssai {

    private ServicesRendusDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String ici = etablissement.code();
        UUID statut = valeur(jdbc, ici, "statut-de-realisation", "STATUT-" + marque);
        UUID service = valeur(jdbc, ici, "service-offert", "SERVICE-RENDU-" + marque);
        UUID tache = valeur(jdbc, ici, "tache-realisee", "TACHE-" + marque);
        UUID motif = valeur(jdbc, ici, "motif-de-non-realisation", "MOTIF-" + marque);
        UUID rendu = UUID.randomUUID();
        jdbc.update("insert into service_rendu (identifiant, etablissement, usager_id, equipe_id, occurrence_id, "
                + "intervention_id) values (?, ?, ?, ?, ?, ?)", rendu, ici, usager, UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID());
        UUID confirmation = UUID.randomUUID();
        LocalDateTime debut = LocalDateTime.of(2027, 1, 12, 14, 0);
        jdbc.update("insert into service_rendu_version (identifiant, service_rendu_id, etablissement, usager_id, numero, "
                + "statut_valeur_id, nature, service_valeur_id, debut, fin, duree_minutes, lieu, auteur, signee_a, "
                + "mecanisme) values (?, ?, ?, ?, 1, ?, 'REALISE', ?, ?, ?, 45, ?, ?, ?, 'APPEL_DE_CONFIRMATION')",
                confirmation, rendu, ici, usager, statut, service, debut, debut.plusMinutes(45), "lieu-" + marque,
                "intervenant-" + marque, debut.plusHours(1));
        jdbc.update("insert into service_rendu_tache (identifiant, version_id, etablissement, usager_id, tache_valeur_id) "
                + "values (?, ?, ?, ?, ?)", UUID.randomUUID(), confirmation, ici, usager, tache);
        jdbc.update("insert into preuve_de_confirmation (version_id, etablissement, usager_id, mecanisme, appele_le, "
                + "joint, interlocuteur, issue) values (?, ?, ?, 'APPEL_DE_CONFIRMATION', ?, true, 'Usager', ?)",
                confirmation, ici, usager, debut.plusMinutes(50), "appel-" + marque);
        UUID correction = UUID.randomUUID();
        jdbc.update("insert into service_rendu_version (identifiant, service_rendu_id, etablissement, usager_id, numero, "
                + "statut_valeur_id, nature, service_valeur_id, motif_valeur_id, auteur, signee_a, mecanisme, "
                + "motif_correction) values (?, ?, ?, ?, 2, ?, 'NON_REALISE', ?, ?, ?, ?, 'PAR_L_INTERVENANT', ?)",
                correction, rendu, ici, usager, statut, service, motif, "intervenant-" + marque, debut.plusHours(2),
                "correction-" + marque);
        jdbc.update("insert into decision_correction_service (identifiant, version_id, etablissement, usager_id, "
                + "approuvee, decidee_par, decidee_a, motif) values (?, ?, ?, ?, false, ?, ?, ?)", UUID.randomUUID(),
                correction, ici, usager, "pilote-" + marque, debut.plusHours(3), "refus-" + marque);
    }

    private static UUID valeur(JdbcTemplate jdbc, String ici, String type, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, true)", id, ici, type, code.toUpperCase());
        return id;
    }
}
