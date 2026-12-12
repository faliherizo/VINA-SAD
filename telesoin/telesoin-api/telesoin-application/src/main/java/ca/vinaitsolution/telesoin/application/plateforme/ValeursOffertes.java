package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametreNonOfferte;
import java.util.List;

/**
 * Les valeurs qu'un paramètre à choix admet <strong>sur cette plateforme</strong> (US-636, ADR-0242), parmi celles
 * que son module déclare. Le schéma est le même partout; ce qui est offert dépend de la configuration de
 * l'environnement — un fournisseur de signature non configuré ne se choisit pas.
 */
@FunctionalInterface
public interface ValeursOffertes {

    /** Les choix offerts, dans l'ordre déclaré; vide pour un champ qui n'est pas à choix. */
    List<String> parmi(CleDeModule module, ChampDeConfiguration champ);

    /** Toutes les valeurs déclarées : aucun paramètre ne dépend de la configuration. */
    static ValeursOffertes toutes() {
        return (module, champ) -> champ.choix();
    }

    /** Refuse une valeur canonique que le champ déclare sans que la plateforme l'offre. */
    default void exigerOfferte(CleDeModule module, ChampDeConfiguration champ, String valeur) {
        List<String> offertes = parmi(module, champ);
        if (!champ.choix().isEmpty() && !offertes.contains(valeur)) {
            throw new ValeurDeParametreNonOfferte(champ.cle(), valeur, offertes);
        }
    }
}
