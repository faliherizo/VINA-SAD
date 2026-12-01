package ca.vinaitsolution.telesoin.domain.intervention;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Addenda d'une note d'intervention (Devis 4.6; ADR-0039) : ce qu'on ajoute après coup sans rien
 * corriger — un renseignement reçu plus tard, une précision, la suite donnée.
 *
 * <p>Distinct de la rectification : une rectification dit que la note était fausse et la remplace à la
 * lecture; un addenda dit qu'elle était incomplète et s'y ajoute. La note complétée n'est ni modifiée ni
 * marquée rectifiée; l'addenda se lit avec elle, sous elle. Comme la note, il est en écriture seule.
 *
 * @param note la note complétée
 */
public record AddendaDeNote(UUID identifiant, UUID note, IdentifiantUsager usager,
                            IdentifiantEtablissement etablissement, String texte, String auteur,
                            Instant consigneA) {

    private static final int TEXTE_MAXIMAL = 4_000;

    public AddendaDeNote {
        if (identifiant == null || note == null || usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.intervention.addenda-porte-sa-note-son-usager-son",
                    "Un addenda porte sa note, son usager et son établissement.");
        }
        if (texte == null || texte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.intervention.addenda-vide-complete-rien",
                    "Un addenda vide ne complète rien.");
        }
        if (texte.strip().length() > TEXTE_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.intervention.addenda-tient-caracteres",
                    "Un addenda tient en {{texteMaximal}} caractères.",
                    ParametreDeRefus.texte("texteMaximal", String.valueOf(TEXTE_MAXIMAL)));
        }
        if (auteur == null || auteur.isBlank() || consigneA == null) {
            throw new RegleMetierViolee("refus.domaine.intervention.addenda-imputable-son-auteur-son-instant",
                    "Un addenda est imputable à son auteur, à son instant.");
        }
        texte = texte.strip();
    }
}
