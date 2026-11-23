package ca.vinaitsolution.telesoin.domain.interfacage;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

/**
 * L'accusé HL7 v2 d'un message reçu (critère 19.6, ADR-0063) : MSA avec AA, AE ou AR et l'identifiant de contrôle
 * repris, et pour un refus un segment ERR qui porte le code de la table 0357, le segment en cause et une description
 * qui dit quoi corriger. ERR est écrit pour être lu des versions 2.3 à 2.4 (ERR-1) comme des suivantes (ERR-3, ERR-4,
 * ERR-8).
 *
 * @param application nom de Télésoin comme application émettrice de l'accusé (MSH-3)
 * @param identifiant identifiant de contrôle propre à l'accusé (son MSH-10)
 */
public record AccuseHl7(String application, String identifiant, Instant instant, ZoneId fuseau) {

    private static final String VERSION_PAR_DEFAUT = "2.5";
    private static final Delimiteurs D = Delimiteurs.NORMAUX;

    /** L'accusé du message dont on connaît l'en-tête, ou d'un message illisible (sans en-tête). */
    public String accuser(Optional<EnTeteHl7> recu, CodeDAccuse code, Optional<RefusHl7> refus) {
        String msh = String.join("|", "MSH", D.encodage(), application,
                champ(recu.map(EnTeteHl7::installationDestination)), champ(recu.map(EnTeteHl7::source)),
                champ(recu.map(EnTeteHl7::installationSource)), HorodatageHl7.ecrire(instant, fuseau), "",
                "ACK^" + recu.map(EnTeteHl7::evenement).map(D::echapper).orElse("") + "^ACK", D.echapper(identifiant),
                recu.map(EnTeteHl7::mode).filter(mode -> !mode.isEmpty()).map(D::echapper).orElse("P"),
                recu.map(EnTeteHl7::version).map(D::echapper).orElse(VERSION_PAR_DEFAUT));
        String msa = String.join("|", "MSA", code.name(), champ(recu.map(EnTeteHl7::identifiant)),
                refus.map(RefusHl7::getMessage).map(D::echapper).orElse(""));
        return refus.map(erreur -> msh + "\r" + msa + "\r" + err(erreur) + "\r").orElse(msh + "\r" + msa + "\r");
    }

    /** Ce qu'un destinataire a répondu : son code d'accusé (MSA-1) et, s'il refuse, son explication. */
    public record Reponse(CodeDAccuse code, String explication) {
    }

    /**
     * L'accusé d'un message émis, lu : MSA-1, et l'explication tirée de ERR-8, sinon de MSA-3. Un accusé illisible, ou
     * dont le code est inconnu, vaut un rejet : ce qui n'est pas accepté explicitement ne l'est pas.
     */
    public static Reponse lire(String accuse) {
        try {
            MessageHl7 message = MessageHl7.analyser(accuse);
            SegmentHl7 msa = message.exiger("MSA");
            CodeDAccuse code = CodeDAccuse.valueOf(msa.champ(1).strip());
            String explication = message.premier("ERR").map(err -> err.champ(8)).filter(texte -> !texte.isBlank())
                    .orElse(msa.champ(3));
            return new Reponse(code, explication);
        } catch (RefusHl7 | IllegalArgumentException illisible) {
            return new Reponse(CodeDAccuse.AR, "Accusé illisible.");
        }
    }

    private static String err(RefusHl7 refus) {
        String code = refus.code().code() + "^" + D.echapper(refus.code().libelle()) + "^HL70357";
        String emplacement = D.echapper(refus.segment()) + "^1^^" + refus.code().code() + "&"
                + D.echapper(refus.code().libelle());
        return String.join("|", "ERR", emplacement, "", code, "E", "", "", "", D.echapper(refus.getMessage()));
    }

    private static String champ(Optional<String> valeur) {
        return valeur.map(D::echapper).orElse("");
    }
}
