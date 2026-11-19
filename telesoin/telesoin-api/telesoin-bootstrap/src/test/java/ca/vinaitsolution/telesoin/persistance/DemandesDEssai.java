package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Une ligne dans chaque table des demandes de services (Liquibase 076, ADR-0029), pour que l'export
 * complet et la destruction s'éprouvent sur elles : une demande et son historique, une orientation
 * répondue et son commentaire, une inscription en liste d'attente et son historique de priorités.
 *
 * <p>Les valeurs de référentiel sont insérées ici plutôt que semées : leur clé étrangère éprouve l'ordre
 * de la destruction.
 */
final class DemandesDEssai {


    private DemandesDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String ici = etablissement.code();
        UUID service = valeur(jdbc, etablissement, "service-offert", "SERVICE-DEMANDE-" + marque);
        UUID provenance = valeur(jdbc, etablissement, "provenance-de-demande", "PROVENANCE-" + marque);
        UUID priorite = valeur(jdbc, etablissement, "priorite-de-demande", "PRIORITE-" + marque);
        UUID demande = UUID.randomUUID();
        UUID equipe = UUID.randomUUID();
        LocalDateTime recue = LocalDateTime.of(2027, 1, 10, 9, 0);
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, version_du_cycle) "
                + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, 'RECUE', 'NOUVELLE', 1)", demande, ici, usager, service,
                provenance, priorite, "objet-" + marque, recue, equipe);
        jdbc.update("insert into demande_evenement (identifiant, demande_id, rang, etablissement, usager_id, nature, "
                + "etat, nature_etat, version_du_cycle, auteur, survenue_a, consigne_a) values (?, ?, 1, ?, ?, "
                + "'RECEPTION', 'RECUE', 'NOUVELLE', 1, ?, ?, ?)", UUID.randomUUID(), demande, ici, usager,
                "auteur-" + marque, recue, recue);
        UUID orientation = UUID.randomUUID();
        jdbc.update("insert into demande_orientation (identifiant, demande_id, etablissement, usager_id, "
                + "equipe_emettrice, destinataire_type, destinataire_equipe, motif, proposee_par, proposee_a, statut, "
                + "repondue_par, repondue_a, motif_reponse) values (?, ?, ?, ?, ?, 'EQUIPE', ?, ?, ?, ?, 'REFUSEE', "
                + "?, ?, ?)", orientation, demande, ici, usager, equipe, UUID.randomUUID(), "orientation-" + marque,
                "auteur-" + marque, recue, "auteur-" + marque, recue.plusHours(1), "refus-" + marque);
        jdbc.update("insert into demande_orientation_commentaire (identifiant, orientation_id, etablissement, "
                + "usager_id, auteur, ecrit_a, texte) values (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), orientation,
                ici, usager, "auteur-" + marque, recue, "commentaire-" + marque);
        UUID inscription = UUID.randomUUID();
        jdbc.update("insert into liste_attente_inscription (identifiant, demande_id, etablissement, usager_id, "
                + "service_valeur_id, equipe_id, priorite_valeur_id, inscrite_a, inscrite_par) values (?, ?, ?, ?, ?, "
                + "?, ?, ?, ?)", inscription, demande, ici, usager, service, equipe, priorite, recue, "auteur-" + marque);
        jdbc.update("insert into liste_attente_priorite (identifiant, inscription_id, rang, etablissement, usager_id, "
                + "apres_valeur_id, auteur, survenu_a) values (?, ?, 1, ?, ?, ?, ?, ?)", UUID.randomUUID(), inscription,
                ici, usager, priorite, "auteur-" + marque, recue);
    }

    private static UUID valeur(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String type, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, true)", id, etablissement.code(), type, code.toUpperCase());
        return id;
    }
}
