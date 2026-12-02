package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDePosition;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.PositionALaConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDePosition;
import java.util.Optional;

/**
 * L'intervenant assigné confirme sur place, sa position relevée à la confirmation (critère 7.6, ADR-0103) : il lui faut
 * la permission de confirmer par géolocalisation et d'être assigné à l'occurrence. La position est comparée au lieu de
 * la prestation, à la tolérance de l'établissement; seul le constat et la distance arrondie restent. Un refus de la
 * permission à l'appareil ne bloque pas la confirmation : il est consigné comme tel.
 */
final class ConfirmationGeolocalisee implements MecanismeDeConfirmation {

    private final OutilsDesPreuves outils;

    ConfirmationGeolocalisee(OutilsDesPreuves outils) {
        this.outils = outils;
    }

    @Override
    public ModeDeConfirmation mode() {
        return ModeDeConfirmation.GEOLOCALISATION;
    }

    @Override
    public boolean permet(ContexteAutorisation contexte, OccurrencePrevue prevue, AccesAuxServicesRendus acces) {
        return contexte.possedePermission("services-rendus.services.confirmer-par-geolocalisation",
                Role.ROLE_TS_INTERVENANT) && AccesAuxServicesRendus.participe(contexte, prevue);
    }

    @Override
    public AccesRefuse refus() {
        return new AccesRefuse("refus.application.servicerendu.seul-intervenant-assigne-confirme-par-geolocalisation",
                "Seul un intervenant assigné à l'occurrence, et qui a la permission de confirmer par géolocalisation, "
                        + "confirme sur place.");
    }

    @Override
    public Optional<PreuveDeConfirmation> preuve(DemandeDePreuve demande) {
        CommandePreuve.PositionRelevee relevee = demande.preuve().map(CommandePreuve::position)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.servicerendu.relevez-votre-position-dites-pourquoi-appareil",
                        "Relevez votre position, ou dites pourquoi l'appareil n'en a "
                        + "pas."));
        ReglesDePosition regles = demande.acces().regles(demande.contexte()).position();
        if (relevee.indisponible() != null) {
            return Optional.of(PositionALaConfirmation.sansReleve(raison(relevee.indisponible()), regles));
        }
        if (relevee.latitude() == null || relevee.longitude() == null || relevee.precisionMetres() == null) {
            throw new RegleMetierViolee("refus.application.servicerendu.position-relevee-sa-latitude-sa-longitude-son",
                    "Une position relevée a sa latitude, sa longitude et son incertitude.");
        }
        String lieu = demande.constat().realisation().map(Realisation::lieu).orElse(demande.prevue().lieu());
        return Optional.of(PositionALaConfirmation.evaluer(new Coordonnees(relevee.latitude(), relevee.longitude()),
                relevee.precisionMetres(), outils.lieux().localiser(demande.contexte().etablissement(), lieu),
                regles));
    }

    private static ConstatDePosition raison(String indisponible) {
        try {
            return ConstatDePosition.valueOf(indisponible);
        } catch (IllegalArgumentException inconnue) {
            throw new RegleMetierViolee("refus.application.servicerendu.sans-position-appareil-dit-pourquoi-permission",
                    "Sans position, l'appareil dit pourquoi : permission refusée, ou position "
                    + "indisponible.");
        }
    }
}
