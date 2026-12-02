package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * La pose ou la levée d'un gel : pourquoi, sur l'ordre ou l'avis de quelle autorité, par qui et quand.
 *
 * @param autorite l'autorité dont procède le geste (tribunal, commissaire aux plaintes, contentieux,
 *                 responsable de l'accès à l'information…) et sa référence
 */
public record ActeDeGel(String motif, String autorite, String par, Instant a) {

    public static final int LONGUEUR_DU_MOTIF = 1000;
    public static final int LONGUEUR_DE_L_AUTORITE = 300;

    public ActeDeGel {
        motif = exiger(motif, LONGUEUR_DU_MOTIF, () -> new RegleMetierViolee(
                "refus.domaine.conservation.gel-pose-leve-pour-motif-ecrit",
                "Un gel se pose et se lève pour un motif écrit."));
        autorite = exiger(autorite, LONGUEUR_DE_L_AUTORITE, () -> new RegleMetierViolee(
                "refus.domaine.conservation.gel-pose-leve-sur-foi-autorite-nommee",
                "Un gel se pose et se lève sur la foi d'une autorité nommée."));
        if (par == null || par.isBlank() || a == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.gel-pose-leve-personne-nommee-instant-donne",
                    "Un gel se pose et se lève par une personne nommée, à un instant donné.");
        }
    }

    private static String exiger(String texte, int longueur, Supplier<RegleMetierViolee> manquant) {
        if (texte == null || texte.isBlank()) {
            throw manquant.get();
        }
        String nettoye = texte.strip();
        if (nettoye.length() > longueur) {
            throw new RegleMetierViolee("refus.domaine.conservation.texte-depasse-caracteres",
                    "Ce texte ne dépasse pas {{longueur}} caractères.",
                    ParametreDeRefus.texte("longueur", String.valueOf(longueur)));
        }
        return nettoye;
    }
}
