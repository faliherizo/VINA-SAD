package ca.vinaitsolution.telesoin.domain.referentiel;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Port des valeurs de référentiels.
 *
 * <p>Contrat : {@link #enregistrer} insère ou met à jour chaque valeur du référentiel, et ne retire
 * jamais rien — l'absence d'une valeur dans l'agrégat ne vaut pas suppression.
 */
public interface DepotReferentiels {

    List<ValeurDeReferentiel> valeurs(IdentifiantEtablissement etablissement, String type);

    void enregistrer(Referentiel referentiel);
}
