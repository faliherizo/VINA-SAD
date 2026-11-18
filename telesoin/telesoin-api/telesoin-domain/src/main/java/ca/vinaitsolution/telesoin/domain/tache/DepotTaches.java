package ca.vinaitsolution.telesoin.domain.tache;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.Optional;
import java.util.UUID;

/** Port des tâches de suivi. */
public interface DepotTaches {

    void enregistrer(Tache tache);

    Optional<Tache> tache(ContexteAutorisation contexte, UUID identifiant);

    /**
     * File des tâches. Le filtre porte sur l'état, l'usager et le porteur ; l'ordre est celui de
     * l'échéance, les plus urgentes d'abord, et il est appliqué en base — trier une page déjà reçue
     * donnerait une liste juste page par page et fausse dans l'ensemble. La portée l'est aussi, sur
     * l'équipe qui porte la tâche.
     */
    Page<Tache> file(ContexteAutorisation contexte, CritereTaches critere, PorteeDeLecture portee,
                     Pagination pagination);

    /** Une tâche déjà ouverte pour ce fait déclencheur — évite d'en créer une par évaluation. */
    Optional<Tache> ouverteFor(ContexteAutorisation contexte, UUID faitDeclencheur);

    CompteursTaches compteurs(ContexteAutorisation contexte, PorteeDeLecture portee);

    record CritereTaches(EtatTache etat, IdentifiantUsager usager, String assigneA,
                         boolean seulementEnRetard) {

        public static CritereTaches aucun() {
            return new CritereTaches(null, null, null, false);
        }
    }

    record CompteursTaches(long ouvertes, long enRetard, long faitesTrenteJours) {
    }
}
