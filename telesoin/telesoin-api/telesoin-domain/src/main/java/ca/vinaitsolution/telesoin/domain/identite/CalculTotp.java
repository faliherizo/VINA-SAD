package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Calcul d'un code temporel à usage unique — port du domaine.
 *
 * <p>Port et non fonction interne, pour la même raison que {@link EmpreinteMotDePasse} : le calcul
 * repose sur une primitive cryptographique, et le domaine n'a pas à savoir laquelle. Ce qui lui
 * appartient, ce sont les <strong>règles</strong> — la tolérance d'horloge, l'usage unique, le
 * verrouillage — et elles s'éprouvent alors sans rien calculer.
 *
 * <p>Le pas est un numéro de tranche de temps, non un instant : c'est ce qui rend la vérification
 * déterministe et permet d'éprouver la tolérance de dérive sans manipuler d'horloge.
 */
public interface CalculTotp {

    /** Durée d'une tranche, en secondes. Trente est la valeur qu'attendent les applications usuelles. */
    int SECONDES_PAR_PAS = 30;

    String codePour(String secret, long pas);
}
