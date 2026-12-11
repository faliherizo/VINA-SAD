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
 *
 * <p>Les modifications de l'établissement sur ce qui est confié (US-617, ADR-0218) viennent des sources inscrites,
 * sur les seuls mandats en cours dont l'usager admet le partage; le fil refuse toute modification qui nommerait un
 * autre partenaire.
 */
final class AvisDuPortail {

    private final AccesAuxPartenaires acces;
    private final ContexteAutorisation contexte;
    private final FilDesAvis fil;
    private final SourcesDesAvis sources;

    AvisDuPortail(AccesAuxPartenaires acces, ContexteAutorisation contexte, Instant maintenant,
                  SourcesDesAvis sources) {
        this.acces = acces;
        this.contexte = contexte;
        this.fil = new FilDesAvis(maintenant);
        this.sources = sources;
    }

    List<FilDesAvis.Avis> composer(UUID partenaire, List<OrientationDeDemande> orientations, List<Mandat> mandats,
                                   List<EntenteDePartenariat> ententes) {
        modifications(partenaire, mandats);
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

    private void modifications(UUID partenaire, List<Mandat> mandats) {
        SourceDesAvis.SuiviDuPartenaire suivi = new SourceDesAvis.SuiviDuPartenaire(partenaire, mandats.stream()
                .filter(Mandat::estEnCours).filter(mandat -> acces.admetLePartage(contexte, mandat.usager())).toList(),
                usager -> acces.admetLePartage(contexte, usager), acces.horloge(contexte));
        sources.sources().forEach(source -> source.modifications(contexte, suivi)
                .forEach(modification -> fil.modification(partenaire, modification)));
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
