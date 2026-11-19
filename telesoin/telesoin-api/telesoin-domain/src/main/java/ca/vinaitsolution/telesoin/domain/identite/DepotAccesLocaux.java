package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Inventaire des accès locaux autorisés — port du domaine.
 *
 * <p>Seules les autorisations <strong>non retirées</strong> sont rendues. Un retrait ne s'efface
 * pas : il se date et se signe, pour que l'inventaire réponde encore, des mois plus tard, à « qui
 * avait ce droit, et jusqu'à quand ? ».
 */
public interface DepotAccesLocaux {

    Optional<AccesLocalAutorise> de(IdentifiantEtablissement etablissement, String compte);

    List<AccesLocalAutorise> deLEtablissement(IdentifiantEtablissement etablissement);

    void enregistrer(AccesLocalAutorise acces);

    void retirer(IdentifiantEtablissement etablissement, String compte, String retirePar, Instant retireLe);
}
