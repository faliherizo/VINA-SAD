package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Source de l'état qui lie un retour de fédération à la demande qui l'a provoqué.
 *
 * <p>Port distinct de {@link GenerateurDeSecret} plutôt qu'une méthode de plus : les deux ne
 * servent pas le même objet et n'ont pas les mêmes appelants. Une interface qui grossit oblige
 * chaque implantation, y compris les doubles d'essai, à répondre de ce qu'elle n'utilise pas.
 */
public interface GenerateurDEtat {

    /** Valeur imprévisible, à usage unique, qui n'a de sens que le temps d'un aller-retour. */
    String etat();
}
