package ca.vinaitsolution.telesoin.domain.usager;

import java.time.Instant;

/**
 * Le compte de l'usager à la fin de son suivi (US-645, ADR-0244) : suspendu quand le dernier épisode est clos depuis le
 * délai retenu, réactivé dès qu'un nouvel épisode s'ouvre. Une fiche jamais suivie ne touche pas au compte : il n'y a
 * pas de fin à un suivi qui n'a pas commencé. Seule la suspension pour fin du suivi se lève ici; un compte suspendu
 * pour un autre motif (décès, fusion) ou désactivé par l'administration reste tel quel.
 */
public final class FinDuSuiviDuCompte {

    /** Ce que le traitement fait du compte. */
    public enum Decision {
        /** Rien : le suivi continue, le délai court encore, ou le compte n'est pas de ce ressort. */
        AUCUNE,
        /** Le dernier épisode est clos depuis le délai : suspendre. */
        SUSPENDRE,
        /** Un épisode s'est rouvert : lever la suspension pour fin du suivi. */
        REACTIVER
    }

    /** L'état du compte, tel que la décision le lit. */
    public enum EtatDuCompte {
        /** Ouvert. */
        ACTIF,
        /** Suspendu pour la fin du suivi, et pour aucun autre motif. */
        SUSPENDU_POUR_LA_FIN_DU_SUIVI,
        /** Désactivé, ou suspendu pour un autre motif : la fin du suivi n'y touche pas. */
        AUTRE
    }

    private FinDuSuiviDuCompte() {
    }

    public static Decision decider(EtatDuCompte compte, SuiviDeLaFiche suivi, DelaiDeSuspensionApresLeSuivi delai,
                                   Instant maintenant) {
        if (compte == EtatDuCompte.SUSPENDU_POUR_LA_FIN_DU_SUIVI) {
            return suivi.ouvert() ? Decision.REACTIVER : Decision.AUCUNE;
        }
        if (compte != EtatDuCompte.ACTIF || suivi.ouvert()) {
            return Decision.AUCUNE;
        }
        return suivi.derniereCloture()
                .filter(cloture -> !maintenant.isBefore(cloture.le().plus(delai.duree())))
                .map(cloture -> Decision.SUSPENDRE).orElse(Decision.AUCUNE);
    }
}
