package ca.vinaitsolution.telesoin.domain.tenant;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/**
 * Registre des établissements.
 *
 * <p>Seul port du domaine dont les méthodes ne portent pas de contexte d'autorisation : il n'est
 * atteint que par les cas d'utilisation de l'exploitant, qui vérifient eux-mêmes le rôle. Le
 * cloisonnement n'a pas de sens ici — c'est justement le registre <em>des</em> cloisons.
 */
public interface DepotEtablissements {

    List<Etablissement> tous();

    Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant);

    void enregistrer(Etablissement etablissement);
}
