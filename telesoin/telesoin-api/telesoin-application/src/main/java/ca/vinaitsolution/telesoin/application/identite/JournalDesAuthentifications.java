package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Journal des authentifications, réussies et refusées (devis 18.13, 18.14).
 *
 * <p>Port distinct de l'aspect de journalisation : une connexion n'a pas encore de contexte
 * d'autorisation, et c'est précisément ce que l'aspect exige pour rattacher une ligne. Les refus
 * nourrissent aussi la détection des refus répétés (FONC-S08).
 */
public interface JournalDesAuthentifications {

    /**
     * @param compte identifiant de connexion, ou l'identifiant attesté par le fournisseur
     * @param motif  cause technique du refus, pour l'enquête; jamais montrée à la personne
     */
    void refus(IdentifiantEtablissement etablissement, String compte, String motif);

    void reussite(IdentifiantEtablissement etablissement, String compte, String voie);

    /**
     * Tentative sur un identifiant qu'aucun compte ne porte (devis 18.13, US-474) : consignée au registre d'exploitation
     * de la plateforme, sans établissement à qui l'imputer, et sans l'identifiant saisi en clair.
     *
     * @param identifiantSaisi ce que la personne a saisi; jamais conservé tel quel
     * @param voie             le nom court de la voie, seul consigné au registre : 32 caractères au plus
     * @param motif            cause technique, pour l'enquête : au journal technique seulement
     */
    void compteInconnu(String identifiantSaisi, String voie, String motif);

    /**
     * Le compte, ou son second facteur, vient de se verrouiller après des échecs répétés.
     *
     * @param motif ce qui s'est verrouillé, pour l'enquête; jamais montré à la personne
     */
    void verrouillage(IdentifiantEtablissement etablissement, String compte, String motif);

    /**
     * La session s'est fermée : déconnexion demandée, inactivité, revalidation échue ou compte retiré.
     *
     * @param cause la raison de la fermeture, pour l'enquête
     */
    void fermeture(IdentifiantEtablissement etablissement, String compte, String cause);
}
