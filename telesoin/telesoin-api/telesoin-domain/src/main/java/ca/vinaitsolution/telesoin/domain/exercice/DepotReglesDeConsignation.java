package ca.vinaitsolution.telesoin.domain.exercice;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/** Port des règles de consignation, en ajout seul : définir, c'est ajouter une définition plus récente. */
public interface DepotReglesDeConsignation {

    void definir(RegleDeConsignation regle);

    /** La définition la plus récente de cette règle, si l'établissement en a donné une. */
    Optional<RegleDeConsignation> enVigueur(IdentifiantEtablissement etablissement, NatureDeConsignation nature,
                                            String reference);

    /** La définition la plus récente de chaque règle de l'établissement. */
    List<RegleDeConsignation> enVigueur(IdentifiantEtablissement etablissement);
}
