package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Le gabarit des messages HL7 v2.x de statistiques envoyés à I-CLSC par l'engin d'intégration Mirth (addenda 1, Q6 et
 * Q7; ADR-0170). Le profil de messages qu'attend I-CLSC n'est pas public : ce gabarit est une <strong>hypothèse</strong>,
 * réglée par la configuration et non écrite dans le code. Par défaut, une transaction financière détaillée
 * ({@code DFT^P03}, version 2.5) — la structure que HL7 v2 consacre au relevé d'une activité réalisée —, l'usager
 * désigné par son identifiant I-CLSC sous l'autorité {@code ICLSC}, et un segment local {@code ZIC} pour ce que FT1 ne
 * porte pas (directe ou indirecte, intervention ou correction).
 *
 * @param entete    type de message, version et destinataire (MSH-9, MSH-12, MSH-5, MSH-6)
 * @param autorite  autorité d'attribution de l'identifiant I-CLSC (PID-3.4)
 * @param segmentZ  nom du segment local (Z suivi de deux lettres ou chiffres)
 */
public record GabaritHl7ICLSC(Entete entete, String autorite, String segmentZ) {

    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_.-]{1,40}");
    private static final Pattern TYPE = Pattern.compile("[A-Z0-9]{3}\\^[A-Z0-9]{3}(\\^[A-Z0-9_]{3,7})?");
    private static final Pattern VERSION = Pattern.compile("2\\.[1-9](\\.[0-9])?");
    private static final Pattern SEGMENT_Z = Pattern.compile("Z[A-Z0-9]{2}");

    /** L'en-tête : MSH-9 (type), MSH-12 (version), MSH-5 (application destinataire), MSH-6 (installation). */
    public record Entete(String type, String version, String application, String installation) {

        public Entete {
            exiger(type, TYPE, "type");
            exiger(version, VERSION, "version");
            exiger(application, CODE, "application");
            exiger(installation, CODE, "installation");
        }
    }

    public GabaritHl7ICLSC {
        if (entete == null) {
            throw new RegleMetierViolee("refus.domaine.interfacage.gabarit-iclsc-sans-entete",
                    "Le gabarit des messages à I-CLSC a un en-tête.");
        }
        exiger(autorite, CODE, "autorite");
        exiger(segmentZ, SEGMENT_Z, "segmentZ");
    }

    /** L'hypothèse retenue tant qu'I-CLSC n'a pas publié son profil (ADR-0170). */
    public static GabaritHl7ICLSC hypotheseParDefaut() {
        return new GabaritHl7ICLSC(new Entete("DFT^P03^DFT_P03", "2.5", "ICLSC", "MIRTH"), "ICLSC", "ZIC");
    }

    /** Le déclencheur (MSH-9.2), que reprend EVN-1. */
    public String declencheur() {
        return entete.type().split("\\^")[1];
    }

    private static void exiger(String valeur, Pattern forme, String reglage) {
        if (valeur == null || !forme.matcher(valeur).matches()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.gabarit-iclsc-invalide",
                    "Le réglage « {{reglage}} » du gabarit des messages à I-CLSC est invalide : « {{valeur}} ».",
                    ParametreDeRefus.texte("reglage", reglage), ParametreDeRefus.texte("valeur", valeur));
        }
    }
}
