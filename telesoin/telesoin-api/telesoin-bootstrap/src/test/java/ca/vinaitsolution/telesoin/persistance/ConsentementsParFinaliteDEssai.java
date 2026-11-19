package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Un accord puis sa révocation dans l'historique des consentements par finalité (Liquibase 075,
 * ADR-0028), pour que l'export complet et la destruction s'éprouvent sur cette table en ajout seul.
 *
 * <p>La finalité et le moyen de recueil sont insérés ici plutôt que semés : ils appartiennent à
 * l'établissement, et leur clé étrangère éprouve l'ordre de la destruction.
 */
final class ConsentementsParFinaliteDEssai {

    private ConsentementsParFinaliteDEssai() {
    }

    /** Deux déclarations de l'usager : un accord, puis sa révocation. */
    static void peupler(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, String marque) {
        UUID finalite = valeur(jdbc, etablissement, "finalite-de-consentement", "FINALITE-" + marque);
        UUID moyen = valeur(jdbc, etablissement, "moyen-de-recueil-du-consentement", "MOYEN-" + marque);
        LocalDateTime accord = LocalDateTime.of(2027, 3, 1, 14, 0);
        declarer(jdbc, etablissement, usager, finalite, 1, "ACCORD", accord, moyen, "texte-" + marque);
        declarer(jdbc, etablissement, usager, finalite, 2, "REVOCATION", accord.plusDays(10), moyen, null);
    }

    private static void declarer(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, UUID usager, UUID finalite,
                                 int rang, String nature, LocalDateTime quand, UUID moyen, String version) {
        jdbc.update("insert into consentement_finalite (identifiant, etablissement, usager_id, finalite_valeur_id, rang, "
                        + "nature, survenue_a, recueilli_par, moyen_valeur_id, version_du_texte, motif) "
                        + "values (?, ?, ?, ?, ?, ?, ?, 'inf.essai', ?, ?, null)",
                UUID.randomUUID(), etablissement.code(), usager, finalite, rang, nature, quand, moyen, version);
    }

    private static UUID valeur(JdbcTemplate jdbc, IdentifiantEtablissement etablissement, String type, String code) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif) "
                + "values (?, ?, ?, ?, null, 99, true)", id, etablissement.code(), type, code.toUpperCase());
        return id;
    }
}
