package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Une part du paramétrage qu'un modèle capture et applique, tenue par le module qui la possède
 * (DYN-06) : les formulaires par celui des questionnaires, les cycles de vie par la plateforme.
 *
 * <p>Contrat commun à toute implémentation, vérifié par une même suite de contrat :
 * <ul>
 *   <li>appliquer deux fois le même élément ne change rien la seconde fois ({@code DEJA_PRESENT});</li>
 *   <li>ce que l'établissement a déjà, et qui diffère, reste tel quel sauf si l'on aligne;</li>
 *   <li>un refus métier revient comme une ligne {@code REFUSE} motivée, jamais comme une exception :
 *       il ne doit pas bloquer les autres éléments du modèle.</li>
 * </ul>
 *
 * @param <E> l'élément, tel qu'il se conserve dans le document du modèle
 */
public interface VoletDeModele<E> {

    /** Ce que l'établissement source a de propre à propager, dans un ordre stable. */
    List<E> capturer(IdentifiantEtablissement source);

    RapportDApplication.Ligne appliquer(IdentifiantEtablissement cible, E element, Application application);

    /** Circonstances d'une application : faut-il aligner l'existant, et au nom de qui écrit-on. */
    record Application(boolean aligner, String auteur) {
    }
}
