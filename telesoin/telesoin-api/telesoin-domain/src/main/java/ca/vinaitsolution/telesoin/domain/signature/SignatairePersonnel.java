package ca.vinaitsolution.telesoin.domain.signature;

/**
 * La personne qui signe en personne chez le fournisseur : un utilisateur de Télésoin attesté (ADR-0126), ou une personne
 * sans compte qui signe sur place, devant le professionnel qui l'accompagne (ADR-0209). Son nom paraîtra au certificat.
 */
public sealed interface SignatairePersonnel permits SignataireAtteste, SignataireSurPlace {

    String nom();

    /** Le compte de Télésoin dont l'authentification est attestée au fournisseur pour ouvrir la session. */
    SignataireAtteste atteste();
}
