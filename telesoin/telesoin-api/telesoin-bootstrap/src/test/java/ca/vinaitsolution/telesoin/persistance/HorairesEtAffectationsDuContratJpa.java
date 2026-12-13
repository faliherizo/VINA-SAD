package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Ce dont les contrats du lot h-4 (horaires, compétences, affectations et continuité; US-609-h4, ADR-0229) ont besoin
 * autour des dépôts essayés, en plus des usagers et des valeurs de référentiel des lots précédents : des occurrences
 * d'intervention réelles (une suspension les cite par clé étrangère) et des attributs de référentiel. Tout s'écrit
 * comme une migration, par le fil de l'essai.
 */
public interface HorairesEtAffectationsDuContratJpa extends DossierUsagerDuContratJpa {

    /** Une occurrence d'intervention de cet établissement, ce jour-là, avec son intervention planifiée. */
    default UUID occurrence(IdentifiantEtablissement ici, LocalDate jour) {
        UUID intervention = UUID.randomUUID();
        UUID occurrence = UUID.randomUUID();
        UUID equipe = UUID.randomUUID();
        LocalDateTime debut = jour.atTime(9, 0);
        jdbcDeLApplication().update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, "
                        + "usager_id, service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, "
                        + "fenetre_debut, fenetre_fin, premier_jour, creee_par, creee_a) values (?, ?, ?, null, ?, ?, ?, "
                        + "'12, rue des Érables', 45, ?, ?, ?, 'essai.contrat', ?)", dialecte().versBase(intervention),
                ici.code(), dialecte().versBase(equipe), dialecte().versBase(valeur(ici, "service").valeur()),
                dialecte().versBase(valeur(ici, "mode-intervention").valeur()),
                dialecte().versBase(valeur(ici, "priorite").valeur()), LocalTime.of(8, 0), LocalTime.of(18, 0), jour,
                debut);
        jdbcDeLApplication().update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, "
                        + "equipe_id, usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, null, ?, ?, ?, ?)",
                dialecte().versBase(occurrence), dialecte().versBase(intervention), ici.code(),
                dialecte().versBase(equipe), jour, debut, debut.plusMinutes(45), Boolean.FALSE);
        return occurrence;
    }

    /** Un attribut sémantique de cette valeur de référentiel (ADR-0004). */
    default void attribut(IdentifiantValeur valeur, String cle, String texte) {
        jdbcDeLApplication().update("insert into attribut_referentiel (valeur_id, cle, valeur) values (?, ?, ?)",
                dialecte().versBase(valeur.valeur()), cle, texte);
    }

    /** Le nombre de lignes de l'historique des rattachements de cet usager, lu sous le fil de l'essai. */
    default long changementsDeRattachement(UUID usager) {
        return lignes("historique_rattachement_usager", "usager_id", usager);
    }
}
