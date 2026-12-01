package ca.vinaitsolution.telesoin.application.notification;

import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Enregistrer l'appareil mobile de la personne connectée pour qu'il reçoive ses notifications poussées (critère 6.5,
 * ADR-0095). L'appareil s'enregistre toujours au nom de la session : nul n'inscrit l'appareil d'un autre.
 */
public class EnregistrerMonAppareil {

    private final DepotJetonsDAppareil jetons;
    private final CalendrierDesEtablissements calendrier;

    public EnregistrerMonAppareil(DepotJetonsDAppareil jetons, CalendrierDesEtablissements calendrier) {
        this.jetons = jetons;
        this.calendrier = calendrier;
    }

    public void enregistrer(ContexteAutorisation contexte, String jeton, String plateforme) {
        ConsulterMesNotifications.exigerLePersonnel(contexte);
        jetons.enregistrer(new JetonDAppareil(contexte.etablissement(), contexte.identifiantUtilisateur(), jeton,
                plateforme(plateforme), calendrier.horlogeDe(contexte.etablissement()).instant()));
    }

    private static JetonDAppareil.Plateforme plateforme(String plateforme) {
        for (JetonDAppareil.Plateforme connue : JetonDAppareil.Plateforme.values()) {
            if (connue.name().equals(plateforme)) {
                return connue;
            }
        }
        throw new RegleMetierViolee("refus.application.notification.plateforme-appareil-inconnue-ios-android",
                "Plateforme d'appareil inconnue : IOS ou ANDROID.");
    }
}
