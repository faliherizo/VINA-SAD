package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Un partenaire et un mandat d'un usager, tels que le lot I (Liquibase 092, ADR-0047) les écrit : la fiche en
 * version 1 avec son territoire, son service et son responsable, une entente, un compte rattaché, puis un mandat
 * avec un message et un signalement pris en charge. Le répertoire ne nomme aucun usager : seule la destruction de
 * fin de contrat l'efface; le mandat, son message et son signalement partent aussi avec l'usager. Les règles du
 * type (Liquibase 191, ADR-0141) ne partent qu'avec l'établissement.
 */
final class PartenairesDEssai {

    private PartenairesDEssai() {
    }

    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        String ici = etablissement.code();
        UUID type = valeur(jdbc, ici, "type-de-partenaire", "TYPE-" + marque);
        jdbc.update("insert into regles_type_partenaire (etablissement, type_valeur_id, version, regles, motif, signe_par, "
                + "signe_le) values (?, ?, 1, '{}', ?, ?, ?)", ici, type, "regles-" + marque, "admin-" + marque,
                LocalDateTime.of(2027, 1, 12, 13, 0));
        UUID service = valeur(jdbc, ici, "service-offert", "SERV-PART-" + marque);
        UUID nature = valeur(jdbc, ici, "nature-de-signalement-partenaire", "NATURE-" + marque);
        LocalDateTime le = LocalDateTime.of(2027, 1, 12, 14, 0);
        UUID partenaire = UUID.randomUUID();
        jdbc.update("insert into partenaire (identifiant, etablissement, inscrit_par, inscrit_le) values (?, ?, ?, ?)",
                partenaire, ici, "pilote-" + marque, le);
        UUID version = UUID.randomUUID();
        jdbc.update("insert into partenaire_version (identifiant, partenaire_id, etablissement, numero, nom, "
                + "type_valeur_id, telephone, statut, auteur, inscrite_le) values (?, ?, ?, 1, ?, ?, ?, 'ACTIF', ?, ?)",
                version, partenaire, ici, "partenaire-" + marque, type, "418-555-0101", "pilote-" + marque, le);
        jdbc.update("insert into partenaire_version_territoire (identifiant, version_id, etablissement, territoire) "
                + "values (?, ?, ?, ?)", UUID.randomUUID(), version, ici, "TERRITOIRE-" + marque);
        jdbc.update("insert into partenaire_version_service (identifiant, version_id, etablissement, service_valeur_id) "
                + "values (?, ?, ?, ?)", UUID.randomUUID(), version, ici, service);
        jdbc.update("insert into partenaire_version_responsable (identifiant, version_id, etablissement, rang, nom, "
                + "courriel) values (?, ?, ?, 1, ?, ?)", UUID.randomUUID(), version, ici, "responsable-" + marque,
                "responsable@partenaire.ca");
        UUID entente = UUID.randomUUID();
        jdbc.update("insert into entente_partenaire (identifiant, partenaire_id, etablissement, reference, debut, "
                + "inscrite_par, inscrite_le) values (?, ?, ?, ?, ?, ?, ?)", entente, partenaire, ici, "entente-" + marque,
                LocalDate.of(2027, 1, 1), "pilote-" + marque, le);
        jdbc.update("insert into entente_partenaire_service (identifiant, entente_id, etablissement, service_valeur_id) "
                + "values (?, ?, ?, ?)", UUID.randomUUID(), entente, ici, service);
        jdbc.update("insert into partenaire_compte (identifiant, partenaire_id, etablissement, compte, rattache_par, "
                + "rattache_le) values (?, ?, ?, ?, ?, ?)", UUID.randomUUID(), partenaire, ici, "compte-" + marque,
                "admin-" + marque, le);
        UUID mandat = UUID.randomUUID();
        jdbc.update("insert into mandat_partenaire (identifiant, etablissement, partenaire_id, entente_id, orientation_id, "
                + "demande_id, usager_id, equipe_id, service_valeur_id, accepte_par, confie_le) values (?, ?, ?, ?, ?, ?, "
                + "?, ?, ?, ?, ?)", mandat, ici, partenaire, entente, UUID.randomUUID(), UUID.randomUUID(), usager,
                UUID.randomUUID(), service, "compte-" + marque, le.plusHours(1));
        UUID partage = UUID.randomUUID();
        jdbc.update("insert into partage_piece_partenaire (identifiant, etablissement, mandat_id, partenaire_id, usager_id, "
                + "piece_id, partage_par, partage_le) values (?, ?, ?, ?, ?, ?, ?, ?)", partage, ici, mandat, partenaire,
                usager, UUID.randomUUID(), "intervenant-" + marque, le.plusHours(1));
        jdbc.update("insert into retrait_partage_piece (partage_id, etablissement, usager_id, retire_par, retire_le, "
                + "motif) values (?, ?, ?, ?, ?, ?)", partage, ici, usager, "intervenant-" + marque, le.plusHours(2),
                "retrait-" + marque);
        UUID declare = UUID.randomUUID();
        jdbc.update("insert into service_declare_partenaire (identifiant, etablissement, mandat_id, partenaire_id, "
                + "usager_id, rendu, duree_minutes, description, declare_par, declare_le) "
                + "values (?, ?, ?, ?, ?, ?, 30, ?, ?, ?)", declare, ici, mandat, partenaire, usager, LocalDate.of(2027, 1, 12), "service-" + marque,
                "compte-" + marque, le.plusHours(2));
        jdbc.update("insert into decision_service_declare (service_id, etablissement, usager_id, reconnu, motif, "
                + "decide_par, decide_le) values (?, ?, ?, false, ?, ?, ?)", declare, ici, usager,
                "conteste-" + marque,
                "intervenant-" + marque, le.plusHours(3));
        UUID depose = UUID.randomUUID();
        jdbc.update("insert into piece_deposee_partenaire (identifiant, etablissement, mandat_id, partenaire_id, "
                + "usager_id, titre, nom_du_fichier, format, taille, empreinte, verdict_analyse, detail_analyse, depose_par, "
                + "depose_le) values (?, ?, ?, ?, ?, ?, ?, 'PDF', 12, ?, 'NON_ANALYSE', null, ?, ?)", depose, ici,
                mandat, partenaire, usager, "depot-" + marque, "rapport.pdf", "0".repeat(64), "compte-" + marque,
                le.plusHours(2));
        jdbc.update("insert into decision_piece_deposee (depot_id, etablissement, usager_id, acceptee, motif, "
                + "categorie_id, piece_id, decide_par, decide_le) values (?, ?, ?, false, ?, null, null, ?, ?)", depose,
                ici, usager, "refus-" + marque, "intervenant-" + marque, le.plusHours(3));
        jdbc.update("insert into mandat_message (identifiant, mandat_id, etablissement, usager_id, auteur, cote, ecrit_le, "
                + "texte) values (?, ?, ?, ?, ?, 'PARTENAIRE', ?, ?)", UUID.randomUUID(), mandat, ici, usager,
                "compte-" + marque, le.plusHours(2), "message-" + marque);
        jdbc.update("insert into mandat_signalement (identifiant, mandat_id, etablissement, usager_id, nature_valeur_id, "
                + "description, signale_par, signale_le, pris_en_charge_par, pris_en_charge_le, suite) values (?, ?, ?, "
                + "?, ?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID(), mandat, ici, usager, nature, "ecart-" + marque,
                "compte-" + marque, le.plusHours(3), "intervenant-" + marque, le.plusHours(4), "suite-" + marque);
        // Addenda 1, Q18 (222, ADR-0178) : le partenaire nommé au plan de l'usager, son accès en lecture, une lecture
        // au portail, et les deux retraits; tout part avec l'usager ou l'établissement.
        UUID plan = UUID.randomUUID();
        UUID nomination = UUID.randomUUID();
        jdbc.update("insert into partenaire_au_plan (identifiant, etablissement, plan_id, usager_id, partenaire_id, "
                + "role, personne_ressource, nomme_par, nomme_le) values (?, ?, ?, ?, ?, ?, ?, ?, ?)", nomination, ici,
                plan, usager, partenaire, "role-" + marque, "compte-" + marque, "intervenant-" + marque, le);
        UUID acces = UUID.randomUUID();
        jdbc.update("insert into acces_partenaire_au_plan (identifiant, etablissement, nomination_id, plan_id, "
                + "usager_id, partenaire_id, portee, jusqu_au, accorde_par, accorde_le) values (?, ?, ?, ?, ?, ?, "
                + "'PLAN_COMPLET', ?, ?, ?)", acces, ici, nomination, plan, usager, partenaire,
                LocalDate.of(2027, 3, 1), "intervenant-" + marque, le.plusHours(1));
        jdbc.update("insert into consultation_plan_partenaire (identifiant, etablissement, acces_id, plan_id, "
                + "usager_id, compte, consulte_le, version) values (?, ?, ?, ?, ?, ?, ?, 1)", UUID.randomUUID(), ici,
                acces, plan, usager, "lecteur-" + marque, le.plusHours(2));
        jdbc.update("insert into retrait_acces_partenaire_au_plan (acces_id, etablissement, usager_id, retire_par, "
                + "retire_le, motif) values (?, ?, ?, ?, ?, ?)", acces, ici, usager, "intervenant-" + marque,
                le.plusHours(3), "retrait-acces-" + marque);
        jdbc.update("insert into retrait_partenaire_au_plan (nomination_id, etablissement, usager_id, retire_par, "
                + "retire_le, motif) values (?, ?, ?, ?, ?, ?)", nomination, ici, usager, "intervenant-" + marque,
                le.plusHours(3), "retrait-nomination-" + marque);
    }

    private static UUID valeur(JdbcTemplate jdbc, String ici, String type, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, true)", id, ici, type, code.toUpperCase());
        return id;
    }
}
