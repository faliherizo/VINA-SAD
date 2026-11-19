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
}
