package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une modification de la fiche telle que l'historique la relit, avec son rang : la première
 * modification d'un usager est la version 1.
 */
public record VersionDeLaFiche(int numero, ModificationDeLaFiche modification) {

    public VersionDeLaFiche {
        if (numero < 1 || modification == null) {
            throw new RegleMetierViolee("refus.domaine.usager.version-fiche-rang-partir-1-modification",
                    "Une version de fiche a un rang à partir de 1 et une modification.");
        }
    }
}
