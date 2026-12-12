package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.List;

/**
 * Une valeur que le schéma du module déclare, mais que cette plateforme n'offre pas (US-636, ADR-0242) : un
 * fournisseur de signature qu'elle ne configure pas, par exemple. Refusée à la saisie, pour qu'aucun paramètre en
 * vigueur ne nomme ce qui ne peut pas servir.
 */
public class ValeurDeParametreNonOfferte extends ConfigurationInvalide {

    public ValeurDeParametreNonOfferte(String parametre, String valeur, List<String> offertes) {
        super("refus.domaine.plateforme.valeur-non-offerte",
                "« {{valeur}} » n'est pas offert sur cette plateforme pour « {{cle}} » : choisissez l'une des valeurs "
                        + "{{offertes}}.",
                ParametreDeRefus.texte("valeur", valeur), ParametreDeRefus.texte("cle", parametre),
                ParametreDeRefus.texte("offertes", String.valueOf(offertes)));
    }
}
