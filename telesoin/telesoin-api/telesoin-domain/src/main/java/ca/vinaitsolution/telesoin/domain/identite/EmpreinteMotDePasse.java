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
}
