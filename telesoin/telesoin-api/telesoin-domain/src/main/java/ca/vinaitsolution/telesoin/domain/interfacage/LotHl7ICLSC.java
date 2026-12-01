package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Le fichier de repli des statistiques à I-CLSC (addenda 1, Q6 : « à défaut, transmission par fichier »; ADR-0170) :
 * quand le canal MLLP vers l'engin Mirth est indisponible, les messages qui n'ont pu partir sont déposés tels quels
 * dans un fichier de lot HL7 v2 ({@code FHS}, {@code BHS}, les messages, {@code BTS} avec leur nombre, {@code FTS}),
 * la forme que la norme prévoit pour le transport par fichier et que l'engin sait lire. Chaque message garde son
 * identifiant de contrôle (MSH-10) : un message reçu deux fois — par MLLP, puis par fichier — se reconnaît.
 *
 * @param numero   numéro du lot, qui nomme le fichier : un dépôt répété sous le même numéro le remplace
 * @param emission l'établissement, le destinataire et l'instant du dépôt
 * @param messages les messages, chacun terminé par son retour de chariot
 */
public record LotHl7ICLSC(String numero, MessageStatistiqueICLSC.Emission emission, List<String> messages) {

    private static final Pattern NUMERO = Pattern.compile("[A-Z0-9-]{1,64}");
    private static final Delimiteurs D = Delimiteurs.NORMAUX;

    public LotHl7ICLSC {
        if (numero == null || !NUMERO.matcher(numero).matches()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.lot-iclsc-numero-invalide",
                    "Le numéro d'un lot I-CLSC s'écrit en majuscules, chiffres et tirets.");
        }
        if (emission == null || messages == null || messages.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.lot-iclsc-vide",
                    "Un lot I-CLSC a un émetteur et au moins un message.");
        }
        messages = List.copyOf(messages);
    }

    /** Le nom du fichier déposé : le numéro, qui rend le dépôt idempotent. */
    public String nomDeFichier() {
        return numero + ".hl7";
    }

    /** Le contenu du fichier, en UTF-8, segments séparés par des retours de chariot. */
    public byte[] contenu() {
        String entete = emission.emetteurEtDestinataire();
        String fhs = String.join("|", "FHS", D.encodage(), entete, "", nomDeFichier(), "", numero);
        String bhs = String.join("|", "BHS", D.encodage(), entete, "", "", "", numero);
        StringBuilder fichier = new StringBuilder(fhs).append('\r').append(bhs).append('\r');
        messages.forEach(fichier::append);
        fichier.append("BTS|").append(messages.size()).append('\r').append("FTS|1\r");
        return fichier.toString().getBytes(StandardCharsets.UTF_8);
    }
}
