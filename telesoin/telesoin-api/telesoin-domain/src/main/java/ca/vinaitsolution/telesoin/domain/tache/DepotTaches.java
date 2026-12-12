package ca.vinaitsolution.telesoin.domain.tache;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Port des tâches de suivi. */
public interface DepotTaches {

    /**
     * Enregistre l'état courant de la tâche et ajoute à son historique celles de ses
     * {@link Tache#transitionsEmpruntees() transitions empruntées} qui n'y sont pas encore : un
     * second enregistrement de la même tâche n'écrit aucune ligne d'historique (DYN-08).
     */
    void enregistrer(Tache tache);

    /**
     * L'historique conservé de la tâche, dans l'ordre où ses pas ont été faits; vide pour une tâche
     * d'un autre établissement.
     */
    HistoriqueDeTache historique(ContexteAutorisation contexte, UUID tache);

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

    /**
     * Les compteurs de la file; {@code aVoir} compte, parmi ses tâches ouvertes, celles que la personne du contexte
     * n'a encore jamais ouvertes (US-632) : c'est lui que porte la pastille « Tâches », qui doit tomber quand on ouvre
     * une tâche et monter quand une nouvelle arrive.
     */
    CompteursTaches compteurs(ContexteAutorisation contexte, PorteeDeLecture portee);

    /**
     * Consigne que la personne du contexte a ouvert la tâche (US-632). Une seconde ouverture ne change rien : la tâche
     * est vue une fois pour toutes, par personne — l'ouvrir sur le téléphone vaut pour le poste, et l'inverse.
     */
    void consignerLaConsultation(ContexteAutorisation contexte, UUID tache, Instant consulteeA);

    /** Parmi ces tâches, celles que la personne du contexte a déjà ouvertes. */
    Set<UUID> consulteesParmi(ContexteAutorisation contexte, Collection<UUID> taches);

    record CritereTaches(EtatTache etat, IdentifiantUsager usager, String assigneA,
                         boolean seulementEnRetard) {

        public static CritereTaches aucun() {
            return new CritereTaches(null, null, null, false);
        }
    }

    /**
     * @param aVoir les tâches ouvertes de la file que la personne n'a pas encore ouvertes (US-632)
     */
    record CompteursTaches(long ouvertes, long enRetard, long faitesTrenteJours, long aVoir) {
    }
}
