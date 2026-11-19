package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Port des vues de rapport enregistrées (critère 11.2 du Devis, ADR-0034). */
public interface DepotVuesEnregistrees {

    /** Crée la vue, ou remplace celle du même identifiant dans le même établissement. */
    void enregistrer(VueEnregistree vue);

    Optional<VueEnregistree> vue(IdentifiantEtablissement etablissement, UUID identifiant);

    /**
     * Les vues de l'établissement que cette personne voit : les siennes, celles partagées à
     * l'établissement, et celles partagées à l'une de ces équipes — par nom.
     */
    List<VueEnregistree> visibles(IdentifiantEtablissement etablissement, String utilisateur,
                                  Set<IdentifiantEquipe> equipes);

    /** Vrai si cet auteur a déjà une autre vue de ce nom dans l'établissement. */
    boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf);

    void supprimer(IdentifiantEtablissement etablissement, UUID identifiant);
}
