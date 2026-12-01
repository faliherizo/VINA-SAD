package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Une ligne dans chaque table de la fiche usager SAD (Liquibase 073, ADR-0026), pour que l'export
 * complet et la destruction s'éprouvent sur elles : fiche, adresse, personne-ressource, identifiant
 * source, version d'historique et son changement, consigne de sécurité retirée, milieu de vie (ADR-0172),
 * heures autorisées (ADR-0174), administration et suivi de la médication (ADR-0176), évaluation du RSIPA et
 * version du format d'import (ADR-0177).
 *
 * <p>Les valeurs de référentiel sont insérées ici plutôt que semées : elles appartiennent à
 * l'établissement, et leur clé étrangère éprouve l'ordre de la destruction.
 */
final class FicheUsagerDEssai {

    private FicheUsagerDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String code = etablissement.code();
        UUID langue = valeur(jdbc, etablissement, "langue", "LANGUE-" + marque);
        UUID type = valeur(jdbc, etablissement, "type-d-adresse", "TYPE-" + marque);
        UUID lien = valeur(jdbc, etablissement, "lien-avec-l-usager", "LIEN-" + marque);
        UUID role = valeur(jdbc, etablissement, "role-de-personne-ressource", "ROLE-" + marque);
        UUID systeme = valeur(jdbc, etablissement, "systeme-source", "SYSTEME-" + marque);
        UUID categorie = valeur(jdbc, etablissement, "categorie-de-consigne-de-securite", "CATEGORIE-" + marque);
        jdbc.update("insert into fiche_usager (usager_id, etablissement, version, numero_dossier, langue_valeur_id, "
                + "preferences) values (?, ?, 1, ?, ?, ?)", usager, code, ("D-" + marque).toUpperCase(), langue,
                "preferences-" + marque);
        jdbc.update("insert into fiche_usager_adresse (usager_id, etablissement, rang, type_valeur_id, adresse_civique, "
                + "municipalite, lieu_de_prestation) values (?, ?, 1, ?, ?, 'Gaspé', true)", usager, code, type,
                "adresse-" + marque);
        jdbc.update("insert into fiche_usager_personne_ressource (usager_id, etablissement, rang, nom, lien_valeur_id, "
                + "role_valeur_id, telephone) values (?, ?, 1, ?, ?, ?, '418-555-0100')", usager, code,
                "personne-" + marque, lien, role);
        jdbc.update("insert into fiche_usager_identifiant_source (usager_id, etablissement, rang, systeme_valeur_id, "
                + "valeur) values (?, ?, 1, ?, ?)", usager, code, systeme, "source-" + marque);
        UUID version = UUID.randomUUID();
        jdbc.update("insert into fiche_usager_version (identifiant, usager_id, etablissement, numero, auteur, survenue_a) "
                + "values (?, ?, ?, 1, ?, ?)", version, usager, code, "auteur-" + marque, LocalDateTime.now());
        jdbc.update("insert into fiche_usager_changement (version_id, usager_id, etablissement, champ, avant, apres) "
                + "values (?, ?, ?, 'preferences', null, ?)", version, usager, code, "preferences-" + marque);
        jdbc.update("insert into consigne_securite (identifiant, usager_id, etablissement, categorie_valeur_id, texte, "
                + "debut, auteur, consignee_a, retiree_par, retiree_a, motif_retrait) values (?, ?, ?, ?, ?, ?, 'essai', ?, "
                + "'essai', ?, 'motif')", UUID.randomUUID(), usager, code, categorie, "consigne-" + marque,
                LocalDate.of(2027, 1, 1), LocalDateTime.now(), LocalDateTime.now());
        // Addenda 1, Q15 (210, ADR-0172) : le milieu de vie déclaré, en ajout seul.
        UUID milieu = valeur(jdbc, etablissement, "milieu-de-vie", "MILIEU-" + marque);
        jdbc.update("insert into milieu_de_vie (identifiant, etablissement, usager_id, type_valeur_id, adresse, depuis, "
                + "declare_par, declare_le) values (?, ?, ?, ?, ?, ?, 'essai', ?)", UUID.randomUUID(), code, usager,
                milieu, "milieu-" + marque, LocalDate.of(2027, 1, 1), LocalDateTime.now());
        // Addenda 1, Q27 (214, ADR-0174) : les heures autorisées en allocation directe, en ajout seul.
        UUID service = valeur(jdbc, etablissement, "service-offert", "HEURES-AAD-" + marque);
        jdbc.update("insert into heures_autorisees (identifiant, etablissement, usager_id, heures, periodicite, "
                + "service_valeur_id, besoins, valide_du, decidee_le, inscrite_par, inscrite_le) values (?, ?, ?, 12, "
                + "'SEMAINE', ?, ?, ?, ?, 'essai', ?)", UUID.randomUUID(), code, usager, service, "besoins-" + marque,
                LocalDate.of(2027, 1, 1), LocalDate.of(2026, 12, 1), LocalDateTime.now());
        // Addenda 1, Q40 (218, ADR-0176) : une administration consignée et un suivi de la médication, en ajout seul.
        UUID voie = valeur(jdbc, etablissement, "voie-d-administration", "VOIE-" + marque);
        jdbc.update("insert into administration_de_medicament (identifiant, etablissement, usager_id, medicament_id, "
                + "issue, administree_a, dose, voie_valeur_id, consignee_par, consignee_le) values (?, ?, ?, ?, 'DONNEE', "
                + "?, ?, ?, 'essai', ?)", UUID.randomUUID(), code, usager, UUID.randomUUID(), LocalDateTime.now(),
                "dose-" + marque, voie, LocalDateTime.now());
        UUID adhesion = valeur(jdbc, etablissement, "adhesion-a-la-medication", "ADHESION-" + marque);
        jdbc.update("insert into observation_de_la_medication (identifiant, etablissement, usager_id, observee_a, "
                + "adhesion_valeur_id, intervention, consignee_par, consignee_le) values (?, ?, ?, ?, ?, ?, 'essai', ?)",
                UUID.randomUUID(), code, usager, LocalDateTime.now(), adhesion, "intervention-" + marque,
                LocalDateTime.now());
        // Addenda 1, Q13 (220, ADR-0177) : une évaluation du RSIPA versée, et une version du format d'import de
        // l'établissement (numérotée à la suite : la fiche d'un second usager en déclare une autre), en ajout seul.
        jdbc.update("insert into evaluation_rsipa (identifiant, etablissement, usager_id, evaluee_le, profil_iso_smaf, "
                + "score_smaf, sommaire_oemc, empreinte, nom_du_fichier, empreinte_du_fichier, ligne, version_du_format, "
                + "importee_par, importee_le) values (?, ?, ?, ?, 7, -38.5, ?, ?, 'export.csv', ?, 2, 0, 'essai', ?)",
                UUID.randomUUID(), code, usager, LocalDate.of(2026, 11, 3), "sommaire-" + marque,
                "evaluation-" + usager, "fichier-" + marque, LocalDateTime.now());
        jdbc.update("insert into format_import_rsipa (etablissement, version, encodage, separateur, ecriture_des_dates, "
                + "systeme_source, colonne_nam, colonne_date_evaluation, colonne_profil_iso_smaf, motif, declaree_par, "
                + "declaree_le) select ?, coalesce(max(version), 0) + 1, 'UTF_8', 'POINT_VIRGULE', 'AAAA_MM_JJ', "
                + "'RSIPA', 'NAM', 'DATE', 'PROFIL', ?, 'essai', ? from format_import_rsipa where etablissement = ?",
                code, "format-" + marque, LocalDateTime.now(), code);
    }

    private static UUID valeur(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String type, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, true)", id, etablissement.code(), type, code.toUpperCase());
        return id;
    }
}
