package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Un essai à blanc d'une version de format (critère 9.1, ADR-0110) : l'empreinte du fichier, ce qui s'est lu, qui et
 * quand. Le contenu du fichier, qui nomme des usagers, n'est pas conservé.
 */
public record EssaiDeFormat(UUID identifiant, UUID format, String empreinte, int lignesLues, int erreurs, String par,
                            Instant le) {

    public EssaiDeFormat {
        if (identifiant == null || format == null || empreinte == null || empreinte.length() != 64 || lignesLues < 0
                || erreurs < 0 || par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.essai-dit-version-empreinte-fichier-son-resultat",
                    "Un essai dit la version, l'empreinte du fichier, son résultat et son auteur.");
        }
    }

    public boolean reussi() {
        return erreurs == 0 && lignesLues > 0;
    }
}
