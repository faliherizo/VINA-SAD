package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Lignes du lot D4 (Liquibase 100) pour les essais d'export et de destruction : un brouillon de note inscrit —
 * clos, donc verrouillé par déclencheur, ce que seule une destruction sur instruction franchit — et une version
 * de gabarit, en ajout seul.
 */
final class NotesProgressivesDEssai {

    private NotesProgressivesDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        Timestamp maintenant = Timestamp.from(Instant.now());
        // Le code et la version du gabarit vont ensemble (Liquibase 258, ck_note_brouillon_gabarit_version).
        jdbc.update("insert into note_brouillon (identifiant, etablissement, usager_id, auteur, gabarit, "
                        + "gabarit_version, ouvert_a, modifie_a, texte, statut, note_id, clos_a) "
                        + "values (?, ?, ?, ?, 'VISITE', 1, ?, ?, '', 'INSCRIT', ?, ?)",
                UUID.randomUUID(), etablissement.code(), usager, "brouillon-" + marque, maintenant, maintenant,
                UUID.randomUUID(), maintenant);
        jdbc.update("insert into gabarit_de_note (identifiant, etablissement, code, version, libelle, texte, "
                        + "applicabilite, actif, defini_par, defini_a) values (?, ?, ?, 1, ?, 'Constat :', '{}', true, 'pilote', ?)",
                UUID.randomUUID(), etablissement.code(), "VISITE-" + Integer.toHexString(marque.hashCode()),
                "gabarit-" + marque, maintenant);
    }
}
