package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;

/**
 * Unique porte d'entrée des autres contextes vers le dossier de santé (décision AD-36).
 *
 * <p>Une seule opération, un seul type de retour. C'est aussi la couture par laquelle extraire un
 * jour le dossier de santé en service séparé, si la volumétrie l'exigeait — ce qu'aucune projection
 * ne laisse prévoir pour une cohorte de quatre cents personnes.
 */
public interface LectureDuDossierDeSante {

    /**
     * Résumé du dossier de santé d'un usager.
     *
     * <p>Un dossier vide rend {@link ResumeSante#vide()} plutôt qu'une absence : les contextes
     * appelants n'ont pas à distinguer « pas de dossier » de « dossier sans contenu », et les
     * obliger à le faire multiplierait les branches sans rien apporter.
     */
    ResumeSante resume(ContexteAutorisation contexte, IdentifiantUsager usager);
}
