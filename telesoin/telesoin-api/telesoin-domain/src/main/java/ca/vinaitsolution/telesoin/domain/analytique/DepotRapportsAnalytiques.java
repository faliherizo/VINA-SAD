package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des rapports composés dans le constructeur et enregistrés (critère 11.3, ADR-0098). */
public interface DepotRapportsAnalytiques {

    /** Crée le rapport, ou remplace celui du même identifiant dans le même établissement. */
    void enregistrer(RapportAnalytique rapport);

    Optional<RapportAnalytique> rapport(IdentifiantEtablissement etablissement, UUID identifiant);

    /** Les rapports de cette personne et ceux partagés à l'établissement, par nom. */
    List<RapportAnalytique> visibles(IdentifiantEtablissement etablissement, String utilisateur);

    /** Vrai si cet auteur a déjà un autre rapport de ce nom dans l'établissement. */
    boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf);

    void supprimer(IdentifiantEtablissement etablissement, UUID identifiant);
}
