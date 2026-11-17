package ca.vinaitsolution.telesoin.domain.identite;

import java.util.Optional;

/**
 * Aucune fédération : la connexion se fait par mot de passe et second facteur.
 *
 * <p>Implantation <strong>par défaut</strong>, et c'est délibéré. Une valeur de repli qui pointerait
 * vers un fournisseur ferait dépendre l'ouverture de session d'un service que personne n'a choisi ;
 * ici, l'absence de configuration se traduit par l'absence de bouton, et rien d'autre ne change.
 *
 * <p>Elle vit dans le domaine plutôt que dans l'infrastructure parce qu'elle ne dépend de rien :
 * elle ne fait rien, et c'est exactement son objet.
 */
public final class AucuneFederation implements FournisseurDIdentite {

    @Override
    public boolean estConfigure() {
        return false;
    }

    @Override
    public String adresseDAutorisation(String etat) {
        throw new IllegalStateException(
                "Aucun fournisseur d'identité n'est configuré : il n'y a nulle part où envoyer "
                        + "cette personne.");
    }

    @Override
    public Optional<String> identifiantAtteste(String code, String etat) {
        return Optional.empty();
    }

    @Override
    public String libelle() {
        return "";
    }
}
