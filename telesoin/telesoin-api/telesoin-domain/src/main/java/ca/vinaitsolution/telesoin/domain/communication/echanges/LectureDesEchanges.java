package ca.vinaitsolution.telesoin.domain.communication.echanges;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Ce qu'un lecteur voit d'un fil, jugé par la seule règle de portée du fil (ADR-0182) : réactions, acheminement,
 * non-lus, aperçu, recherche. La barre ne sonne jamais pour un message que l'écran refuserait d'ouvrir.
 */
public final class LectureDesEchanges {

    /** Longueur de l'aperçu d'un fil : de quoi le reconnaître, jamais de quoi le lire. */
    public static final int LONGUEUR_DE_L_APERCU = 90;
    /** En deçà, couper au dernier espace rognerait plus qu'il n'aiderait. */
    private static final int COUPURE_MINIMALE = 40;

    private LectureDesEchanges() {
    }

    /** Les comptes de réactions d'un message, dans l'ordre de l'ensemble fermé; une réaction sans personne n'y est pas. */
    public static List<CompteDeReaction> compterReactions(UUID message, Collection<ReactionPosee> posees,
                                                          String lecteur) {
        List<CompteDeReaction> comptes = new ArrayList<>();
        for (Reaction reaction : Reaction.values()) {
            List<ReactionPosee> celles = posees.stream()
                    .filter(posee -> posee.message().equals(message) && posee.reaction() == reaction).toList();
            if (!celles.isEmpty()) {
                comptes.add(new CompteDeReaction(reaction, celles.size(),
                        celles.stream().anyMatch(posee -> posee.compte().equals(lecteur))));
            }
        }
        return comptes;
    }

    /** L'acheminement d'un message, des accusés de réception et des lectures rangés parmi ses seuls destinataires. */
    public static Acheminement acheminement(Fil fil, MessageDEchange message, Set<String> recusPar,
                                            Set<String> lusPar) {
        Set<String> destinataires = fil.destinataires(message);
        Set<String> lus = new HashSet<>(lusPar);
        lus.retainAll(destinataires);
        Set<String> recus = new HashSet<>(recusPar);
        recus.addAll(lus);
        recus.retainAll(destinataires);
        return new Acheminement(destinataires.size(), recus.size(), lus.size());
    }

    /**
     * Ce que le fil doit au lecteur : les messages visibles qu'il n'a pas écrits, pas lus, et qui ne sont pas
     * supprimés. Un message qu'on a écrit n'est jamais non lu.
     */
    public static int nonLus(Fil fil, String lecteur, Collection<MessageDEchange> messages, Set<UUID> lusParLecteur) {
        return (int) messages.stream().filter(message -> fil.dansLaPortee(lecteur, message))
                .filter(message -> !message.auteur().equals(lecteur) && !message.estSupprime())
                .filter(message -> !lusParLecteur.contains(message.identifiant()))
                .count();
    }

    /** Une première ligne, coupée sur un mot et suivie d'une ellipse; vide pour un message supprimé. */
    public static String apercu(MessageDEchange message) {
        if (message.estSupprime()) {
            return "";
        }
        String plat = message.texte().replaceAll("\\s+", " ").strip();
        if (plat.length() <= LONGUEUR_DE_L_APERCU) {
            return plat;
        }
        String coupe = plat.substring(0, LONGUEUR_DE_L_APERCU);
        int espace = coupe.lastIndexOf(' ');
        return (espace > COUPURE_MINIMALE ? coupe.substring(0, espace) : coupe).stripTrailing() + "…";
    }

    /** Vrai si le texte en vigueur d'un message non supprimé contient le terme, accents et casse ignorés. */
    public static boolean correspond(MessageDEchange message, String terme) {
        return !message.estSupprime() && normaliser(message.texte()).contains(normaliser(terme));
    }

    /** Sans accents, en minuscules : « Équipe » se trouve en cherchant « equipe ». */
    public static String normaliser(String texte) {
        return Normalizer.normalize(texte == null ? "" : texte, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).strip();
    }
}
