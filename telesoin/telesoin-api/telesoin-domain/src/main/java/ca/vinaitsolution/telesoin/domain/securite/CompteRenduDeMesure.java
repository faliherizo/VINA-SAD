package ca.vinaitsolution.telesoin.domain.securite;

import java.util.UUID;

/**
 * Compte rendu de l'application et de l'efficacité d'une mesure (10.23.05 a ii).
 *
 * @param mesure la mesure dont on rend compte, inscrite au même événement
 */
public record CompteRenduDeMesure(UUID identifiant, UUID mesure, String texte, Signature signature)
        implements InscriptionAuRegistre {

    public CompteRenduDeMesure {
        Inscriptions.exigerIdentite(identifiant, signature);
        if (mesure == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.compte-rendu-designe-mesure-dont-rend-compte",
                    "Un compte rendu désigne la mesure dont il rend compte.");
        }
        texte = Textes.exiger(texte, "l'application et l'efficacité de la mesure");
    }
}
