package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;

/** Port du registre des autorisations d'IA : on y inscrit, on y ajoute des décisions, on n'y efface rien. */
public interface DepotAutorisationsIa {

    /** Registre de l'établissement; vide, jamais absent, s'il n'y a rien d'inscrit. */
    RegistreDesAutorisationsIa de(IdentifiantEtablissement etablissement);

    void inscrire(IdentifiantEtablissement etablissement, AutorisationIa autorisation);

    void ajouterDecision(UUID autorisation, DecisionDeLOrganisme decision);
}
