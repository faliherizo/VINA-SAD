package ca.vinaitsolution.telesoin.application.securite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDObservation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.securite.DepotEvenementsDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.EvenementDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.Observation;
import ca.vinaitsolution.telesoin.domain.securite.Signature;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * FONC-S08 (Contrat 10.23.05) — lecture du registre des événements de sécurité, et observations de
 * l'organisme.
 *
 * <p>Deux lecteurs, deux portées : l'exploitation lit tout le registre qu'elle tient; l'administration
 * d'un établissement ne lit que les événements de son établissement — l'identifiant d'un événement ne
 * traverse pas les cloisons — et peut y ajouter une observation, sans rien y modifier. Les
 * consultations sont journalisées : la confidentialité de l'événement (10.23.05 a) commence par savoir
 * qui l'a lu.
 */
public class ConsulterLeRegistreDeSecurite {

    private final DepotEvenementsDeSecurite depot;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public ConsulterLeRegistreDeSecurite(DepotEvenementsDeSecurite depot, Clock horloge,
                                         Supplier<UUID> identifiants) {
        this.depot = depot;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    @Journalise(ActeJournalise.CONSULTER_LES_EVENEMENTS_DE_SECURITE)
    public List<VueEvenementDeSecurite> pourLExploitation(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return vues(depot.tous());
    }

    @Journalise(ActeJournalise.CONSULTER_LES_EVENEMENTS_DE_SECURITE)
    public List<VueEvenementDeSecurite> pourLEtablissement(ContexteAutorisation contexte) {
        contexte.exigerPermission("plateforme.evenements-securite.consulter", Role.ROLE_TS_ADMINISTRATION);
        return vues(depot.de(contexte.etablissement()));
    }

    @Journalise(ActeJournalise.OBSERVER_UN_EVENEMENT_DE_SECURITE)
    public VueEvenementDeSecurite observer(ContexteAutorisation contexte, UUID evenement,
                                           DemandeDObservation demande) {
        contexte.exigerPermission("plateforme.evenements-securite.observer", Role.ROLE_TS_ADMINISTRATION);
        EvenementDeSecurite courant = depot.de(contexte.etablissement(), evenement)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.securite.aucun-evenement-securite-votre-etablissement",
                        "Aucun événement de sécurité « {{evenement}} » pour votre établissement.",
                        ParametreDeRefus.texte("evenement", String.valueOf(evenement))));
        Observation observation = new Observation(identifiants.get(), demande.texte(),
                new Signature(contexte.identifiantUtilisateur(), horloge.instant()));
        EvenementDeSecurite observe = courant.inscrire(observation);
        depot.inscrire(evenement, observation);
        return VueEvenementDeSecurite.de(observe, observation.signature().a());
    }

    private List<VueEvenementDeSecurite> vues(List<EvenementDeSecurite> evenements) {
        Instant maintenant = horloge.instant();
        return evenements.stream().map(evenement -> VueEvenementDeSecurite.de(evenement, maintenant)).toList();
    }
}
