package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Port : aviser l'équipe de l'usager de ce que la représentation demande (US-646, ADR-0263) — une revue qui approche,
 * une représentation échue, un usager qui atteint le seuil d'âge. L'équipe décide; rien ne bascule ici. L'adaptateur
 * en fait une tâche de l'équipe responsable, dédupliquée sur son fait.
 */
@FunctionalInterface
public interface AvisALEquipe {

    void aviser(ContexteAutorisation systeme, Avis avis);

    /** Ce dont l'équipe est avisée. */
    enum Nature {
        REVUE_A_FAIRE,
        REPRESENTATION_ECHUE,
        SEUIL_D_AGE_ATTEINT
    }

    /**
     * Un avis : l'usager, la nature, le fait qui le déduplique, à qui le confier sans équipe responsable, et pour quand.
     *
     * @param porteurDeSecours la personne qui a désigné le représentant, si l'usager n'a pas d'équipe responsable
     */
    record Avis(IdentifiantUsager usager, Nature nature, UUID fait, String porteurDeSecours, LocalDate echeance) {
    }
}
