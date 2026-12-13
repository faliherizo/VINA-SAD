package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.AppareilDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.DepotAppareilsDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.RegleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Clock;
import java.time.Instant;

/**
 * Inscrire le téléphone de l'usager, ou de son proche, pour qu'il sonne aux appels du dossier même application fermée
 * (US-634, ADR-0251) — et l'en retirer à la déconnexion.
 *
 * <p>Réservé au côté du domicile : l'équipe répond depuis son poste, où la sonnerie passe par la voie temps réel. Le
 * titre est celui de rejoindre un appel ({@link AccesAuDossier.Action#PARTICIPER_A_UN_APPEL}) : inscrire un appareil
 * qui sonnerait pour un dossier où l'on ne peut pas entrer serait une fuite — l'existence même de l'appel.
 */
public class EnregistrerUnAppareilDeSonnerie {

    private final DepotAppareilsDeSonnerie appareils;
    private final DepotConsentements consentements;
    private final Clock horloge;

    public EnregistrerUnAppareilDeSonnerie(DepotAppareilsDeSonnerie appareils, DepotConsentements consentements,
                                           Clock horloge) {
        this.appareils = appareils;
        this.consentements = consentements;
        this.horloge = horloge;
    }

    public void enregistrer(ContexteAutorisation contexte, IdentifiantUsager usager, String jeton, String voie) {
        Instant maintenant = horloge.instant();
        RegleDeSonnerie.exigerLeDomicile(contexte);
        AccesAuDossier.exiger(contexte, usager, AccesAuDossier.Action.PARTICIPER_A_UN_APPEL,
                consentements.dontBeneficie(contexte.identifiantUtilisateur()), maintenant);
        appareils.enregistrer(new AppareilDeSonnerie(contexte.etablissement(), contexte.identifiantUtilisateur(),
                usager, new JetonDeSonnerie(voie(voie), jeton), maintenant));
    }

    /** Retire le jeton de la personne connectée; celui d'une autre personne reste en place. */
    public void retirer(ContexteAutorisation contexte, String jeton) {
        if (jeton == null || jeton.isBlank()) {
            throw new RegleMetierViolee("refus.application.communication.jeton-de-sonnerie-a-retirer",
                    "Nommez le jeton de sonnerie à retirer.");
        }
        appareils.retirerDe(contexte.etablissement(), contexte.identifiantUtilisateur(), jeton);
    }

    private static VoieDeSonnerie voie(String voie) {
        for (VoieDeSonnerie connue : VoieDeSonnerie.values()) {
            if (connue.name().equals(voie)) {
                return connue;
            }
        }
        throw new RegleMetierViolee("refus.application.communication.voie-de-sonnerie-inconnue",
                "Voie de sonnerie inconnue : APNS_VOIP ou FCM.");
    }
}
