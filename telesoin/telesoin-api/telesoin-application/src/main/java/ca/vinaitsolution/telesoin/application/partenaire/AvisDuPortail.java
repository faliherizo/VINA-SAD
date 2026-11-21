package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.CoteDeLEchange;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FilDesAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Compose les avis du portail d'un partenaire (critère 8.6, ADR-0047) à partir des faits : orientations,
 * mandats, messages de l'établissement, prises en charge et ententes. Une échéance de demande n'est relue que
 * si l'usager admet le partage avec les partenaires.
 */
final class AvisDuPortail {

    private final AccesAuxPartenaires acces;
    private final ContexteAutorisation contexte;
    private final FilDesAvis fil;

    AvisDuPortail(AccesAuxPartenaires acces, ContexteAutorisation contexte, Instant maintenant) {
        this.acces = acces;
        this.contexte = contexte;
        this.fil = new FilDesAvis(maintenant);
    }

    List<FilDesAvis.Avis> composer(List<OrientationDeDemande> orientations, List<Mandat> mandats,
                                   List<EntenteDePartenariat> ententes) {
        orientations.forEach(this::orientation);
        mandats.forEach(this::mandat);
        List<UUID> identifiants = mandats.stream().map(Mandat::identifiant).toList();
        acces.sources().mandats().messages(contexte, identifiants).stream()
                .filter(message -> message.cote() == CoteDeLEchange.ETABLISSEMENT)
                .forEach(message -> fil.fait(NatureDAvis.MESSAGE_RECU, message.mandat(), message.ecritLe()));
        acces.sources().mandats().signalements(contexte, identifiants).stream()
                .forEach(signalement -> signalement.priseEnCharge().map(Signalement.PriseEnCharge::le)
                        .ifPresent(le -> fil.fait(NatureDAvis.SIGNALEMENT_PRIS_EN_CHARGE, signalement.mandat(), le)));
        ententes.forEach(entente -> entente.fin().ifPresent(fin -> fil.finDEntente(entente.identifiant(),
                fin.atStartOfDay(acces.horloge(contexte).getZone()).toInstant())));
        return fil.avis();
    }

    private void orientation(OrientationDeDemande orientation) {
        if (orientation.estEnAttenteDeReponse()) {
            fil.demandeEnAttente(orientation.identifiant(), orientation.proposition().le());
        } else if (orientation.statut() == StatutDOrientation.RETIREE) {
            fil.fait(NatureDAvis.DEMANDE_RETIREE, orientation.identifiant(),
                    orientation.reponseDonnee().orElseThrow().le());
        }
    }

    private void mandat(Mandat mandat) {
        if (!mandat.estEnCours()) {
            fil.fait(NatureDAvis.MANDAT_TERMINE, mandat.identifiant(), mandat.fin().orElseThrow().le());
            return;
        }
        if (acces.admetLePartage(contexte, mandat.usager())) {
            acces.sources().ailleurs().demandes().demande(contexte, mandat.demande())
                    .flatMap(DemandeDeService::echeance)
                    .ifPresent(echeance -> fil.echeanceDeLaDemande(mandat.identifiant(), echeance));
        }
    }
}
