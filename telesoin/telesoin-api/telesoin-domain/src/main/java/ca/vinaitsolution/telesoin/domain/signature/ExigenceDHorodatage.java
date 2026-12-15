package ca.vinaitsolution.telesoin.domain.signature;

import java.util.Arrays;
import java.util.List;

/**
 * Ce qu'un établissement exige de l'horodatage d'un document signé (US-653, ADR-0273). Signer et horodater sont deux
 * questions distinctes : la signature dit qui s'engage, l'horodatage par une autorité tierce prouve quand, sans s'en
 * remettre à l'horloge de Télésoin.
 */
public enum ExigenceDHorodatage {

    /** La signature suffit : l'heure de Télésoin, consignée avec l'acte, fait foi. */
    NON_REQUIS("non-requis"),
    /** Horodaté si la plateforme a une autorité et qu'elle répond; sinon signé quand même, et le sceau le dit. */
    SI_OFFERT("si-offert"),
    /** Rien ne se signe sans le jeton d'une autorité d'horodatage. */
    REQUIS("requis");

    private final String code;

    ExigenceDHorodatage(String code) {
        this.code = code;
    }

    /** La valeur du paramètre de l'établissement. */
    public String code() {
        return code;
    }

    public boolean estRecherche() {
        return this != NON_REQUIS;
    }

    public boolean estObligatoire() {
        return this == REQUIS;
    }

    public static List<String> codes() {
        return Arrays.stream(values()).map(ExigenceDHorodatage::code).toList();
    }

    /** L'exigence de ce code; le paramètre n'admet que {@link #codes()}. */
    public static ExigenceDHorodatage de(String code) {
        return Arrays.stream(values()).filter(exigence -> exigence.code.equals(code)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Exigence d'horodatage inconnue : « %s ».".formatted(code)));
    }
}
