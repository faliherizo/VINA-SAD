package ca.vinaitsolution.telesoin.domain.chronologie;

/**
 * Port : met un dossier exporté en archive (critère 3.8, ADR-0054) — un document lisible, le contenu
 * structuré de chaque rubrique, et un manifeste qui donne l'empreinte de chaque fichier, l'auteur, la date,
 * l'établissement, les rubriques incluses et celles exclues avec leur raison.
 *
 * <p>Il met en forme et ne décide rien : ce que contient le dossier, et ce qu'il ne contient pas, a déjà
 * été arrêté par {@link DossierExporte}.
 */
public interface ProducteurDuPaquetDuDossier {

    PaquetDuDossier produire(DossierExporte dossier);
}
