package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;

/**
 * Port des gabarits de plan et de leurs activations (ADR-0142) : des versions en ajout seul, sans méthode de
 * modification ni de suppression; la base les refuse aussi.
 */
public interface DepotGabaritsDePlan extends LectureDesGabaritsDePlan {

    /** Ajoute une version du gabarit; la précédente reste. */
    void definir(GabaritDePlan gabarit);

    /** Toutes les versions de tous les gabarits de l'établissement, par code puis par version. */
    List<GabaritDePlan> versions(IdentifiantEtablissement etablissement);

    /** La version la plus récente de ce gabarit. */
    Optional<GabaritDePlan> enVigueur(IdentifiantEtablissement etablissement, String code);

    /** Ajoute une activation; la plus récente de chaque type fait foi. */
    void activer(ActivationDeGabarit activation);

    /** L'activation la plus récente de chaque type de plan qui en a une, active ou retirée. */
    List<ActivationDeGabarit> activations(IdentifiantEtablissement etablissement);
}
