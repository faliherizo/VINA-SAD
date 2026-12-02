package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import java.util.Optional;

/**
 * Une personne de l'équipe appelle l'usager pour confirmer le service, et consigne l'appel (critère 7.6, ADR-0103) :
 * il lui faut la permission de consigner un appel de confirmation, que son rôle peut limiter aux occurrences de ses
 * équipes, sur une occurrence qui a un usager. L'appel est consigné, non passé : une téléphonie intégrée serait un
 * adaptateur de plus, derrière ce même mécanisme.
 */
final class AppelDeConfirmationConsigne implements MecanismeDeConfirmation {

    @Override
    public ModeDeConfirmation mode() {
        return ModeDeConfirmation.APPEL_DE_CONFIRMATION;
    }

    @Override
    public boolean permet(ContexteAutorisation contexte, OccurrencePrevue prevue, AccesAuxServicesRendus acces) {
        return contexte.possedePermission("services-rendus.services.consigner-un-appel-de-confirmation",
                Role.ROLE_TS_PILOTAGE) && acces.couvre(contexte, AccesAuxServicesRendus.CONSIGNER_UN_APPEL,
                prevue.equipe()) && prevue.usager().isPresent();
    }

    @Override
    public AccesRefuse refus() {
        return new AccesRefuse("refus.application.servicerendu.appel-confirmation-demande-permission-consigner",
                "La confirmation par appel demande la permission de consigner un appel de confirmation pour cette "
                        + "équipe, sur l'occurrence d'un usager.");
    }

    @Override
    public Optional<PreuveDeConfirmation> preuve(DemandeDePreuve demande) {
        CommandePreuve.AppelConsigne appel = demande.preuve().map(CommandePreuve::appel)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.servicerendu.consignez-appel-quand-joint-non-ressort",
                        "Consignez l'appel : quand, joint ou non, et ce qu'il en "
                        + "ressort."));
        if (appel.appeleLe() == null || appel.joint() == null) {
            throw new RegleMetierViolee("refus.application.servicerendu.dites-quand-appel-eu-lieu-joint-quelqu",
                    "Dites quand l'appel a eu lieu, et s'il a joint quelqu'un.");
        }
        return Optional.of(new AppelDeConfirmation(appel.appeleLe().atZone(demande.acces().fuseau(demande.contexte()))
                .toInstant(), appel.joint(), Optional.ofNullable(appel.interlocuteur()), appel.issue()));
    }
}
