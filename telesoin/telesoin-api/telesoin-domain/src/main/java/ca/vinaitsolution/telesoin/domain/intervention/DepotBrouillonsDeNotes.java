package ca.vinaitsolution.telesoin.domain.intervention;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des brouillons de notes d'intervention (critère 4.5 du Devis, ADR-0057). Toute lecture est bornée à
 * l'établissement du contexte; un brouillon clos ne se modifie plus.
 */
public interface DepotBrouillonsDeNotes {

    /** Crée ou met à jour le brouillon. */
    void enregistrer(BrouillonDeNote brouillon);

    /** Consigne la note et ferme le brouillon qui l'a produite, ensemble ou pas du tout. */
    void inscrire(BrouillonDeNote brouillon, NoteIntervention note);

    Optional<BrouillonDeNote> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Les brouillons en cours de cet auteur pour cet usager, les plus récents d'abord. */
    List<BrouillonDeNote> enCoursDe(ContexteAutorisation contexte, IdentifiantUsager usager, String auteur,
                                    int limite);
}
