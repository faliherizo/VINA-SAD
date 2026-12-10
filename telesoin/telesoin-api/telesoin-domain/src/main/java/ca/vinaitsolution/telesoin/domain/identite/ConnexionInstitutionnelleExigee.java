package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;

/**
 * L'établissement exige la connexion par son fournisseur d'identités (devis 18.1, 18.3).
 *
 * <p>Dit seulement après un mot de passe juste : avant, il apprendrait à qui essaie que le compte
 * existe et à quel établissement il appartient. Après, la personne connaît déjà son mot de passe,
 * et c'est le seul message qui lui indique la bonne porte.
 */
public class ConnexionInstitutionnelleExigee extends AccesRefuse {

    public ConnexionInstitutionnelleExigee() {
        super("refus.domaine.identite.connexion-institutionnelle-exigee",
                "Votre établissement exige la connexion par son service d'identités. "
                + "Utilisez le bouton de connexion institutionnelle.");
    }
}
