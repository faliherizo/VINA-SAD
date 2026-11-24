package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Le dossier d'un usager archivé, tel que le critère 16.19 (Liquibase 132, ADR-0092) l'écrit : la proposition
 * d'épuration qui l'a ordonné, et la marque d'archive qui nomme l'usager. La marque part avec l'usager malgré son
 * verrou en ajout seul; la proposition, preuve de la décision, reste jusqu'à la fin du contrat.
 */
final class ArchivesDEssai {

    private ArchivesDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String ici = etablissement.code();
        UUID proposition = UUID.randomUUID();
        LocalDateTime le = LocalDateTime.of(2027, 3, 1, 10, 0);
        jdbc.update("insert into proposition_d_epuration (identifiant, etablissement, proposee_par, proposee_a) "
                + "values (?, ?, 'ordonnanceur', ?)", proposition, ici, le);
        jdbc.update("insert into element_archive (identifiant, etablissement, usager_id, proposition, rang, "
                + "nom_du_fichier, format, taille, empreinte, chiffre_pour, archive_par, archive_le) values (?, ?, ?, ?, "
                + "1, ?, 'ARCHIVE', 42, ?, null, ?, ?)", UUID.randomUUID(), ici, usager, proposition,
                "dossier-" + marque + ".zip", "d".repeat(64), "admin-" + marque, le.plusDays(1));
    }
}
