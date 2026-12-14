package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;

/**
 * La représentation nommée n'est pas au dossier de cet usager (US-646) : la même réponse qu'elle n'existe pas ou qu'elle vise une autre fiche.
 */
public class RepresentationIntrouvable extends RessourceIntrouvable {

    public RepresentationIntrouvable() {
        super("refus.domaine.usager.representation-introuvable",
                "Représentation introuvable au dossier de cet usager.");
    }
}
