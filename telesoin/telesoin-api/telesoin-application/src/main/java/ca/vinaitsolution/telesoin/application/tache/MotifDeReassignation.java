package ca.vinaitsolution.telesoin.application.tache;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.suivi.PriseEnCharge;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Règle de l'établissement : la réassignation d'une tâche exige-t-elle un motif ? (Devis 2.7, 5.5)
 *
 * <p>Une règle et non une constante, parce que la réponse dépend de l'organisation du service :
 * là où les tâches circulent d'une infirmière à l'autre au fil des quarts, exiger une phrase à
 * chaque passage de main décourage la réassignation elle-même, et la tâche reste alors au nom de
 * quelqu'un d'absent. La réassignation est de toute façon tracée — auteur, instant, porteurs; seul
 * le motif est réglable. Le défaut l'exige : c'est la lecture prudente du Devis.
 */
@FunctionalInterface
public interface MotifDeReassignation {

    /** Module qui déclare le paramètre (DYN-05) : celui des tâches, la prise en charge (ADR-0166). */
    String MODULE = PriseEnCharge.MODULE;

    /** Clé du paramètre booléen de l'établissement. */
    String PARAMETRE = "tacheMotifDeReassignationExige";

    boolean estExige(IdentifiantEtablissement etablissement);

    /** La règle lue dans les paramètres de l'établissement, à la date du jour de son calendrier. */
    static MotifDeReassignation selon(ParametresDEtablissement parametres) {
        return etablissement -> parametres.enVigueur(etablissement, MODULE).booleen(PARAMETRE);
    }
}
