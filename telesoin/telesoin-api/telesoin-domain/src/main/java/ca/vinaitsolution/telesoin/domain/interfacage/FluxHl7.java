package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Un flux HL7 v2 entrant déclaré à l'installation (ADR-0063) : son code, l'établissement à qui ses messages
 * appartiennent, les applications émettrices (MSH-3) autorisées à y écrire, et le traitement qui lit ses messages —
 * les mêmes ADT disent un changement de situation sur le flux d'un hôpital, une identité sur celui de l'index patient
 * (ADR-0065). Un message d'une autre source est rejeté (AR) et consigné : il n'entre pas, mais il ne disparaît pas.
 */
public record FluxHl7(String code, IdentifiantEtablissement etablissement, Set<String> sourcesAutorisees,
                      String traitement) {

    /** Le traitement d'un flux qui n'en nomme pas : les changements de situation (ADR-0063). */
    public static final String SITUATIONS = "situations";

    private static final Pattern CODE = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");

    public FluxHl7 {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.code-flux-ecrit-minuscules-chiffres-tirets-64",
                    "Le code d'un flux s'écrit en minuscules, chiffres et tirets (64 au plus).");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.interfacage.flux-appartient-etablissement",
                    "Un flux appartient à un établissement.");
        }
        if (sourcesAutorisees == null || sourcesAutorisees.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.flux-nomme-moins-application-emettrice-autorisee-msh",
                    "Un flux nomme au moins une application émettrice autorisée (MSH-3).");
        }
        sourcesAutorisees = Set.copyOf(sourcesAutorisees);
        traitement = traitement == null || traitement.isBlank() ? SITUATIONS : traitement.strip();
    }

    /** Un flux des changements de situation. */
    public FluxHl7(String code, IdentifiantEtablissement etablissement, Set<String> sourcesAutorisees) {
        this(code, etablissement, sourcesAutorisees, SITUATIONS);
    }

    /** L'application émettrice est-elle autorisée à écrire sur ce flux ? */
    public boolean autorise(String source) {
        return sourcesAutorisees.contains(source);
    }
}
