package ca.vinaitsolution.telesoin.domain.chronologie;

/**
 * Port : met un dossier exporté sous la forme d'un format (critère 3.8, ADR-0054, ADR-0088) — l'archive ZIP
 * (document lisible, contenu structuré de chaque rubrique, manifeste) ou le Bundle FHIR R4.
 *
 * <p>Il met en forme et ne décide rien : ce que contient le dossier, et ce qu'il ne contient pas, a déjà
 * été arrêté par {@link DossierExporte}. Chaque réalisation déclare le format qu'elle produit; l'export
 * choisit la sienne par ce format, sans connaître aucune réalisation.
 *
 * <p>Contrat commun : un fichier non vide, nommé par l'identifiant au registre et le jour de l'export (ni nom
 * ni NAM), avec l'empreinte SHA-256 de ses octets.
 */
public interface ProducteurDuPaquetDuDossier {

    FormatDuDossierExporte format();

    PaquetDuDossier produire(DossierExporte dossier);
}
