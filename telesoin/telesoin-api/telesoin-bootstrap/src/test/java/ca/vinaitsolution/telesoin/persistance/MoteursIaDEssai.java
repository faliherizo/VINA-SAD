package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Un choix de moteur d'IA (Liquibase 074, ADR-0027), pour que l'export complet et la destruction
 * s'éprouvent sur la table qui les garde.
 */
final class MoteursIaDEssai {

    private MoteursIaDEssai() {
    }

    /** Inscrit un retour aux règles locales de l'aide à l'interprétation, motivé par la marque. */
    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String marque) {
        jdbc.update("insert into choix_moteur_ia (etablissement, systeme, saisi_a, moteur, effectif_du, motif, saisi_par) "
                        + "values (?, 'interpretation', ?, 'interpretation-local', ?, ?, ?)", etablissement.code(),
                LocalDateTime.now(), LocalDate.of(2026, 1, 1), "motif-" + marque, "admin-" + marque);
    }
}
