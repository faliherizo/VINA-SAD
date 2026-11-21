package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Une attribution de cas d'un usager, terminée, telle que le lot E4 (Liquibase 091, ADR-0045) l'écrit. Les deux
 * lignes nomment l'usager : la destruction ciblée les efface malgré leurs verrous en ajout seul, la destruction
 * de fin de contrat aussi.
 */
final class ChargesDeCasDEssai {

    private ChargesDeCasDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String ici = etablissement.code();
        UUID role = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'role-aupres-de-l-usager', ?, null, 99, true)", role, ici, ("ROLE-" + marque).toUpperCase());
        UUID attribution = UUID.randomUUID();
        LocalDateTime le = LocalDateTime.of(2027, 1, 12, 14, 0);
        jdbc.update("insert into attribution_de_cas (identifiant, etablissement, usager_id, intervenant, role_valeur_id, "
                + "debut, attribuee_par, attribuee_a) values (?, ?, ?, ?, ?, ?, ?, ?)", attribution, ici, usager,
                "intervenant-" + marque, role, LocalDate.of(2027, 1, 12), "pilote-" + marque, le);
        jdbc.update("insert into fin_attribution_de_cas (identifiant, attribution_id, etablissement, usager_id, fin, "
                + "motif, terminee_par, terminee_a) values (?, ?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), attribution, ici,
                usager, LocalDate.of(2027, 2, 1), "fin-" + marque, "pilote-" + marque, le.plusDays(20));
    }
}
