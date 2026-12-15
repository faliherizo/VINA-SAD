package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Un lot reçu d'I-CLSC (critère 19.8, ADR-0112), au format d'hypothèse TSI1, symétrique du lot transmis (ADR-0064) :
 * un en-tête {@code EN|TSI1|établissement|numéro|instant|nombre}, une ligne {@code FA|nature|clé|identifiant I-CLSC|
 * objet|survenu|service|détail} par fait, une fin {@code FIN|nombre|SHA-256 des lignes de faits}. Un lot dont l'en-tête,
 * le nombre ou l'empreinte ne concordent pas est rejeté entier; une ligne fautive est refusée seule, avec son numéro.
 */
public record LotRecuDICLSC(String numero, String etablissement, Instant genereLe, List<FaitRecuDICLSC> faits,
                            List<LigneRefusee> refusees) {

    /** Le format d'hypothèse des lots déposés par I-CLSC, versionné (QR-24). */
    public static final String FORMAT = "TSI1";

    /** Une ligne de fait refusée : son numéro dans le fichier, et ce qui ne va pas. */
    public record LigneRefusee(int ligne, String motif) {
    }

    public LotRecuDICLSC {
        faits = List.copyOf(faits);
        refusees = List.copyOf(refusees);
    }

    /** L'établissement que nomme l'en-tête, même si le reste du lot est altéré; vide si l'en-tête ne se lit pas. */
    public static Optional<String> destinataire(byte[] contenu) {
        String[] entete = new String(contenu, StandardCharsets.UTF_8).split("\r?\n", 2)[0].split("\\|", -1);
        return entete.length > 2 && "EN".equals(entete[0]) ? Optional.of(entete[2]) : Optional.empty();
    }

    /** Le lot lu; un rejet (AR, segment EN ou FIN) s'il ne se lit pas entier. */
    public static LotRecuDICLSC lire(byte[] contenu) {
        String[] lignes = new String(contenu, StandardCharsets.UTF_8).split("\r?\n");
        String[] entete = lignes[0].split("\\|", -1);
        if (lignes.length < 2 || entete.length != 6 || !"EN".equals(entete[0])
                || !FORMAT.equals(entete[1]) || entete[3].isBlank()) {
            throw RefusHl7.rejet(CodeDErreurHl7.SEQUENCE_DE_SEGMENTS, "EN",
                    "L'en-tête doit être EN|TSI1|établissement|numéro|instant|nombre.");
        }
        String[] fin = lignes[lignes.length - 1].split("\\|", -1);
        StringBuilder corps = new StringBuilder();
        for (int rang = 1; rang < lignes.length - 1; rang++) {
            corps.append(lignes[rang]).append('\n');
        }
        int nombre = lignes.length - 2;
        if (fin.length != 3 || !"FIN".equals(fin[0]) || !String.valueOf(nombre).equals(fin[1])
                || !String.valueOf(nombre).equals(entete[5])
                || !empreinte("SHA-256", corps.toString()).equals(fin[2])) {
            throw RefusHl7.rejet(CodeDErreurHl7.TYPE_DE_DONNEE, "FIN",
                    "Le nombre de faits ou l'empreinte de la fin ne concordent pas : le lot est incomplet ou altéré.");
        }
        List<FaitRecuDICLSC> faits = new ArrayList<>();
        List<LigneRefusee> refusees = new ArrayList<>();
        for (int rang = 1; rang <= nombre; rang++) {
            try {
                faits.add(fait(lignes[rang]));
            } catch (RegleMetierViolee | IllegalArgumentException | DateTimeParseException fautive) {
                refusees.add(new LigneRefusee(rang + 1, fautive.getMessage()));
            }
        }
        return new LotRecuDICLSC(entete[3], entete[2], instant(entete[4]), faits, refusees);
    }

    private static FaitRecuDICLSC fait(String ligne) {
        String[] champs = ligne.split("\\|", -1);
        if (champs.length != 8 || !"FA".equals(champs[0])) {
            throw new RegleMetierViolee("refus.domaine.interfacage.ligne-fait-huit-champs-commence-fa",
                    "Une ligne de fait a huit champs et commence par FA.");
        }
        FaitRecuDICLSC.Nature nature = FaitRecuDICLSC.Nature.valueOf(champs[1]);
        String detail = nature == FaitRecuDICLSC.Nature.IDENTIFIANT ? new NumeroAssuranceMaladie(champs[7]).valeur()
                : champs[7];
        return new FaitRecuDICLSC(champs[2], nature, champs[3], champs[4], Instant.parse(champs[5]), champs[6],
                detail);
    }

    private static Instant instant(String valeur) {
        try {
            return Instant.parse(valeur);
        } catch (DateTimeParseException illisible) {
            throw RefusHl7.rejet(CodeDErreurHl7.TYPE_DE_DONNEE, "EN", "L'instant de l'en-tête est illisible.");
        }
    }

    /**
     * Condensat hexadécimal par l'algorithme nommé — un paramètre, comme dans {@code EmpreinteDuContenu}, pour que le
     * rattrapage qu'impose {@code MessageDigest.getInstance} soit atteint par un essai.
     */
    static String empreinte(String algorithme, String corps) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme)
                    .digest(corps.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException absente) {
            throw new IllegalStateException("L'algorithme « " + algorithme + " » devrait être disponible.", absente);
        }
    }
}
