package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Ce dont les contrats du lot h-7 (identité, accès et sécurité applicative; US-609-h7, ADR-0229) ont besoin autour des
 * dépôts essayés : des comptes réels, écrits comme une migration, et un instant à la précision de la base.
 */
public interface IdentiteEtAccesDuContratJpa extends BaseDuContratJpa {

    /** Un instant de référence, à la microseconde : la précision des deux SGBD. */
    Instant LE = Instant.parse("2026-11-24T17:00:00.123456Z");

    /** Un identifiant neuf, lisible dans les données d'essai. */
    static String neuf(String prefixe) {
        return prefixe + "." + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Le contexte d'un administrateur de cet établissement. */
    static ContexteAutorisation contexte(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("admin.h7", etablissement, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));
    }

    /** Un compte de cet établissement, qui porte cette identité, actif ou non : écrit comme une migration. */
    default void compte(IdentifiantEtablissement ici, String identite, boolean actif) {
        jdbcDeLApplication().update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, "
                        + "nom_affichage, empreinte_mot_de_passe, actif, echecs_consecutifs, mot_de_passe_a_changer, "
                        + "creee_a) values (?, ?, ?, 'Compte du contrat', 'empreinte-du-contrat', ?, 0, ?, ?)",
                neuf("compte"), identite, ici.code(), actif, Boolean.FALSE, Timestamp.from(LE));
    }

    /** L'état de cet établissement au registre, écrit comme une migration. */
    default void etat(IdentifiantEtablissement ici, String etat) {
        jdbcDeLApplication().update("update etablissement set etat = ? where code = ?", etat, ici.code());
    }
}
