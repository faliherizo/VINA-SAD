package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des sessions d'appel. */
public interface DepotAppels {

    void enregistrer(SessionAppel session);

    Optional<SessionAppel> appel(ContexteAutorisation contexte, UUID identifiant);

    /** Appels encore joignables d'un usager — ce que son écran doit lui proposer de rejoindre. */
    List<SessionAppel> appelsOuvertsDe(ContexteAutorisation contexte, IdentifiantUsager usager);

    Page<SessionAppel> historique(ContexteAutorisation contexte, IdentifiantUsager usager,
                                  Pagination pagination);

    /** Volumétrie des appels, exigée à la section 12 et utile au rapport d'activité. */
    CompteursAppels compteurs(ContexteAutorisation contexte, Instant depuis);

    record CompteursAppels(long ouverts, long aboutis, long manques, Duration dureeTotale) {
    }

    /**
     * Appels encore « ouverts » alors que le délai de réponse est écoulé.
     *
     * <p>Ils n'ont pas été refermés parce que personne ne les a refermés : fermer un onglet ne
     * prévient pas le serveur. Le balayage les rend conformes, faute de quoi l'écran de l'usager
     * finit par proposer de rejoindre des salles vides.
     *
     * <p>Sans contexte d'autorisation : un balayage d'exploitation n'a pas d'utilisateur, et tous
     * les établissements sont traités par le même passage — comme pour les occurrences échues.
     */
    List<SessionAppel> appelsOuvertsExpires(Instant maintenant, int lot);

    /**
     * Conversations « en cours » depuis plus longtemps qu'une conversation ne dure.
     *
     * <p>Même cause que ci-dessus, à l'autre bout du parcours : un participant qui ferme son écran
     * au lieu de raccrocher laisse un appel en conversation pour toujours. La liste des appels
     * rejoignables de l'usager s'en remplissait, et son téléphone annonçait un appel de son équipe
     * plusieurs heures après le raccroché.
     */
    List<SessionAppel> appelsEnCoursAbandonnes(Instant maintenant, int lot);
}
