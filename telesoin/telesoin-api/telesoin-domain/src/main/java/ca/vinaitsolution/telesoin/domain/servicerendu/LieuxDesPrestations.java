package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import java.util.Optional;

/**
 * Port de la localisation du lieu d'une prestation (ADR-0103) : ses coordonnées, si l'adresse est déjà localisée ou
 * que le géocodeur de l'établissement la trouve (ADR-0062). Seule l'adresse est transmise au géocodeur; rien, faute de
 * le trouver, plutôt qu'un lieu inventé.
 */
@FunctionalInterface
public interface LieuxDesPrestations {

    Optional<Coordonnees> localiser(IdentifiantEtablissement etablissement, String lieu);
}
