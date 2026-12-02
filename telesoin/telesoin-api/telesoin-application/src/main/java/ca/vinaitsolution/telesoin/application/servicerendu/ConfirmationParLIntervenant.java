package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;

/**
 * L'intervenant confirme le service qu'il a rendu (critère 7.6) : il lui faut la permission de confirmer,
 * et d'être assigné à l'occurrence — on ne confirme pas la visite d'un autre.
 */
final class ConfirmationParLIntervenant implements MecanismeDeConfirmation {

    @Override
    public ModeDeConfirmation mode() {
        return ModeDeConfirmation.PAR_L_INTERVENANT;
    }

    @Override
    public boolean permet(ContexteAutorisation contexte, OccurrencePrevue prevue, AccesAuxServicesRendus acces) {
        return contexte.possedePermission("services-rendus.services.confirmer", Role.ROLE_TS_INTERVENANT)
                && AccesAuxServicesRendus.participe(contexte, prevue);
    }

    @Override
    public AccesRefuse refus() {
        return new AccesRefuse("refus.application.servicerendu.seul-intervenant-assigne-confirme",
                "Seul un intervenant assigné à l'occurrence, et qui a la permission de confirmer, confirme lui-même "
                        + "le service.");
    }
}
