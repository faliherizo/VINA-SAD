package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import java.util.Optional;

/**
 * Les contrôles qui précèdent toute confirmation (critère 7.6, ADR-0043) : l'occurrence lisible et saisissable, le
 * mécanisme offert et permis, l'occurrence active et pas encore confirmée, le constat valide. La confirmation elle-même
 * et l'ouverture d'une signature sur place (ADR-0209) passent par les mêmes : on ne fait signer à l'usager que ce qui
 * pourrait être confirmé.
 */
final class PreparationDeLaConfirmation {

    private final AccesAuxServicesRendus acces;
    private final MecanismesDeConfirmation mecanismes;
    private final ConstatsSaisis constats;

    PreparationDeLaConfirmation(AccesAuxServicesRendus acces, MecanismesDeConfirmation mecanismes,
                                ConstatsSaisis constats) {
        this.acces = acces;
        this.mecanismes = mecanismes;
        this.constats = constats;
    }

    /** Ce qu'un mécanisme lit pour produire sa preuve, une fois tous les contrôles passés. */
    DemandeDePreuve preparer(ContexteAutorisation contexte, String occurrence, CommandeConstat commande) {
        if (commande == null || commande.mode() == null) {
            throw new RegleMetierViolee("refus.application.servicerendu.choisissez-mecanisme-confirmation",
                    "Choisissez le mécanisme de confirmation.");
        }
        OccurrencePrevue prevue = commande.mode() == ModeDeConfirmation.PAR_LE_PARTENAIRE
                ? acces.occurrenceDuPartenaire(contexte, occurrence)
                : acces.occurrence(contexte, occurrence, AccesAuxServicesRendus.SAISIR);
        mecanismes.exiger(commande.mode(), contexte, prevue, acces, acces.regles(contexte));
        prevue.exigerActive();
        if (acces.sources().services().deLOccurrence(contexte, prevue.identifiant()).isPresent()) {
            throw new RegleMetierViolee("refus.application.servicerendu.service-deja-confirme-proposez-plutot-correction",
                    "Ce service est déjà confirmé : proposez plutôt une correction.");
        }
        ConstatDuService constat = constats.constat(contexte, prevue, commande);
        return new DemandeDePreuve(contexte, prevue, constat, Optional.ofNullable(commande.preuve()), acces);
    }
}
