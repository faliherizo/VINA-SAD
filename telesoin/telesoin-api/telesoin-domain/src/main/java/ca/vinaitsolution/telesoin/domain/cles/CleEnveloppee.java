package ca.vinaitsolution.telesoin.domain.cles;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Arrays;

/**
 * Une clé de données chiffrée par la clé maîtresse d'un établissement (chiffrement en enveloppe, ADR-0060) : la
 * version de la clé maîtresse qui l'a enveloppée, et les octets enveloppés. Seul le service de clés sait la
 * désenvelopper; détruite la clé maîtresse, elle ne se désenveloppe plus (effacement cryptographique, Devis 22.4).
 */
public record CleEnveloppee(String versionDeCle, byte[] octets) {

    public CleEnveloppee {
        if (versionDeCle == null || versionDeCle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.cles.cle-enveloppee-nomme-version-cle-maitresse-qui",
                    "Une clé enveloppée nomme la version de la clé maîtresse qui l'enveloppe.");
        }
        if (octets == null || octets.length == 0) {
            throw new RegleMetierViolee("refus.domaine.cles.cle-enveloppee-porte-octets",
                    "Une clé enveloppée porte ses octets.");
        }
        octets = octets.clone();
    }

    @Override
    public byte[] octets() {
        return octets.clone();
    }

    @Override
    public boolean equals(Object autre) {
        return autre instanceof CleEnveloppee cle && versionDeCle.equals(cle.versionDeCle)
                && Arrays.equals(octets, cle.octets);
    }

    @Override
    public int hashCode() {
        return 31 * versionDeCle.hashCode() + Arrays.hashCode(octets);
    }

    @Override
    public String toString() {
        return "CleEnveloppee[" + versionDeCle + ", " + octets.length + " octets]";
    }
}
