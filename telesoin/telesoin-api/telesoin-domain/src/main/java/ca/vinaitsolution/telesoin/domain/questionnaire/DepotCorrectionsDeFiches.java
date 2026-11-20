package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/** Port des corrections de fiches de formulaire (Devis 4.6), en ajout seul. */
public interface DepotCorrectionsDeFiches {

    void consigner(CorrectionDeFiche correction);

    /** Les corrections des fiches d'un usager, dans l'établissement du contexte, les plus anciennes d'abord. */
    List<CorrectionDeFiche> correctionsDe(ContexteAutorisation contexte, IdentifiantUsager usager);
}
