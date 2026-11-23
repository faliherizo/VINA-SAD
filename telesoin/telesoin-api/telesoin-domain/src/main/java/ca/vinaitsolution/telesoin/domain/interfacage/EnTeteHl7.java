package ca.vinaitsolution.telesoin.domain.interfacage;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * L'en-tête MSH d'un message HL7 v2, ce qui identifie sa source et le rend idempotent (critère 19.4, ADR-0063) :
 * l'application émettrice (MSH-3), son installation (MSH-4), le destinataire (MSH-5, MSH-6), l'horodatage (MSH-7), le
 * type et l'événement (MSH-9), l'identifiant de contrôle (MSH-10) qui déjoue les doublons, le mode (MSH-11) et la
 * version (MSH-12), d'au moins 2.3 comme l'exige le Devis.
 */
public record EnTeteHl7(String source, String installationSource, String destination,
                        String installationDestination, String horodatage, String type, String evenement,
                        String identifiant, String mode, String version) {

    private static final Pattern VERSION = Pattern.compile("2\\.(\\d+)(\\.\\d+)?");
    private static final int LONGUEUR_MAXIMALE = 199;

    static EnTeteHl7 de(SegmentHl7 msh) {
        String source = exiger(msh, 3, "MSH-3 (application émettrice)");
        String type = exiger(msh, 9, "MSH-9 (type de message)");
        String identifiant = exiger(msh, 10, "MSH-10 (identifiant de contrôle)");
        String version = exiger(msh, 12, "MSH-12 (version)");
        Matcher lue = VERSION.matcher(version);
        if (!lue.matches() || Integer.parseInt(lue.group(1)) < 3) {
            throw RefusHl7.rejet(CodeDErreurHl7.VERSION_NON_PRISE_EN_CHARGE, "MSH",
                    "Version HL7 « " + version + " » non prise en charge : 2.3 ou supérieure (v2) est attendue.");
        }
        return new EnTeteHl7(source, msh.champ(4), msh.champ(5), msh.champ(6), msh.champ(7), type,
                msh.composant(9, 2), identifiant, msh.champ(11), version);
    }

    private static String exiger(SegmentHl7 msh, int numero, String nom) {
        String valeur = msh.champ(numero).strip();
        if (valeur.isEmpty()) {
            throw RefusHl7.rejet(CodeDErreurHl7.CHAMP_REQUIS_ABSENT, "MSH", nom + " est requis.");
        }
        if (valeur.length() > LONGUEUR_MAXIMALE) {
            throw RefusHl7.rejet(CodeDErreurHl7.TYPE_DE_DONNEE, "MSH", nom + " dépasse 199 caractères.");
        }
        return valeur;
    }

    /** Le type et l'événement en une clé, comme les traitements les reconnaissent : « ADT^A01 ». */
    public String typeEtEvenement() {
        return evenement.isEmpty() ? type : type + "^" + evenement;
    }
}
