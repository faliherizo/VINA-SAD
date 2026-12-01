package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Un type de document clinique qui se signe : fiche de formulaire, version de plan d'intervention
 * (critère 4.8 du Devis, ADR-0041).
 *
 * <p>Un code, non une énumération : chaque type est déclaré par la source qui sait lire ses
 * documents, et un type nouveau s'ajoute en ajoutant sa source, sans toucher aux règles ni aux
 * signatures déjà faites.
 */
public record TypeDeDocument(String code) {

    private static final Pattern CODE = Pattern.compile("[a-z][a-z0-9-]{1,39}");

    public TypeDeDocument {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.type-document-invalide",
                    "Type de document invalide : « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
    }
}
