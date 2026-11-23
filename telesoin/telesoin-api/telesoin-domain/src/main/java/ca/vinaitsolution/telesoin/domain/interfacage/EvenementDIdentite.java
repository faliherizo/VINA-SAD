package ca.vinaitsolution.telesoin.domain.interfacage;

import java.util.List;
import java.util.Set;

/**
 * Ce qu'un message de l'index patient dit d'une identité (critère 19.9, ADR-0065) : un enregistrement ou une mise à
 * jour (A28, A31, A04, A08), un changement d'identifiant (A47), une fusion (A40), un lien entre deux dossiers (A24),
 * ou la fin de ce lien (A37).
 */
public sealed interface EvenementDIdentite {

    /** Les événements que l'index patient envoie et que la plateforme lit. */
    Set<String> EVENEMENTS = Set.of("ADT^A28", "ADT^A31", "ADT^A04", "ADT^A08", "ADT^A24", "ADT^A37", "ADT^A40",
            "ADT^A47");

    record Enregistrement(IdentiteRecue identite) implements EvenementDIdentite {
    }

    record ChangementDIdentifiant(List<ReglesDesSituations.IdentifiantDuPatient> anciens, IdentiteRecue nouvelle)
            implements EvenementDIdentite {
    }

    record Fusion(IdentiteRecue survivant, List<ReglesDesSituations.IdentifiantDuPatient> absorbe)
            implements EvenementDIdentite {
    }

    record Lien(IdentiteRecue premier, IdentiteRecue second) implements EvenementDIdentite {
    }

    record Deliaison(IdentiteRecue premier, IdentiteRecue second) implements EvenementDIdentite {
    }

    /** L'événement que dit le message; un segment requis absent (PID, MRG, second PID) est une erreur (AE). */
    static EvenementDIdentite lire(MessageHl7 message) {
        IdentiteRecue identite = IdentiteRecue.lire(message.exiger("PID"));
        return switch (message.entete().evenement()) {
            case "A47" -> new ChangementDIdentifiant(precedents(message), identite);
            case "A40" -> new Fusion(identite, precedents(message));
            case "A24" -> new Lien(identite, second(message));
            case "A37" -> new Deliaison(identite, second(message));
            default -> new Enregistrement(identite);
        };
    }

    private static List<ReglesDesSituations.IdentifiantDuPatient> precedents(MessageHl7 message) {
        List<ReglesDesSituations.IdentifiantDuPatient> anciens = IdentiteRecue.identifiants(message.exiger("MRG"), 1);
        if (anciens.isEmpty()) {
            throw RefusHl7.erreur(CodeDErreurHl7.CHAMP_REQUIS_ABSENT, "MRG",
                    "MRG-1 doit porter l'identifiant précédent avec son autorité (CX-4).");
        }
        return anciens;
    }

    private static IdentiteRecue second(MessageHl7 message) {
        List<SegmentHl7> pids = message.tous("PID");
        if (pids.size() < 2) {
            throw RefusHl7.erreur(CodeDErreurHl7.SEQUENCE_DE_SEGMENTS, "PID",
                    "Un lien (A24) ou une déliaison (A37) porte deux segments PID.");
        }
        return IdentiteRecue.lire(pids.get(1));
    }
}
