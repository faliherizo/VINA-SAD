package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.ZoneId;
import java.util.regex.Pattern;

/**
 * Le message HL7 v2.x qui porte une statistique à I-CLSC (addenda 1, Q6 et Q7; ADR-0170), composé selon le
 * {@link GabaritHl7ICLSC} — une hypothèse réglable, jamais présentée comme le profil d'I-CLSC :
 *
 * <ul>
 *   <li>{@code MSH} : Télésoin et l'établissement émetteurs, le destinataire du gabarit, l'identifiant de contrôle;</li>
 *   <li>{@code EVN} : le déclencheur et l'instant de l'envoi;</li>
 *   <li>{@code PID} : l'usager, par son seul identifiant I-CLSC (PID-3, type PI) — aucun nom, aucun NAM;</li>
 *   <li>{@code PV1} : la prestation externe (PV1-2 = O), sans séjour;</li>
 *   <li>{@code FT1} : la date de l'intervention (FT1-4), CG pour une intervention, AJ pour une correction (FT1-6), le
 *       code du service (FT1-7), la durée en minutes (FT1-10), l'intervenant assigné (FT1-20) et le service rendu
 *       (FT1-23), commun à l'intervention et à ses corrections : I-CLSC rapproche ainsi une correction de ce qu'elle
 *       corrige; la clé de la version en FT1-2;</li>
 *   <li>segment local : directe ou indirecte, intervention ou correction, l'issue consignée et — addenda 3, Q19
 *       (ADR-0233) — le mode de réalisation selon le cadre normatif (champ 5).</li>
 * </ul>
 */
public final class MessageStatistiqueICLSC {

    /** L'application émettrice (MSH-3). */
    public static final String APPLICATION = "TELESOIN";
    private static final Delimiteurs D = Delimiteurs.NORMAUX;
    private static final Pattern CONTROLE = Pattern.compile("[A-Z0-9]{1,20}");

    /**
     * Ce qui ne dépend pas du fait : le gabarit, l'établissement émetteur (MSH-4), l'instant et le fuseau de
     * l'établissement, dans lequel s'écrivent les horodatages.
     */
    public record Emission(GabaritHl7ICLSC gabarit, String etablissement, Instant instant, ZoneId fuseau) {

        /** L'en-tête commun d'un message, d'un lot ou d'un fichier : du champ 3 au champ 7. */
        String emetteurEtDestinataire() {
            return String.join("|", APPLICATION, D.echapper(etablissement), gabarit.entete().application(),
                    gabarit.entete().installation(), HorodatageHl7.ecrire(instant, fuseau));
        }
    }

    private MessageStatistiqueICLSC() {
    }

    /**
     * Le message, ses segments séparés par un retour de chariot.
     *
     * @param controle identifiant de contrôle (MSH-10) : 20 majuscules ou chiffres au plus, comme le veut HL7 v2.5
     */
    public static String composer(FaitICLSC fait, Emission emission, String controle) {
        if (controle == null || !CONTROLE.matcher(controle).matches()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.controle-hl7-invalide",
                    "L'identifiant de contrôle d'un message HL7 tient en 20 majuscules ou chiffres.");
        }
        GabaritHl7ICLSC gabarit = emission.gabarit();
        String msh = String.join("|", "MSH", D.encodage(), emission.emetteurEtDestinataire(), "",
                gabarit.entete().type(), controle, "P", gabarit.entete().version());
        String evn = String.join("|", "EVN", gabarit.declencheur(), HorodatageHl7.ecrire(emission.instant(),
                emission.fuseau()));
        String pid = String.join("|", "PID", "1", "", D.echapper(fait.identifiantICLSC()) + "^^^"
                + gabarit.autorite() + "^PI");
        return String.join("\r", msh, evn, pid, "PV1|1|O", ft1(fait, emission), zed(fait, gabarit)) + "\r";
    }

    private static String ft1(FaitICLSC fait, Emission emission) {
        FaitICLSC.Prestation prestation = fait.prestation();
        String type = fait.nature() == FaitICLSC.Nature.INTERVENTION ? "CG" : "AJ";
        return String.join("|", "FT1", "1", D.echapper(fait.cle()), "", HorodatageHl7.ecrire(fait.survenu(),
                        emission.fuseau()), HorodatageHl7.ecrire(emission.instant(), emission.fuseau()), type,
                D.echapper(fait.codeDeService()), "", "", String.valueOf(prestation.dureeMinutes()), "", "", "", "", "",
                "", "", "", "", D.echapper(prestation.intervenant()), "", "", fait.objet().toString());
    }

    private static String zed(FaitICLSC fait, GabaritHl7ICLSC gabarit) {
        return String.join("|", gabarit.segmentZ(), "1", fait.prestation().type().name(), fait.nature().name(),
                D.echapper(fait.prestation().issue()), D.echapper(fait.prestation().modeDeRealisation()));
    }
}
