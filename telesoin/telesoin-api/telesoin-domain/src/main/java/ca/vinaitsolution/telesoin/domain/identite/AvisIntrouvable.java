package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;

/**
 * L'avis n'existe pas pour ce compte (US-647) : la même réponse qu'il n'existe pas du tout ou qu'il est adressé à un
 * autre compte, pour qu'un identifiant deviné n'apprenne rien.
 */
public class AvisIntrouvable extends RessourceIntrouvable {

    public AvisIntrouvable() {
        super("refus.domaine.identite.avis-introuvable", "Avis introuvable.");
    }
}
