package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Un flux HL7 v2 entrant déclaré à l'installation (ADR-0063) : son code, l'établissement à qui ses messages
 * appartiennent, et les applications émettrices (MSH-3) autorisées à y écrire. Un message d'une autre source est
 * rejeté (AR) et consigné : il n'entre pas, mais il ne disparaît pas non plus.
 */
public record FluxHl7(String code, IdentifiantEtablissement etablissement, Set<String> sourcesAutorisees) {

    private static final Pattern CODE = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");

    public FluxHl7 {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("Le code d'un flux s'écrit en minuscules, chiffres et tirets (64 au plus).");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("Un flux appartient à un établissement.");
        }
        if (sourcesAutorisees == null || sourcesAutorisees.isEmpty()) {
            throw new RegleMetierViolee("Un flux nomme au moins une application émettrice autorisée (MSH-3).");
        }
        sourcesAutorisees = Set.copyOf(sourcesAutorisees);
    }

    /** L'application émettrice est-elle autorisée à écrire sur ce flux ? */
    public boolean autorise(String source) {
        return sourcesAutorisees.contains(source);
    }
}
