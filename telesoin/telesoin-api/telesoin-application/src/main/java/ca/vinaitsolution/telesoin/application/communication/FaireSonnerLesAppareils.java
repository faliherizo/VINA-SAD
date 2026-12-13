package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.AppareilDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.DepotAppareilsDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.IssueDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.RegleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Faire sonner — ou taire — les téléphones inscrits au dossier d'un appel (US-634, ADR-0251).
 *
 * <p>Effet de bord de chaque geste sur un appel, jamais sa condition : une voie en panne ne fait pas échouer l'appel,
 * elle se compte au bilan. Chaque appareil passe par la voie qu'il a déclarée; une voie sans passerelle configurée se
 * compte en échec plutôt que de lever. Un jeton que la voie dit périmé est retiré, pour ne plus la solliciter.
 */
public class FaireSonnerLesAppareils {

    private final DepotAppareilsDeSonnerie appareils;
    private final DepotConsentements consentements;
    private final Map<VoieDeSonnerie, PasserelleDeSonnerie> passerelles = new EnumMap<>(VoieDeSonnerie.class);
    private final Clock horloge;

    public FaireSonnerLesAppareils(DepotAppareilsDeSonnerie appareils, DepotConsentements consentements,
                                   List<PasserelleDeSonnerie> passerelles, Clock horloge) {
        this.appareils = appareils;
        this.consentements = consentements;
        passerelles.forEach(passerelle -> this.passerelles.put(passerelle.voie(), passerelle));
        this.horloge = horloge;
    }

    /** L'appel tel qu'il vient de changer : ce qu'il faut pour décider de la sonnerie, rien de clinique. */
    public record AppelAnnonce(UUID appel, IdentifiantUsager usager, EtatAppel etat, boolean avecVideo,
                               String ouvertPar, Instant ouvertA) {
    }

    /** Ce que les voies ont répondu. */
    public record Bilan(int remises, int perimes, int echecs) {
    }

    public Bilan annoncer(IdentifiantEtablissement etablissement, AppelAnnonce annonce) {
        Instant maintenant = horloge.instant();
        SignalDeSonnerie signal = new SignalDeSonnerie(annonce.appel(), RegleDeSonnerie.geste(annonce.etat()),
                annonce.avecVideo(), annonce.ouvertA().plus(SessionAppel.DELAI_DE_REPONSE));
        Map<String, List<Consentement>> titres = new HashMap<>();
        int remises = 0;
        int perimes = 0;
        int echecs = 0;
        for (AppareilDeSonnerie appareil : appareils.duDossier(etablissement, annonce.usager())) {
            List<Consentement> sesConsentements = titres.computeIfAbsent(appareil.utilisateur(),
                    consentements::dontBeneficie);
            if (!RegleDeSonnerie.admet(appareil, annonce.ouvertPar(), sesConsentements, maintenant)) {
                continue;
            }
            IssueDeSonnerie issue = pousser(appareil, signal);
            if (issue instanceof IssueDeSonnerie.Remise) {
                remises++;
            } else if (issue instanceof IssueDeSonnerie.JetonPerime) {
                appareils.retirer(etablissement, appareil.jeton());
                perimes++;
            } else {
                echecs++;
            }
        }
        return new Bilan(remises, perimes, echecs);
    }

    private IssueDeSonnerie pousser(AppareilDeSonnerie appareil, SignalDeSonnerie signal) {
        PasserelleDeSonnerie passerelle = passerelles.get(appareil.jeton().voie());
        if (passerelle == null) {
            return new IssueDeSonnerie.Echec("Aucune passerelle pour la voie " + appareil.jeton().voie() + ".", false);
        }
        return passerelle.pousser(appareil.jeton(), signal);
    }
}
