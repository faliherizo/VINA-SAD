package ca.vinaitsolution.telesoin.domain.signature;

/** La personne qui signe en personne chez le fournisseur (ADR-0126) : son nom, tel qu'il paraîtra au certificat. */
public sealed interface SignatairePersonnel permits SignataireAtteste {

    String nom();
}
