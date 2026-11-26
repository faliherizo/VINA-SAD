package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.List;

/**
 * Port de lecture des pièces jointes du dossier pour son export (critères 3.7 et 3.8, ADR-0130) : le module qui les
 * tient en fournit la réalisation, comme chaque rubrique fournit sa {@link SourceDeLaChronologie}.
 *
 * <p><strong>Contrat</strong>, commun à toutes les réalisations : la source applique la permission et la portée
 * d'équipe de la consultation des pièces; elle ne rend que les pièces <em>versées au dossier</em> de cet usager —
 * jamais une pièce en quarantaine ou refusée (ADR-0089), jamais une menace (ADR-0094) — et n'écrit rien. Le contenu
 * se lit une pièce à la fois, à la demande du producteur : un dossier aux nombreuses pièces ne tient jamais toutes
 * ses pièces en mémoire.
 */
public interface SourceDesPiecesJointes {

    /** Le module qui tient les pièces : inactif pour l'établissement, la source n'est pas lue. */
    CleDeModule module();

    /** La même garde que la consultation des pièces, sans rien lire. */
    boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** Les pièces de l'usager, retirées comprises, de la plus ancienne à la plus récente. */
    List<PieceDuDossier> pieces(ContexteAutorisation contexte, IdentifiantUsager usager);

    /**
     * Le contenu en clair d'une pièce non retirée, revérifié contre son empreinte : un contenu qui ne lui correspond
     * plus est refusé, l'export ne livre pas un fichier altéré.
     */
    byte[] contenu(ContexteAutorisation contexte, IdentifiantUsager usager, PieceDuDossier piece);
}
