package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;

/**
 * Une personne de l'administration saisit le service a posteriori (critère 7.6), d'après une pièce qu'elle
 * cite : il lui faut la permission de saisir, que son rôle peut limiter aux occurrences de ses équipes.
 */
final class SaisieAdministrative implements MecanismeDeConfirmation {

    @Override
    public ModeDeConfirmation mode() {
        return ModeDeConfirmation.SAISIE_ADMINISTRATIVE;
    }

    @Override
    public boolean permet(ContexteAutorisation contexte, OccurrencePrevue prevue, AccesAuxServicesRendus acces) {
        return contexte.possedePermission("services-rendus.services.saisir", Role.ROLE_TS_PILOTAGE)
                && acces.couvre(contexte, AccesAuxServicesRendus.SAISIR, prevue.equipe());
    }

    @Override
    public AccesRefuse refus() {
        return new AccesRefuse("refus.application.servicerendu.saisie-a-posteriori-demande-permission",
                "La saisie a posteriori demande la permission de saisir les services rendus de cette équipe.");
    }
}
