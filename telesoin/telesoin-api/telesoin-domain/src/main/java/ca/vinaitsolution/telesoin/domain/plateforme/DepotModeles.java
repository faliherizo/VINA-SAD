package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/** Port des modèles de paramétrage et des rapports de leurs applications. */
public interface DepotModeles {

    List<ModeleDeParametrage> tous();

    Optional<ModeleDeParametrage> parCode(String code);

    void enregistrer(ModeleDeParametrage modele);

    void conserver(RapportDApplication rapport);

    List<RapportDApplication> rapportsDe(IdentifiantEtablissement etablissement);
}
