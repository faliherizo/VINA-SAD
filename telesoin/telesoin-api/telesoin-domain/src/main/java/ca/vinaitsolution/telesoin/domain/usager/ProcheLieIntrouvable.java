package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;

/**
 * Le consentement nommé ne lie aucun proche à cette fiche (US-642) : la même réponse qu'il n'existe pas, qu'il vise
 * une autre fiche ou un milieu de vie.
 */
public class ProcheLieIntrouvable extends RessourceIntrouvable {

    public ProcheLieIntrouvable() {
        super("refus.domaine.usager.proche-lie-introuvable",
                "Ce proche n'est pas lié au dossier de l'usager.");
    }
}
