package ca.vinaitsolution.telesoin.application.identite;

/**
 * Ce qu'un compte doit respecter pour s'ouvrir ou se réactiver dans un établissement : sa politique
 * des mots de passe (DYN-05) et le plafond de licences de son contrat (DYN-SA-08).
 */
public record ReglesDesComptes(PolitiqueDesMotsDePasse motsDePasse, PlafondDesLicences licences) {
}
