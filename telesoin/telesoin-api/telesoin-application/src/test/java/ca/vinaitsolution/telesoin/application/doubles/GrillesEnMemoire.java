package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.facturation.DepotGrillesTarifaires;
import ca.vinaitsolution.telesoin.domain.facturation.GrilleTarifaire;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Les grilles tarifaires et leurs tarifs, en mémoire (US-469). */
public final class GrillesEnMemoire implements DepotGrillesTarifaires {

    public final List<GrilleTarifaire> grilles = new ArrayList<>();
    public final List<Tarif> tarifs = new ArrayList<>();

    @Override
    public void mettreEnVigueur(GrilleTarifaire grille, List<Tarif> lesTarifs) {
        grilles.add(grille);
        tarifs.addAll(lesTarifs);
    }

    @Override
    public List<GrilleTarifaire> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return grilles.stream().filter(grille -> grille.partenaire().equals(partenaire)
                        && grille.etablissement().equals(contexte.etablissement()))
                .sorted(Comparator.comparingInt(GrilleTarifaire::numero).reversed()).toList();
    }
}
