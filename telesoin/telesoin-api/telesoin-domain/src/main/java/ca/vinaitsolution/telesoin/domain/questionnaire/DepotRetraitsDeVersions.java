package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;

/**
 * Port des retraits de versions (critère 4.10), consignés en ajout seul.
 *
 * <p>Distinct du port de rédaction, que les doubles de test et les modèles de paramétrage
 * implémentent déjà : un retrait est un acte d'exploitation, non une écriture du brouillon.
 */
public interface DepotRetraitsDeVersions {

    /** Consigne un retrait; une version déjà retirée ne l'est pas deux fois. */
    void consigner(RetraitDeVersion retrait);

    /** Retraits des versions d'un questionnaire dans l'établissement du contexte. */
    List<RetraitDeVersion> retraits(ContexteAutorisation contexte, String code);
}
