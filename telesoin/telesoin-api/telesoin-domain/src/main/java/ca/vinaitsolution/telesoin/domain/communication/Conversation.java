package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Un fil de discussion, vu depuis le compte de celui qui le consulte.
 *
 * <p>C'est ce qui manquait pour qu'un message envoyé se sache : jusqu'ici, le fil ne se lisait qu'en
 * ouvrant le dossier de la personne concernée. Une infirmière qui n'ouvrait pas ce dossier ce
 * jour-là ne voyait rien, et l'usager, lui, croyait qu'on ne lui répondait pas.
 *
 * <p>Le compte de <strong>non-lus est relatif à qui regarde</strong> : ses propres messages n'y
 * comptent jamais. Sans cette distinction, écrire à quelqu'un ferait apparaître une pastille sur son
 * propre écran — et une pastille qu'on a soi-même provoquée cesse d'être regardée en deux jours.
 */
public record Conversation(IdentifiantUsager usager, int messagesNonLus, Instant dernierMessageA,
                           String dernierAuteur, String apercu) {

    /** Au-delà, l'aperçu déborde la ligne et ne se lit plus d'un coup d'œil. */
    public static final int LONGUEUR_DE_L_APERCU = 120;

    public Conversation {
        if (usager == null) {
            throw new RegleMetierViolee("refus.domaine.communication.conversation-porte-toujours-usager",
                    "Une conversation porte toujours son usager.");
        }
        if (messagesNonLus < 0) {
            throw new RegleMetierViolee("refus.domaine.communication.compte-messages-non-lus-jamais-negatif",
                    "Un compte de messages non lus n'est jamais négatif.");
        }
        apercu = tronquer(apercu);
    }

    /**
     * Coupe l'aperçu à la limite, sur un mot entier.
     *
     * <p>Couper au caractère près produit « votre saturation est de 8… », qu'on lit comme une
     * valeur tronquée plutôt que comme une phrase tronquée.
     */
    private static String tronquer(String contenu) {
        if (contenu == null) {
            return null;
        }
        String propre = contenu.replaceAll("\\s+", " ").strip();
        if (propre.length() <= LONGUEUR_DE_L_APERCU) {
            return propre;
        }
        int coupure = propre.lastIndexOf(' ', LONGUEUR_DE_L_APERCU);
        return propre.substring(0, coupure > 40 ? coupure : LONGUEUR_DE_L_APERCU).strip() + "…";
    }

    public boolean aDuNonLu() {
        return messagesNonLus > 0;
    }
}
