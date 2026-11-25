package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Un format d'import des factures, son essai et sa mise en vigueur, tels que l'ADR-0110 (Liquibase 146) les écrit. Ils
 * ne nomment aucun usager : seule la destruction de fin de contrat les efface.
 */
final class FormatsDeFactureDEssai {

    private FormatsDeFactureDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String marque) {
        String ici = etablissement.code();
        LocalDateTime le = LocalDateTime.of(2027, 1, 12, 14, 0);
        UUID format = UUID.randomUUID();
        jdbc.update("insert into format_de_facture (identifiant, etablissement, numero, nom, description, cree_par, "
                + "cree_le) values (?, ?, 1, ?, '{}', 'essai', ?)", format, ici, "format-" + marque, le);
        jdbc.update("insert into essai_de_format_de_facture (identifiant, etablissement, format_id, empreinte, "
                + "lignes_lues, erreurs, par, le) values (?, ?, ?, ?, 1, 0, ?, ?)", UUID.randomUUID(), ici, format,
                "a".repeat(64), "essayeur-" + marque, le);
        jdbc.update("insert into mise_en_vigueur_de_format (identifiant, etablissement, format_id, motif, par, le) "
                + "values (?, ?, ?, ?, 'essai', ?)", UUID.randomUUID(), ici, format, "vigueur-" + marque, le);
    }
}
