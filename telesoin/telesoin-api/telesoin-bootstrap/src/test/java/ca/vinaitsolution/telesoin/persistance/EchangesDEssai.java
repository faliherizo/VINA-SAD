package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Un groupe transverse d'échanges, tel que Liquibase 224 l'écrit (addenda 1, Q35; ADR-0182) : une participation close,
 * un archivage, un message en deux versions supprimé, une pièce, deux accusés, une réaction, un appel et son invitée.
 * Aucune ligne ne nomme un usager : seule la destruction de fin de contrat les efface; l'export les emporte.
 */
final class EchangesDEssai {

    private EchangesDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String marque) {
        String ici = etablissement.code();
        LocalDateTime le = LocalDateTime.of(2027, 3, 10, 14, 0);
        UUID fil = UUID.randomUUID();
        jdbc.update("insert into fil_d_echange (identifiant, etablissement, nature, nom, cree_par, cree_le) "
                + "values (?, ?, 'TRANSVERSE', ?, ?, ?)", fil, ici, "groupe-" + marque, "pilote-" + marque, le);
        UUID participation = UUID.randomUUID();
        jdbc.update("insert into participation_a_un_fil (identifiant, etablissement, fil_id, compte, role, depuis) "
                + "values (?, ?, ?, ?, 'MEMBRE', ?)", participation, ici, fil, "membre-" + marque, le);
        jdbc.update("insert into fin_de_participation_a_un_fil (participation_id, etablissement, fil_id, jusqua) "
                + "values (?, ?, ?, ?)", participation, ici, fil, le.plusHours(1));
        UUID message = UUID.randomUUID();
        jdbc.update("insert into message_d_echange (identifiant, etablissement, fil_id, auteur, envoye_le) "
                + "values (?, ?, ?, ?, ?)", message, ici, fil, "auteur-" + marque, le.plusMinutes(5));
        jdbc.update("insert into version_de_message_d_echange (message_id, numero, etablissement, texte, ecrite_le) "
                + "values (?, 1, ?, ?, ?), (?, 2, ?, ?, ?)", message, ici, "texte-" + marque, le.plusMinutes(5),
                message, ici, "corrige-" + marque, le.plusMinutes(6));
        jdbc.update("insert into piece_d_echange (identifiant, etablissement, message_id, nom, format, taille, "
                + "empreinte, verdict_antivirus) values (?, ?, ?, ?, 'PDF', 1200, ?, 'SAIN')", UUID.randomUUID(), ici, message,
                "piece-" + marque + ".pdf", "a".repeat(64));
        jdbc.update("insert into accuse_de_message_d_echange (message_id, compte, lu, etablissement, fil_id, accuse_le) "
                + "values (?, ?, false, ?, ?, ?), (?, ?, true, ?, ?, ?)", message, "lecteur-" + marque, ici, fil,
                le.plusMinutes(7), message, "lecteur-" + marque, ici, fil, le.plusMinutes(8));
        jdbc.update("insert into reaction_a_un_echange (identifiant, etablissement, fil_id, message_id, compte, "
                + "reaction, posee, geste_le) values (?, ?, ?, ?, ?, 'MERCI', true, ?)", UUID.randomUUID(), ici, fil,
                message, "reagit-" + marque, le.plusMinutes(9));
        jdbc.update("insert into suppression_de_message_d_echange (message_id, etablissement, supprime_par, supprime_le) "
                + "values (?, ?, ?, ?)", message, ici, "moderateur-" + marque, le.plusMinutes(10));
        UUID appel = UUID.randomUUID();
        jdbc.update("insert into appel_de_fil (identifiant, etablissement, fil_id, lance_par, lance_le, avec_video, etat) "
                + "values (?, ?, ?, ?, ?, true, 'SONNE')", appel, ici, fil, "appelant-" + marque, le.plusMinutes(11));
        jdbc.update("insert into invite_a_un_appel_de_fil (appel_id, compte, etablissement, etat) values (?, ?, ?, "
                + "'INVITE')", appel, "invite-" + marque, ici);
        jdbc.update("insert into archivage_de_fil_d_echange (fil_id, etablissement, archive_par, archive_le) "
                + "values (?, ?, ?, ?)", fil, ici, "archiviste-" + marque, le.plusHours(2));
    }
}
