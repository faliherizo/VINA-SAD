package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Deux saisies de terrain d'un usager, telles que le lot F (Liquibase 094, ADR-0050) les inscrit : une
 * confirmation appliquée, et une note en conflit qui garde son contenu, sa forme rejouable et sa tâche de
 * réconciliation, écartée par l'équipe (Liquibase 125, ADR-0084). Toutes nomment l'usager : la destruction ciblée
 * les efface malgré le verrou en ajout seul.
 */
final class OperationsDeTerrainDEssai {

    private OperationsDeTerrainDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        LocalDateTime saisie = LocalDateTime.of(2027, 1, 12, 14, 0);
        String insertion = "insert into operation_de_terrain (identifiant, etablissement, intervenant, "
                + "identifiant_client, nature, occurrence_id, version_attendue, saisie_a, usager_id, issue, motif, "
                + "tache_id, contenu, saisie_rejouable, recue_a) values (?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, ?, ?)";
        jdbc.update(insertion, UUID.randomUUID(), etablissement.code(), "intervenant-" + marque, UUID.randomUUID(),
                "CONFIRMATION_DE_SERVICE", UUID.randomUUID(), saisie, usager, "APPLIQUEE", null, null, null, null,
                saisie.plusHours(3));
        UUID conflit = UUID.randomUUID();
        jdbc.update(insertion, conflit, etablissement.code(), "intervenant-" + marque, UUID.randomUUID(),
                "NOTE_D_INTERVENTION", UUID.randomUUID(), saisie, usager, "EN_CONFLIT", "conflit-" + marque,
                UUID.randomUUID(), "note-" + marque, "resume=note-" + marque, saisie.plusHours(3));
        jdbc.update("insert into reconciliation_de_terrain (operation_id, etablissement, usager_id, sens, motif, "
                + "decide_par, decide_le) values (?, ?, ?, 'ECARTEE', ?, ?, ?)", conflit, etablissement.code(), usager,
                "ecartee-" + marque, "pilote-" + marque, saisie.plusHours(4));
    }
}
