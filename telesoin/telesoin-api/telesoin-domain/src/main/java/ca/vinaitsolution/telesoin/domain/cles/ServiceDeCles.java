package ca.vinaitsolution.telesoin.domain.cles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port du service de gestion des clés (Devis 16.8, 16.10, 22.4; ADR-0060) : une clé maîtresse par établissement,
 * qui ne quitte jamais le service. Le logiciel ne lui confie que des clés de données à envelopper ou désenvelopper.
 *
 * <p>Contrat commun à toute implémentation, éprouvé par une suite de tests de contrat : envelopper crée la clé
 * maîtresse au besoin; une clé enveloppée par une version pivotée depuis se désenveloppe toujours; après la
 * destruction, plus rien ne se désenveloppe ({@link CleDetruite}).
 */
public interface ServiceDeCles {

    /** Enveloppe la clé de données par la version courante de la clé maîtresse, créée au premier usage. */
    CleEnveloppee envelopper(IdentifiantEtablissement etablissement, byte[] cleDeDonnees);

    /** Les octets de la clé de données; {@link CleDetruite} si la clé maîtresse a été détruite. */
    byte[] desenvelopper(IdentifiantEtablissement etablissement, CleEnveloppee cle);

    /** Crée une nouvelle version de la clé maîtresse, qui enveloppera désormais; rend son identifiant. */
    String pivoter(IdentifiantEtablissement etablissement);

    /** Détruit la clé maîtresse et toutes ses versions : ce qu'elles enveloppaient devient illisible. */
    void detruire(IdentifiantEtablissement etablissement);
}
