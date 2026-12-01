package ca.vinaitsolution.telesoin.application.mesure;

import ca.vinaitsolution.telesoin.application.exercice.CatalogueDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Catalogue des paramètres mesurés qu'une règle de consignation peut désigner (Devis 4.1, ADR-0056) : ceux
 * que la plateforme sait recevoir (AD-08). Une règle par paramètre décide quels champs d'exercice en saisissent
 * la valeur pour un usager; elle ne touche ni aux appareils, ni à l'usager, ni à ses proches.
 */
public final class ParametresConsignables implements CatalogueDeConsignation {

    @Override
    public NatureDeConsignation nature() {
        return NatureDeConsignation.PARAMETRE_DE_MESURE;
    }

    @Override
    public List<ReferenceConsignable> references(IdentifiantEtablissement etablissement) {
        return Arrays.stream(Parametre.values())
                .map(parametre -> new ReferenceConsignable(nature(), parametre.name(), parametre.libelle(), true))
                .toList();
    }

    @Override
    public String exigerConnue(IdentifiantEtablissement etablissement, String saisie) {
        String nom = Optional.ofNullable(saisie).orElse("").strip().toUpperCase(Locale.ROOT);
        return Arrays.stream(Parametre.values())
                .map(Parametre::name)
                .filter(nom::equals)
                .findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.mesure.parametre-mesure-plateforme",
                        "« {{saisie}} » n'est pas un paramètre mesuré par la plateforme.",
                        ParametreDeRefus.texte("saisie", String.valueOf(saisie))));
    }
}
