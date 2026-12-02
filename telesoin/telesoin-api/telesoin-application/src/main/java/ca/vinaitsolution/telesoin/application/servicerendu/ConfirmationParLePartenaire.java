package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;

/**
 * Le partenaire confirme le service qu'il a rendu (critère 8.5 du Devis, ADR-0047) : il lui faut agir au nom
 * d'un partenaire dont le type confirme les services, et qu'un de ses mandats porte sur la demande de
 * l'occurrence et la couvrait à son début prévu. Un mécanisme de plus au registre, sans toucher aux autres.
 */
final class ConfirmationParLePartenaire implements MecanismeDeConfirmation {

    @Override
    public ModeDeConfirmation mode() {
        return ModeDeConfirmation.PAR_LE_PARTENAIRE;
    }

    @Override
    public boolean permet(ContexteAutorisation contexte, OccurrencePrevue prevue, AccesAuxServicesRendus acces) {
        return acces.mandatCouvre(contexte, prevue);
    }

    @Override
    public AccesRefuse refus() {
        return new AccesRefuse("refus.application.servicerendu.seul-partenaire-sous-mandat-confirme",
                "Seul un partenaire à qui la demande de cette occurrence est confiée par un mandat confirme lui-même "
                        + "le service.");
    }
}
