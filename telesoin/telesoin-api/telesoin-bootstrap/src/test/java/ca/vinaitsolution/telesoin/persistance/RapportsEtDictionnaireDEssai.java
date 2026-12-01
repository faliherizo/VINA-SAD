package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Une ligne dans chaque table du lot K1 (Liquibase 081, ADR-0034), pour que l'export complet et les
 * destructions s'éprouvent sur elles : une vue de rapport et son filtre, appartenant à un compte, puis une
 * fiche du dictionnaire et sa correspondance; puis une cible de Santé Québec visant un service (Liquibase 216,
 * ADR-0175).
 *
 * <p>Les valeurs de référentiel sont insérées ici plutôt que semées : leur clé étrangère éprouve l'ordre
 * de la destruction.
 */
final class RapportsEtDictionnaireDEssai {

    private RapportsEtDictionnaireDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String compte, String marque) {
        String ici = etablissement.code();
        UUID vue = UUID.randomUUID();
        LocalDateTime creee = LocalDateTime.of(2027, 1, 10, 9, 0);
        jdbc.update("insert into vue_de_rapport (identifiant, etablissement, proprietaire, nom, code_rapport, "
                + "periode_jours, partage, creee_a, modifiee_a) values (?, ?, ?, ?, 'parc', 30, 'ETABLISSEMENT', ?, ?)",
                vue, ici, compte, "vue-" + marque, creee, creee);
        jdbc.update("insert into vue_de_rapport_filtre (vue_id, rang, etablissement, colonne, operateur, valeur) "
                + "values (?, 0, ?, 'famille', 'CONTIENT', ?)", vue, ici, "filtre-" + marque);
        UUID service = valeur(jdbc, etablissement, "service-offert", "SD-" + marque);
        UUID nomenclature = valeur(jdbc, etablissement, "nomenclature-externe", "NOM-" + marque);
        UUID entree = UUID.randomUUID();
        jdbc.update("insert into dictionnaire_entree (identifiant, etablissement, type_referentiel, valeur_id, definition, "
                + "valide_du, modifiee_par, modifiee_a) values (?, ?, 'service-offert', ?, ?, ?, ?, ?)", entree, ici,
                service, "definition-" + marque, LocalDate.of(2027, 1, 1), "auteur-" + marque, creee);
        jdbc.update("insert into dictionnaire_correspondance (identifiant, entree_id, etablissement, "
                + "nomenclature_valeur_id, code, valide_du, ajoutee_par, ajoutee_a) values (?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), entree, ici, nomenclature, "code-" + marque, LocalDate.of(2027, 1, 1),
                "auteur-" + marque, creee);
        jdbc.update("insert into cible_indicateur (identifiant, etablissement, indicateur, statistique, niveau, "
                + "valeur_referentiel_id, valeur, valide_du, source, declaree_par, declaree_le) values (?, ?, "
                + "'DUREE_DE_L_ATTENTE', 'MEDIANE', 'SERVICE', ?, 30, ?, ?, ?, ?)", UUID.randomUUID(), ici, service,
                LocalDate.of(2027, 1, 1), "source-" + marque, "auteur-" + marque, creee);
    }

    private static UUID valeur(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String type, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, true)", id, etablissement.code(), type, code.toUpperCase());
        return id;
    }
}
