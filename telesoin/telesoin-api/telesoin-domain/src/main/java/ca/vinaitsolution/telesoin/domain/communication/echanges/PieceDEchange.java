package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Objects;
import java.util.UUID;

/**
 * Une pièce jointe à un message d'échange (ADR-0182) : sa description, jamais son contenu, qui vit chiffré à l'entrepôt
 * de l'établissement. Elle a passé l'antivirus avant toute écriture; son verdict reste affiché avec elle. Un
 * renseignement de santé n'est pas versé au dossier par l'échange : le verser reste un geste du dossier.
 *
 * @param identifiant la pièce, et la clé de son contenu à l'entrepôt
 * @param nom le nom d'origine du fichier, sans chemin
 * @param format le format reconnu à son contenu
 * @param taille sa taille en octets
 * @param empreinte l'empreinte SHA-256 du contenu en clair, revérifiée à chaque lecture
 * @param analyse le verdict de l'antivirus : sain, ou non analysé si la plateforme l'admet ainsi
 */
public record PieceDEchange(UUID identifiant, String nom, FormatDePiece format, long taille, String empreinte,
                            EtatDAnalyse analyse) {

    /** Au-delà, un échange n'est plus le bon chemin : le dossier a ses propres pièces jointes. */
    public static final long TAILLE_MAXIMALE = 10L * 1024 * 1024;
    public static final int NOM_MAXIMAL = 200;

    public PieceDEchange {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(empreinte, "empreinte");
        Objects.requireNonNull(analyse, "analyse");
        nom = nom == null ? "" : nom.strip();
        if (nom.isEmpty() || nom.length() > NOM_MAXIMAL || nom.contains("/") || nom.contains("\\")
                || nom.contains("..")) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.nom-de-piece-invalide",
                    "Le nom d'une pièce compte de 1 à {{maximum}} caractères, sans chemin.",
                    ParametreDeRefus.texte("maximum", String.valueOf(NOM_MAXIMAL)));
        }
        if (taille <= 0 || taille > TAILLE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.taille-de-piece",
                    "Une pièce d'échange pèse au plus {{maximum}} Mio, et n'est jamais vide.",
                    ParametreDeRefus.texte("maximum", String.valueOf(TAILLE_MAXIMALE / (1024 * 1024))));
        }
        if (analyse == EtatDAnalyse.MENACE) {
            throw new IllegalArgumentException("Une pièce reconnue comme menace n'entre jamais.");
        }
    }
}
