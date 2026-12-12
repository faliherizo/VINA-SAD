package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Port du calcul d'empreinte de mot de passe.
 *
 * <p>Le domaine ne calcule pas d'empreinte et n'en compare pas : un algorithme d'empreinte se
 * remplace — les paramètres de coût vieillissent à mesure que le matériel progresse —, et un
 * domaine qui l'incorporerait vieillirait avec lui.
 *
 * <p>Il ne connaît pas non plus le mot de passe en clair au-delà de l'instant de la vérification :
 * aucune méthode ne le rend, aucun agrégat ne le retient.
 */
public interface EmpreinteMotDePasse {

    String calculer(String motDePasseEnClair);

    boolean correspond(String motDePasseEnClair, String empreinte);

    /**
     * Fait le travail d'une comparaison quand il n'y a aucun compte à comparer, au coût d'aujourd'hui.
     *
     * <p>US-648 — un identifiant inconnu doit coûter le même temps qu'un mot de passe faux, sans quoi le délai de
     * réponse dirait quels comptes existent. Une empreinte leurre figée dans le code vieillit mal : calculée à un coût
     * inférieur à celui des empreintes réelles, elle répondait quatre fois plus vite. Calculer une empreinte, c'est le
     * même algorithme au même coût que celui des comptes ouverts aujourd'hui.
     */
    default void eprouverAVide(String motDePasseEnClair) {
        calculer(motDePasseEnClair == null ? "" : motDePasseEnClair);
    }
}
