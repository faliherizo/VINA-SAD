package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Lignes du lot A3 (Liquibase 079) pour les essais d'export et de destruction : un retrait de version
 * et une saisie finalisée — close, donc verrouillée par déclencheur, ce que seule une destruction sur
 * instruction franchit.
 */
final class FormulairesEnrichisDEssai {

    private FormulairesEnrichisDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        Timestamp maintenant = Timestamp.from(Instant.now());
        jdbc.update("insert into questionnaire_retrait (identifiant, etablissement, code_questionnaire, numero_version, "
                        + "effectif_a, consigne_a, auteur, motif) values (?, ?, ?, 1, ?, ?, ?, ?)",
                UUID.randomUUID(), etablissement.code(), "EVAL-" + Integer.toHexString(marque.hashCode()), maintenant, maintenant,
                "pilote-" + marque, "retrait-" + marque);
        jdbc.update("insert into formulaire_saisie (identifiant, etablissement, usager_id, code_formulaire, numero_version, "
                        + "auteur, contexte_intervention, ouverte_a, modifiee_a, statut, reponses, origines, fiche_id, "
                        + "close_a) values (?, ?, ?, 'EVAL', 1, ?, null, ?, ?, 'FINALISEE', ?, '{}', ?, ?)",
                UUID.randomUUID(), etablissement.code(), usager, "auteur-" + marque, maintenant, maintenant,
                "{\"NOTE\":\"saisie-" + marque + "\"}", UUID.randomUUID(), maintenant);
    }
}
