package ca.vinaitsolution.telesoin.domain.evaluation;

import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Identifiant pseudonymisé d'un usager, destiné aux jeux de données d'évaluation.
 *
 * <p>Décision d'architecture AD-14 : la pseudonymisation est le <strong>défaut</strong>, non une
 * option. Un analyste qui reçoit un fichier n'a pas à le dépersonnaliser lui-même — c'est déjà fait.
 *
 * <p>Le condensat doit être <strong>stable dans le temps</strong> : deux extractions successives
 * doivent se recouper, sans quoi l'analyse longitudinale devient impossible. Le sel est donc un
 * secret de déploiement, jamais une valeur tirée au hasard au démarrage. Un sel court ou vide est
 * refusé : il rendrait le condensat réversible par force brute sur l'espace des identifiants.
 */
public record Pseudonyme(String valeur) {

    /** Exigé de toute plateforme Java conforme — le choix n'est pas configurable. */
    private static final String ALGORITHME = "SHA-256";

    private static final int LONGUEUR_MINIMALE_DU_SEL = 16;
    private static final int LONGUEUR_RETENUE = 16;

    public Pseudonyme {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.evaluation.pseudonyme-peut-etre-vide",
                    "Un pseudonyme ne peut pas être vide.");
        }
    }

    public static Pseudonyme de(IdentifiantUsager usager, String sel) {
        if (sel == null || sel.length() < LONGUEUR_MINIMALE_DU_SEL) {
            throw new RegleMetierViolee("refus.domaine.evaluation.sel-pseudonymisation-doit-compter-moins-caracteres",
                    "Le sel de pseudonymisation doit compter au moins {{longueurMinimaleDuSel}} caractères.",
                    ParametreDeRefus.texte("longueurMinimaleDuSel", String.valueOf(LONGUEUR_MINIMALE_DU_SEL)));
        }
        return new Pseudonyme(condenser(ALGORITHME, sel + ":" + usager.valeur()));
    }

    /** Le pseudonyme sous une version du sel (ADR-0101) : la version voyage à côté, dans l'extraction. */
    public static Pseudonyme sous(IdentifiantUsager usager, SelDePseudonymisation sel) {
        return de(usager, sel.valeur());
    }

    /**
     * Condensat hexadécimal tronqué, par l'algorithme nommé.
     *
     * <p>L'algorithme est un paramètre plutôt qu'une constante en dur pour une seule raison : le
     * rattrapage ci-dessous est déclaré par {@code MessageDigest.getInstance} et ne peut donc être
     * retiré, alors que SHA-256 est exigé de toute plateforme Java conforme. Le passer en argument
     * rend cette branche atteignable par un test, plutôt que de laisser un chemin de code dont
     * personne ne sait s'il fait ce que son message annonce.
     */
    static String condenser(String algorithme, String donnees) {
        try {
            MessageDigest condensateur = MessageDigest.getInstance(algorithme);
            byte[] condensat = condensateur.digest(donnees.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(condensat).substring(0, LONGUEUR_RETENUE);
        } catch (NoSuchAlgorithmException algorithmeAbsent) {
            throw new IllegalStateException(
                    "L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    algorithmeAbsent);
        }
    }

    @Override
    public String toString() {
        return valeur;
    }
}
