package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Témoin, tenu hors de la base, d'un maillon du journal d'un établissement (Devis 16.14, ADR-0115).
 *
 * <p>La chaîne d'empreintes ne s'oppose pas à qui la recalcule tout entière : seul un témoin qu'il ne peut ni
 * modifier ni retirer le trahit.
 */
public record AncrageDuJournal(IdentifiantEtablissement etablissement, NatureDAncrage nature, TeteDeChaine temoin) {

    public AncrageDuJournal {
        if (etablissement == null || nature == null || temoin == null) {
            throw new RegleMetierViolee("refus.domaine.journal.temoin-journal-porte-etablissement-nature-maillon-atteste",
                    "Un témoin du journal porte son établissement, sa nature et le maillon attesté.");
        }
        if (temoin.rang() == 0) {
            throw new RegleMetierViolee("refus.domaine.journal.origine-chaine-atteste-meme-tous",
                    "L'origine de la chaîne ne s'atteste pas : elle est la même pour tous.");
        }
    }
}
