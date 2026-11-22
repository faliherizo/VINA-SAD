package ca.vinaitsolution.telesoin.domain.cles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port de chiffrement au repos des données d'un établissement (Devis 16.8, ADR-0060) : chiffrement authentifié par
 * une clé de données propre à chaque contenu, enveloppée par la clé maîtresse de l'établissement. Le chiffré porte
 * de quoi être relu — la clé enveloppée —, jamais la clé en clair.
 */
public interface ChiffrementDesDonnees {

    byte[] chiffrer(IdentifiantEtablissement etablissement, byte[] clair);

    /** Le contenu en clair; {@link CleDetruite} après l'effacement cryptographique de l'établissement. */
    byte[] dechiffrer(IdentifiantEtablissement etablissement, byte[] chiffre);
}
