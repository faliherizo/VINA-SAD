package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Une règle, un document signé, sa signature et son sceau dans chaque table du lot A4 (Liquibase 087 et 134), pour
 * que l'export complet et les destructions s'éprouvent sur ces tables en ajout seul.
 */
final class SignaturesDEssai {

    private SignaturesDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String code = etablissement.code();
        jdbc.update("insert into regle_de_signature (identifiant, etablissement, type_document, version, en_vigueur_le, "
                + "signature_requise, role_cosignataire, role_approbateur, publiee_par, publiee_le, motif) "
                + "values (?, ?, 'version-de-plan', (select coalesce(max(version), 0) + 1 from regle_de_signature "
                + "where etablissement = ? and type_document = 'version-de-plan'), ?, true, 'PILOTAGE', null, 'admin', ?, ?)",
                UUID.randomUUID(), code, code, LocalDate.of(2027, 3, 1), LocalDateTime.of(2027, 3, 1, 15, 0), "regle-" + marque);
        UUID document = UUID.randomUUID();
        jdbc.update("insert into document_signe (identifiant, etablissement, usager_id, type_document, document, auteur, "
                + "titre, empreinte, regle_version, signature_requise, role_cosignataire, role_approbateur) "
                + "values (?, ?, ?, 'version-de-plan', ?, 'inf', ?, ?, 1, true, 'PILOTAGE', null)", document, code,
                usager, UUID.randomUUID() + "-v1", "signe-" + marque, "0".repeat(64));
        UUID acte = UUID.randomUUID();
        jdbc.update("insert into acte_de_signature (identifiant, document_signe, etablissement, usager_id, etape, issue, "
                + "signataire, nom, qualite, libelle_qualite, profession, survenu_le, motif) values (?, ?, ?, ?, "
                + "'SIGNATURE', 'ACCORDEE', 'inf', ?, 'INTERVENANT', 'Intervenant', null, ?, null)", acte,
                document, code, usager, "signataire-" + marque, LocalDateTime.of(2027, 3, 1, 15, 0));
        // Liquibase 134 (ADR-0093) : le sceau électronique de l'acte, que l'export emporte et que les destructions effacent.
        jdbc.update("insert into sceau_de_signature (acte_de_signature, etablissement, usager_id, fournisseur, empreinte, "
                + "signature, horodate, scelle_le) values (?, ?, ?, 'vinasign', ?, ?, true, ?)", acte, code, usager,
                "0".repeat(64), "sceau-" + marque, LocalDateTime.of(2027, 3, 1, 15, 0));
    }
}
