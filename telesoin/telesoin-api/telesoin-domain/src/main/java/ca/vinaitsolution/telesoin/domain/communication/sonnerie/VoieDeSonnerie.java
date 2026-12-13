package ca.vinaitsolution.telesoin.domain.communication.sonnerie;

import java.util.regex.Pattern;

/**
 * Les voies par lesquelles un appareil se fait sonner (US-634, ADR-0251). Chacune a son format de jeton : un jeton
 * qui ne lui ressemble pas est refusé à l'enregistrement, plutôt que d'échouer en silence à la première sonnerie.
 */
public enum VoieDeSonnerie {

    /** iOS : PushKit (APNs, type « voip »), rapporté à CallKit par l'application; jeton hexadécimal. */
    APNS_VOIP("^[0-9A-Fa-f]{64,200}$"),

    /** Android : Firebase Cloud Messaging, priorité haute, canal de notification « appels ». */
    FCM("^[A-Za-z0-9_:-]{32,4096}$");

    private final Pattern format;

    VoieDeSonnerie(String format) {
        this.format = Pattern.compile(format);
    }

    /** Vrai si ce texte a la forme d'un jeton de cette voie. */
    public boolean admet(String jeton) {
        return jeton != null && format.matcher(jeton).matches();
    }
}
