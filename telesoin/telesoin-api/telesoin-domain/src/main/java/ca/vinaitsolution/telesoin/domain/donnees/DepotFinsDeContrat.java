package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/**
 * Suivi des fins de contrat, en ajout seul : l'engagement, la remise et l'accusé s'inscrivent chacun
 * une fois, et rien de ce qui est inscrit n'est réécrit.
 */
public interface DepotFinsDeContrat {

    /** Inscrit ce que la fin de contrat porte et que le registre n'a pas encore; n'écrase rien. */
    void enregistrer(FinDeContrat finDeContrat);

    Optional<FinDeContrat> de(IdentifiantEtablissement etablissement);
}
