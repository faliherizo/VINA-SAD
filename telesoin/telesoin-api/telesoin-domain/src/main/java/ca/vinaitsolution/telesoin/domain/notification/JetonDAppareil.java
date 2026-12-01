package ca.vinaitsolution.telesoin.domain.notification;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.regex.Pattern;

/**
 * Le jeton par lequel la passerelle de notifications poussées joint un appareil mobile (ADR-0095). Il désigne
 * l'appareil, pas la personne : il ne porte rien d'autre que son format.
 */
public record JetonDAppareil(IdentifiantEtablissement etablissement, String utilisateur, String jeton,
                             Plateforme plateforme, Instant enregistreLe) {

    /* Format des jetons Expo : ExponentPushToken[…] ou ExpoPushToken[…]. */
    private static final Pattern FORMAT = Pattern.compile("^Expo(nent)?PushToken\\[[A-Za-z0-9_-]{1,200}]$");

    public enum Plateforme {
        IOS, ANDROID
    }

    public JetonDAppareil {
        if (etablissement == null || plateforme == null || enregistreLe == null) {
            throw new RegleMetierViolee("refus.domaine.notification.appareil-enregistre-etablissement-avec-plateforme",
                    "Un appareil s'enregistre dans un établissement, avec sa plateforme.");
        }
        if (utilisateur == null || utilisateur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.notification.appareil-enregistre-nom-personne-connectee",
                    "Un appareil s'enregistre au nom d'une personne connectée.");
        }
        if (jeton == null || !FORMAT.matcher(jeton).matches()) {
            throw new RegleMetierViolee("refus.domaine.notification.jeton-appareil-format-passerelle-notifications",
                    "Ce jeton d'appareil n'est pas au format de la passerelle de notifications.");
        }
    }
}
