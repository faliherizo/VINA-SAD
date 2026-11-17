package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.donnees.DepotFinsDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Fins de contrat en mémoire (FONC-S05), fidèles au port : ce qui est inscrit ne se réécrit pas — un
 * second engagement garde l'échéance du premier, une remise ou un accusé déjà présents demeurent.
 */
public final class FinsDeContratEnMemoire implements DepotFinsDeContrat {

    private final Map<IdentifiantEtablissement, FinDeContrat> contenu = new HashMap<>();

    @Override
    public void enregistrer(FinDeContrat fin) {
        FinDeContrat present = contenu.get(fin.etablissement());
        if (present == null) {
            contenu.put(fin.etablissement(), fin);
            return;
        }
        contenu.put(fin.etablissement(), new FinDeContrat(present.etablissement(), present.engagement(),
                present.remise().or(fin::remise), present.accuse().or(fin::accuse)));
    }

    @Override
    public Optional<FinDeContrat> de(IdentifiantEtablissement etablissement) {
        return Optional.ofNullable(contenu.get(etablissement));
    }
}
