package ca.vinaitsolution.telesoin.domain.intervention;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import java.util.List;

/**
 * Port des retraits de versions de gabarits de notes (critère 4.10, US-615, ADR-0219), consignés en ajout seul.
 *
 * <p>Distinct du port des gabarits, comme celui des formulaires l'est de leur rédaction : un retrait est un acte
 * d'exploitation décidé sous sa propre permission, non une version de plus.
 */
public interface DepotRetraitsDeGabarits {

    /** Consigne un retrait; une version déjà retirée ne l'est pas deux fois. */
    void consigner(RetraitDeVersion retrait);

    /** Les retraits de tous les gabarits de l'établissement. */
    List<RetraitDeVersion> retraits(IdentifiantEtablissement etablissement);

    /** Les retraits des versions de ce gabarit. */
    List<RetraitDeVersion> retraits(IdentifiantEtablissement etablissement, String code);
}
