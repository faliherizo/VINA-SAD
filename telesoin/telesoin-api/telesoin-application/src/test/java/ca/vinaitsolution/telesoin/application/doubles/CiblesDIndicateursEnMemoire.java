package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.rapport.CibleDIndicateur;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import java.util.ArrayList;
import java.util.List;

/** Les cibles d'indicateurs en mémoire (ADR-0175) : en ajout seul, cloisonnées par établissement, comme la base. */
public final class CiblesDIndicateursEnMemoire implements DepotCiblesDIndicateurs {

    private final List<CibleDIndicateur> contenu = new ArrayList<>();

    @Override
    public void declarer(CibleDIndicateur cible) {
        contenu.add(cible);
    }

    @Override
    public List<CibleDIndicateur> versions(ContexteAutorisation contexte) {
        return contenu.stream().filter(cible -> cible.etablissement().equals(contexte.etablissement())).toList();
    }
}
