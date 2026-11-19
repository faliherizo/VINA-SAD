package ca.vinaitsolution.telesoin.domain.dictionnaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Optional;

/** Port du dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034). */
public interface DepotDictionnaire {

    /** Toutes les fiches de l'établissement, correspondances comprises. */
    List<EntreeDuDictionnaire> entrees(IdentifiantEtablissement etablissement);

    Optional<EntreeDuDictionnaire> entree(IdentifiantEtablissement etablissement, IdentifiantValeur valeur);

    /** Crée la fiche ou la remplace; ajoute les correspondances nouvelles et ferme celles qui l'ont été. */
    void enregistrer(EntreeDuDictionnaire entree);
}
