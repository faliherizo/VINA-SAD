package ca.vinaitsolution.telesoin.domain.securite;

import java.util.UUID;

/**
 * Mesure de résolution ou d'atténuation (10.23.05 a i, b vi), documentée avec sa date.
 *
 * <p>Une mesure envisagée ne devient pas « prise » par réécriture : son application et son efficacité
 * s'inscrivent dans un {@link CompteRenduDeMesure}, ce dont le fournisseur rend compte (a ii).
 */
public record MesureDeSecurite(UUID identifiant, String description, EcheanceDeMesure echeance,
                               Signature signature) implements InscriptionAuRegistre {

    public MesureDeSecurite {
        Inscriptions.exigerIdentite(identifiant, signature);
        description = Textes.exiger(description, "vi) la mesure");
        if (echeance == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.rubrique-vi-mesure-porte-date-delai-execution",
                    "Rubrique vi) : une mesure porte sa date ou son délai d'exécution.");
        }
    }
}
