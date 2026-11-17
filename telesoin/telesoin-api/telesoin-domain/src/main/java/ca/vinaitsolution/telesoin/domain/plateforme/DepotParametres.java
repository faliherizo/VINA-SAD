package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/** Port de l'historique des paramètres : on y ajoute, on n'y modifie ni n'y retire rien. */
public interface DepotParametres {

    List<ValeurDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module);

    void ajouter(IdentifiantEtablissement etablissement, ValeurDeParametre valeur);
}
