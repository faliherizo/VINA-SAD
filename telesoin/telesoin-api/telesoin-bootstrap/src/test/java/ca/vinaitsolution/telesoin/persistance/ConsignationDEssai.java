package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Une ligne dans chaque table des lots D2 (Liquibase 085, ADR-0039) et D3 (Liquibase 099, ADR-0056), pour que
 * l'export complet et les destructions s'éprouvent sur elles : une règle et son champ, un mouvement de champ
 * d'exercice, une note et son addenda, deux fiches et la correction qui les lie, le ciblage d'un type de plan
 * et son code.
 *
 * <p>Les valeurs de référentiel sont insérées ici plutôt que semées : leur clé étrangère éprouve l'ordre de
 * la destruction.
 */
final class ConsignationDEssai {

    private ConsignationDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String ici = etablissement.code();
        LocalDateTime le = LocalDateTime.of(2027, 1, 10, 9, 0);
        UUID champ = valeur(jdbc, etablissement, "profession", "CHAMP-" + marque);
        UUID type = valeur(jdbc, etablissement, "type-d-intervention", "TYPE-" + marque);
        UUID regle = UUID.randomUUID();
        jdbc.update("insert into regle_de_consignation (identifiant, etablissement, nature, reference, "
                + "motif_correction_exige, definie_par, definie_a) values (?, ?, 'TYPE_DE_NOTE', ?, true, ?, ?)",
                regle, ici, type.toString(), "regle-" + marque, le);
        jdbc.update("insert into regle_de_consignation_champ (regle_id, etablissement, champ_valeur_id) values (?, ?, ?)",
                regle, ici, champ);
        jdbc.update("insert into champ_d_exercice_mouvement (identifiant, etablissement, compte, champ_valeur_id, "
                + "attribution, inscrit_par, inscrit_a, rang) values (?, ?, ?, ?, true, ?, ?, 1)", UUID.randomUUID(), ici,
                "compte-" + marque, champ, "admin-" + marque, le);
        UUID note = UUID.randomUUID();
        jdbc.update("insert into note_intervention (identifiant, usager_id, etablissement, type_valeur_id, resume, "
                + "duree_minutes, auteur, realisee_a, consignee_a) values (?, ?, ?, ?, ?, 10, 'essai', ?, ?)", note,
                usager, ici, type, "note-" + marque, le, le);
        jdbc.update("insert into note_intervention_addenda (identifiant, etablissement, usager_id, note_id, texte, auteur, "
                + "consigne_a) values (?, ?, ?, ?, ?, 'essai', ?)", UUID.randomUUID(), ici, usager, note,
                "addenda-" + marque, le);
        UUID corrigee = fiche(jdbc, etablissement, usager, le);
        UUID corrective = fiche(jdbc, etablissement, usager, le.plusHours(1));
        jdbc.update("insert into fiche_correction (identifiant, etablissement, usager_id, fiche_corrigee, fiche_corrective, "
                + "motif, auteur, consignee_a) values (?, ?, ?, ?, ?, ?, 'essai', ?)", UUID.randomUUID(), ici, usager,
                corrigee, corrective, "correction-" + marque, le.plusHours(1));
        // Lot D3 (099) : le ciblage d'un type de plan et son code, effacés avec l'établissement seulement.
        UUID typeDePlan = valeur(jdbc, etablissement, "type-de-plan", "PLAN-" + marque);
        UUID ciblage = UUID.randomUUID();
        jdbc.update("insert into type_de_plan_ciblage (identifiant, etablissement, type_valeur_id, defini_par, defini_a) "
                + "values (?, ?, ?, ?, ?)", ciblage, ici, typeDePlan, "pilote-" + marque, le);
        jdbc.update("insert into type_de_plan_ciblage_code (ciblage_id, etablissement, dimension, code) "
                + "values (?, ?, 'professions', ?)", ciblage, ici, "CODE-" + marque);
    }

    private static UUID fiche(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager,
                              LocalDateTime le) {
        UUID fiche = UUID.randomUUID();
        jdbc.update("insert into reponse_questionnaire (id, usager_id, etablissement, code_questionnaire, "
                + "numero_version, repondue_a, auteur, mode_collecte) values (?, ?, ?, 'EVAL-D2', 1, ?, 'essai', "
                + "'SAISIE_INTERVENANT')", fiche, usager, etablissement.code(), le);
        return fiche;
    }

    private static UUID valeur(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String type, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, true)", id, etablissement.code(), type,
                code.toUpperCase().replaceAll("[^A-Z0-9_]", "_"));
        return id;
    }
}
