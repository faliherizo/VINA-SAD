package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * Catégories que le Contrat demande de signaler dans la demande d'autorisation (10.26.02 b) :
 * l'organisme décide en sachant si l'IA touche des renseignements protégés, et lesquels.
 */
public enum CategorieDeRenseignements {
    RENSEIGNEMENTS_PERSONNELS,
    RENSEIGNEMENTS_DE_SANTE,
    RENSEIGNEMENTS_CONFIDENTIELS
}
