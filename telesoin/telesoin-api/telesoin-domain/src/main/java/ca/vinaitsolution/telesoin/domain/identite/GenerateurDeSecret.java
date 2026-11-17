package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Source d'aléa — port du domaine.
 *
 * <p>Le domaine ne tire jamais l'aléa lui-même : il le reçoit. C'est la condition d'une
 * vérification déterministe, et c'est aussi ce qui empêche qu'un générateur faible se glisse au
 * cœur métier sans que personne ne puisse le remplacer.
 */
public interface GenerateurDeSecret {

    /** Secret partagé, dans l'alphabet que lisent les applications d'authentification. */
    String secretTotp();

    /** Code de secours, à remettre une seule fois à la personne. */
    String codeDeSecours();
}
