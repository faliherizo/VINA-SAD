package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;
import java.util.UUID;

/**
 * Un élément de la charge d'un intervenant, tel que l'aperçu et le rapport d'un transfert le nomment
 * (critère 5.12, ADR-0044) : sa nature, son identifiant, l'usager visé s'il y en a un, un libellé en clair
 * et, s'il ne peut pas passer à l'intervenant qui reçoit, pourquoi — il reste alors en place, et le
 * rapport le dit : rien ne se perd en silence.
 */
public record ElementDeCharge(NatureDeCharge nature, UUID identifiant, Optional<IdentifiantUsager> usager,
                              String libelle, Optional<String> empechement) {

    public ElementDeCharge {
        if (nature == null || identifiant == null || libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.continuite.element-charge-nature-identifiant-libelle",
                    "Un élément de charge a une nature, un identifiant et un libellé.");
        }
        usager = usager == null ? Optional.empty() : usager;
        empechement = empechement == null ? Optional.empty() : empechement.filter(texte -> !texte.isBlank());
    }

    public boolean estTransferable() {
        return empechement.isEmpty();
    }

    /** Le même élément, laissé en place pour cette raison. */
    public ElementDeCharge empeche(String raison) {
        return new ElementDeCharge(nature, identifiant, usager, libelle, Optional.of(raison));
    }
}
