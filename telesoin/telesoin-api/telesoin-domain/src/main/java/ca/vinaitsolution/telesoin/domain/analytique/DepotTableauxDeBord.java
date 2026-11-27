package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des tableaux de bord composés par l'établissement (critère 11.3, ADR-0139). */
public interface DepotTableauxDeBord {

    /** Crée le tableau, ou remplace celui du même identifiant dans le même établissement. */
    void enregistrer(TableauDeBord tableau);

    Optional<TableauDeBord> tableau(IdentifiantEtablissement etablissement, UUID identifiant);

    /** Les tableaux de cette personne, puis ceux partagés à l'établissement, par nom. */
    List<TableauDeBord> visibles(IdentifiantEtablissement etablissement, String utilisateur);

    /** Vrai si cet auteur a déjà un autre tableau de ce nom dans l'établissement. */
    boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf);

    void supprimer(IdentifiantEtablissement etablissement, UUID identifiant);
}
