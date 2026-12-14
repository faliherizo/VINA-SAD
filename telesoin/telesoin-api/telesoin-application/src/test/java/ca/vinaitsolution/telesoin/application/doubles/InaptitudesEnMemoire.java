package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotInaptitudes;
import ca.vinaitsolution.telesoin.domain.usager.InaptitudeDeLUsager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Inaptitudes en mémoire (US-646), cloisonnées comme le dépôt JPA et copiées à l'écriture comme à la lecture. */
public final class InaptitudesEnMemoire implements DepotInaptitudes {

    public final List<InaptitudeDeLUsager> contenu = new ArrayList<>();

    @Override
    public void enregistrer(InaptitudeDeLUsager inaptitude) {
        contenu.removeIf(existante -> existante.identifiant().equals(inaptitude.identifiant()));
        contenu.add(copie(inaptitude));
    }

    @Override
    public List<InaptitudeDeLUsager> deLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return contenu.stream().filter(inaptitude -> inaptitude.usager().equals(usager))
                .filter(inaptitude -> inaptitude.etablissement().equals(contexte.etablissement()))
                .sorted(Comparator.comparing((InaptitudeDeLUsager inaptitude) -> inaptitude.consignation().le())
                        .reversed())
                .map(InaptitudesEnMemoire::copie).toList();
    }

    private static InaptitudeDeLUsager copie(InaptitudeDeLUsager inaptitude) {
        return InaptitudeDeLUsager.reconstituer(inaptitude.identifiant(), new InaptitudeDeLUsager.Constat(
                inaptitude.usager(), inaptitude.etablissement(), inaptitude.constateeLe(), inaptitude.precision()),
                inaptitude.consignation(), inaptitude.levee().orElse(null));
    }
}
