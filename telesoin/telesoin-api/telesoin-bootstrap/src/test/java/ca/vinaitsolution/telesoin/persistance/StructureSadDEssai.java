package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Une ligne dans chaque table du socle organisationnel (Liquibase 071, ADR-0024), pour que l'export
 * complet et la destruction s'éprouvent sur elles : structure qualifiée, port d'attache, rattachement
 * d'un usager à son territoire et à un programme, paramètre surchargé pour le territoire.
 *
 * <p>Les valeurs de référentiel sont insérées ici plutôt que semées : elles appartiennent à
 * l'établissement, et leur clé étrangère éprouve l'ordre de la destruction.
 */
final class StructureSadDEssai {

    private StructureSadDEssai() {
    }

    /** Peuple la structure de l'établissement et y rattache l'usager; rend le code du territoire. */
    static String peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String territoire = ("TERR-" + marque).toUpperCase();
        String unite = ("UNITE-" + marque).toUpperCase();
        UUID service = valeur(jdbc, etablissement, "service-offert", "SERVICE-" + marque);
        UUID programme = valeur(jdbc, etablissement, "programme", "PROGRAMME-" + marque);
        jdbc.update("insert into territoire (code, etablissement, libelle, actif) values (?, ?, ?, true)",
                territoire, etablissement.code(), "Territoire " + marque);
        jdbc.update("insert into point_de_service (code, etablissement, code_territoire, libelle, actif) "
                + "values (?, ?, ?, ?, true)", unite, etablissement.code(), territoire, "Unité " + marque);
        jdbc.update("insert into point_de_service_service (code_point_de_service, etablissement, service_valeur_id) "
                + "values (?, ?, ?)", unite, etablissement.code(), service);
        jdbc.update("insert into port_d_attache (etablissement, intervenant, code_point_de_service) values (?, ?, ?)",
                etablissement.code(), "intervenant-" + marque, unite);
        jdbc.update("insert into rattachement_usager (usager_id, etablissement, code_territoire) values (?, ?, ?)",
                usager, etablissement.code(), territoire);
        jdbc.update("insert into usager_programme (usager_id, etablissement, programme_valeur_id) values (?, ?, ?)",
                usager, etablissement.code(), programme);
        jdbc.update("insert into parametre_localise (etablissement, niveau, code_lieu, module_cle, cle, saisie_a, valeur, "
                        + "effectif_du, auteur) values (?, 'TERRITOIRE', ?, 'usager', 'chargeDeCasCibleParIntervenant', ?, "
                        + "'25', ?, ?)", etablissement.code(), territoire, LocalDateTime.now(), LocalDate.of(2026, 1, 1),
                "auteur-" + marque);
        return territoire;
    }

    private static UUID valeur(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String type, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, true)", id, etablissement.code(), type, code.toUpperCase());
        return id;
    }
}
