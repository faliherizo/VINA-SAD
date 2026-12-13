package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesAuPortail;
import ca.vinaitsolution.telesoin.domain.usager.DepotDemandesDAcces;
import java.time.Clock;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Le dépôt d'une demande d'accès au portail par l'usager, sans session (US-650, ADR-0244) : elle entre dans la file de
 * l'établissement, et c'est tout. Rien n'est lu du dossier, rien n'est envoyé, aucun compte ne s'ouvre : le traitement
 * vient plus tard, hors de la requête ({@link TraiterLesDemandesDAcces}), pour que la réponse soit la même, au même
 * coût, qu'une fiche concorde ou non.
 *
 * <p>Le contexte est celui du système dans l'établissement choisi : le journal en garde la trace, sans rien de ce que
 * l'usager a saisi.
 */
public class DeposerUneDemandeDAcces {

    private final DepotDemandesDAcces demandes;
    private final DelaisDesDemandesDAcces delais;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public DeposerUneDemandeDAcces(DepotDemandesDAcces demandes, DelaisDesDemandesDAcces delais, Clock horloge,
                                   Supplier<UUID> identifiants) {
        this.demandes = demandes;
        this.delais = delais;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    @Journalise(ActeJournalise.RECEVOIR_UNE_DEMANDE_D_ACCES)
    public void deposer(ContexteAutorisation contexte, DemandeDAccesAuPortail.Saisie saisie) {
        demandes.enregistrer(DemandeDAccesAuPortail.recevoir(identifiants.get(), contexte.etablissement(), saisie,
                horloge.instant(), delais.retenu(contexte.etablissement())));
    }
}
