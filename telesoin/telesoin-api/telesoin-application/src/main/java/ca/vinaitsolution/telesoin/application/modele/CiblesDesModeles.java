package ca.vinaitsolution.telesoin.application.modele;

import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ChargementDesReferentiels;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.plateforme.CycleDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.FormulaireDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele;

/**
 * Ce qu'un modèle de paramétrage sait lire et écrire dans un établissement : ses référentiels, ses
 * rôles, ses paramètres, et les volets tenus par d'autres modules — formulaires, cycles de vie
 * (DYN-06).
 */
public record CiblesDesModeles(ChargementDesReferentiels referentiels, ChargementDesRoles roles,
                               CatalogueDesPermissions permissions, ParametresDEtablissement parametres,
                               DepotParametres depotParametres, VoletDeModele<FormulaireDeModele> formulaires,
                               VoletDeModele<CycleDeModele> cycles) {
}
