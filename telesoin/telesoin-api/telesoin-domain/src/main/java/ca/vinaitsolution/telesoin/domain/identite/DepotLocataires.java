package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/**
 * Port de l'inventaire des locataires.
 *
 * <p>Sans contexte d'autorisation : on l'interroge <em>avant</em> d'avoir un contexte — c'est
 * l'ouverture de session qui a besoin de savoir si l'établissement du compte est encore raccordé.
 * Un port qui exigerait le contexte rendrait la vérification impossible au moment où elle compte.
 */
public interface DepotLocataires {

    Optional<Locataire> parIdentifiant(IdentifiantEtablissement identifiant);

    List<Locataire> tous();

    void enregistrer(Locataire locataire);
}
