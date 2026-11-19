package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Un plan d'intervention et sa version dans chaque table du lot D1 (Liquibase 077, ADR-0030) — plan,
 * version, élément, responsable —, pour que l'export complet et la destruction s'éprouvent sur ces
 * tables en ajout seul.
 *
 * <p>Le type de plan est inséré ici plutôt que semé : il appartient à l'établissement, et sa clé
 * étrangère éprouve l'ordre de la destruction.
 */
final class PlansDInterventionDEssai {

    private PlansDInterventionDEssai() {
    }

    /** Un plan, une version, un élément et son responsable. */
    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String code = etablissement.code();
        UUID type = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, 'type-de-plan', ?, null, 99, true)", type, code, ("TYPE-" + marque).toUpperCase());
        UUID plan = UUID.randomUUID();
        jdbc.update("insert into plan_intervention (identifiant, etablissement, usager_id, type_valeur_id, titre) "
                + "values (?, ?, ?, ?, ?)", plan, code, usager, type, "plan-" + marque);
        UUID version = UUID.randomUUID();
        jdbc.update("insert into plan_intervention_version (identifiant, plan_id, etablissement, usager_id, numero, "
                + "en_vigueur_le, auteur, enregistree_a) values (?, ?, ?, ?, 1, ?, ?, ?)", version, plan, code, usager,
                LocalDate.of(2027, 3, 1), "auteur-" + marque, LocalDateTime.of(2027, 3, 1, 15, 0));
        UUID element = UUID.randomUUID();
        jdbc.update("insert into plan_intervention_element (version_id, etablissement, usager_id, rang, element_cle, "
                + "problematique, objectif, moyens, etat) values (?, ?, ?, 1, ?, 'Plaie', ?, 'Pansement', 'ACTIF')",
                version, code, usager, element, "objectif-" + marque);
        jdbc.update("insert into plan_intervention_responsable (version_id, etablissement, usager_id, element_cle, rang, "
                + "nature, reference, libelle) values (?, ?, ?, ?, 1, 'PARTENAIRE', null, ?)", version, code, usager,
                element, "partenaire-" + marque);
    }
}
