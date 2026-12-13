package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;

/** Sans grille de prix, le modèle de licence n'est pas connu et aucun relevé ne se calcule (US-630, ADR-0250). */
public class GrilleDePrixAbsente extends RessourceIntrouvable {

    public GrilleDePrixAbsente(String etablissement) {
        super("refus.domaine.facturationusagers.grille-de-prix-absente",
                "Aucune grille de prix n'est saisie pour « {{etablissement}} » : saisissez le modèle de licence et "
                        + "les prix du bordereau.",
                ParametreDeRefus.texte("etablissement", etablissement));
    }
}
