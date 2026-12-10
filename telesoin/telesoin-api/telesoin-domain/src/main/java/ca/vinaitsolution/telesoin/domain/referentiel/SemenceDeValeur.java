package ca.vinaitsolution.telesoin.domain.referentiel;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.Map;
import java.util.TreeMap;

/**
 * Valeur initiale qu'un type de référentiel propose à un établissement qui commence (US-201).
 *
 * <p>Une semence n'est qu'un point de départ : l'établissement la renomme, la désactive, la complète.
 * Elle reprend les valeurs qui existaient en dur, pour qu'un établissement ne perde rien à la
 * migration d'une énumération.
 */
public record SemenceDeValeur(String code, Libelles libelles, Map<String, String> attributs,
                              String codeParent) {

    public SemenceDeValeur {
        ValeurDeReferentiel.exigerCode(code);
        if (libelles == null) {
            throw new ReferentielInvalide("refus.domaine.referentiel.semence-porte-libelles",
                    "La semence « {{code}} » porte ses libellés.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        attributs = new TreeMap<>(attributs == null ? Map.of() : attributs);
    }

    public static SemenceDeValeur de(String code, String francais) {
        return new SemenceDeValeur(code, Libelles.francais(francais), Map.of(), null);
    }

    public SemenceDeValeur avec(String attribut, String valeur) {
        Map<String, String> tous = new TreeMap<>(attributs);
        tous.put(attribut, valeur);
        return new SemenceDeValeur(code, libelles, tous, codeParent);
    }

    public SemenceDeValeur sous(String parent) {
        return new SemenceDeValeur(code, libelles, attributs, parent);
    }

    public SemenceDeValeur enAnglais(String anglais) {
        return new SemenceDeValeur(code, new Libelles(libelles.francais(), anglais), attributs, codeParent);
    }
}
