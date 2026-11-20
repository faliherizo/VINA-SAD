package ca.vinaitsolution.telesoin.domain.exercice;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/** Port du registre des champs d'exercice attribués, en ajout seul. */
public interface DepotChampsDExercice {

    void inscrire(MouvementDExercice mouvement);

    /** Les mouvements d'un compte, dans leur ordre d'inscription. */
    List<MouvementDExercice> mouvements(IdentifiantEtablissement etablissement, String compte);
}
