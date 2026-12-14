package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Liaisons préparées en mémoire, avec l'unicité que la base porte : une seule ouverte par compte (ADR-0261). */
public class LiaisonsPrepareesEnMemoire implements DepotLiaisonsPreparees {

    private final Map<UUID, LiaisonPreparee> contenu = new LinkedHashMap<>();

    @Override
    public List<LiaisonPreparee> ouvertes(IdentifiantEtablissement etablissement) {
        return contenu.values().stream()
                .filter(liaison -> liaison.etablissement().equals(etablissement) && liaison.estOuverte()).toList();
    }

    @Override
    public void enregistrer(LiaisonPreparee liaison) {
        boolean autreOuverte = liaison.estOuverte() && ouvertes(liaison.etablissement()).stream()
                .anyMatch(existante -> existante.compte().equals(liaison.compte())
                        && !existante.identifiant().equals(liaison.identifiant()));
        if (autreOuverte) {
            throw new IllegalStateException("deux liaisons préparées ouvertes pour " + liaison.compte());
        }
        contenu.put(liaison.identifiant(), liaison);
    }

    /** Toutes, closes comprises : ce que l'essai observe. */
    public List<LiaisonPreparee> toutes() {
        return List.copyOf(contenu.values());
    }
}
