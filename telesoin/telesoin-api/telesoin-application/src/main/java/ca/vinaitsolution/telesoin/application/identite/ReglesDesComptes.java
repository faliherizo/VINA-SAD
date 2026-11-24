package ca.vinaitsolution.telesoin.application.identite;

/**
 * Ce qu'un compte doit respecter pour s'ouvrir ou se réactiver dans un établissement : sa politique
 * des mots de passe (DYN-05), le plafond de licences de son contrat (DYN-SA-08) et, à sa création, la
 * séparation des tâches entre les permissions de ses rôles codés (critère 18.8, ADR-0082).
 */
public record ReglesDesComptes(PolitiqueDesMotsDePasse motsDePasse, PlafondDesLicences licences,
                               CumulDesRolesDeDepart separation) {
}
