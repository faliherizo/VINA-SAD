package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;

/** La facturation suit le contrat : sans contrat saisi, aucun relevé ne se calcule (US-630, ADR-0250). */
public class ContratAbsent extends RessourceIntrouvable {

    public ContratAbsent(String etablissement) {
        super("refus.domaine.facturationusagers.aucun-contrat",
                "Aucun contrat n'est saisi pour « {{etablissement}} » : la facturation suit le contrat.",
                ParametreDeRefus.texte("etablissement", etablissement));
    }
}
