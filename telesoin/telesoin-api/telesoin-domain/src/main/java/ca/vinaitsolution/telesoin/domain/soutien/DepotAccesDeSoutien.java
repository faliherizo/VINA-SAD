package ca.vinaitsolution.telesoin.domain.soutien;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des accès de soutien et de leurs décisions, en ajout seul. */
public interface DepotAccesDeSoutien {

    void demander(AccesDeSoutien acces);

    /**
     * Ajoute la dernière décision de cet accès. Une décision concurrente arrivée entre-temps est
     * refusée : une demande ne se décide qu'une fois, et ne se révoque qu'une fois.
     */
    void decider(AccesDeSoutien decide);

    Optional<AccesDeSoutien> acces(UUID identifiant);

    /** Les accès de cet établissement, du plus récent au plus ancien. */
    List<AccesDeSoutien> de(IdentifiantEtablissement etablissement);

    /** Tous les accès demandés par le soutien de la plateforme, du plus récent au plus ancien. */
    List<AccesDeSoutien> tous();
}
