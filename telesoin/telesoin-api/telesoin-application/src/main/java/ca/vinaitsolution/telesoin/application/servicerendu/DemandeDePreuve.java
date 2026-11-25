package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import java.util.Optional;

/** Ce qu'un mécanisme lit pour produire sa preuve (ADR-0103) : la personne, l'occurrence, ce qu'elle affirme. */
record DemandeDePreuve(ContexteAutorisation contexte, OccurrencePrevue prevue, ConstatDuService constat,
                       Optional<CommandePreuve> preuve, AccesAuxServicesRendus acces) {
}
