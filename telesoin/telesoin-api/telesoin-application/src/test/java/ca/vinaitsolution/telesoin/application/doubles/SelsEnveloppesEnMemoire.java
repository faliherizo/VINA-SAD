package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Versions enveloppées du sel en mémoire, fidèles au dépôt : en ajout seul, une version par établissement. */
public class SelsEnveloppesEnMemoire implements DepotSelsEnveloppes {

    private final List<SelEnveloppe> sels = new ArrayList<>();

    @Override
    public synchronized boolean ajouterSiAbsente(SelEnveloppe sel) {
        boolean presente = sels.stream().anyMatch(existant -> existant.etablissement().equals(sel.etablissement())
                && existant.version() == sel.version());
        if (presente) {
            return false;
        }
        sels.add(sel);
        return true;
    }

    @Override
    public synchronized List<SelEnveloppe> versions(IdentifiantEtablissement etablissement) {
        return sels.stream().filter(sel -> sel.etablissement().equals(etablissement))
                .sorted(Comparator.comparingInt(SelEnveloppe::version)).toList();
    }
}
