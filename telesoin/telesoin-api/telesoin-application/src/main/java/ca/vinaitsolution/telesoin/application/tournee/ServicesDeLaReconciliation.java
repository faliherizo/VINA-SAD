package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Port vers les services rendus pour la réconciliation d'une saisie de terrain (critère 6.9, ADR-0084) : lire
 * l'état de la visite tel que la personne a le droit de le voir, et y verser la confirmation retenue. Les droits,
 * la portée d'équipe et les règles sont ceux de ce module.
 */
public interface ServicesDeLaReconciliation {

    /**
     * L'état de la visite et de son service rendu.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.AccesRefuse si la personne ne peut pas le lire
     */
    EtatDuService etat(ContexteAutorisation contexte, UUID occurrence);

    /**
     * Verse la confirmation : la confirme si personne ne l'a fait, en propose sinon la correction, par le
     * mécanisme que la personne peut employer — elle-même si elle est assignée, la saisie a posteriori sinon,
     * d'après la provenance donnée.
     */
    void verser(ContexteAutorisation contexte, UUID occurrence, SaisieDeConfirmation saisie, String provenance);

    /**
     * La visite et ce qui en est constaté au serveur.
     *
     * @param constate la version en vigueur du service rendu, si quelqu'un l'a confirmé
     * @param libelles libellés des statuts, motifs et types de note, par identifiant : de quoi dire la saisie en
     *                 mots plutôt qu'en identifiants
     */
    record EtatDuService(LocalDate jour, LocalDateTime debutPrevu, LocalDateTime finPrevue, String service,
                         Optional<ServiceConstate> constate, Map<UUID, String> libelles) {

        public EtatDuService {
            constate = constate == null ? Optional.empty() : constate;
            libelles = libelles == null ? Map.of() : Map.copyOf(libelles);
        }
    }

    /** La version en vigueur du service rendu : son numéro, son état, et ce qu'elle affirme. */
    record ServiceConstate(int numero, String situation, String statut, LocalDateTime debut, LocalDateTime fin,
                           Long dureeMinutes, String motif, String precision, String auteur) {
    }
}
