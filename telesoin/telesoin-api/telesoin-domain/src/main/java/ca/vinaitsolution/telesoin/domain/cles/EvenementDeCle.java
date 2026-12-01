package ca.vinaitsolution.telesoin.domain.cles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Une étape du cycle de vie de la clé maîtresse d'un établissement, au registre des clés (Devis 16.10, ADR-0060) :
 * quoi, quelle version, par qui, quand et pourquoi. Le registre ne contient jamais de clé.
 */
public record EvenementDeCle(UUID identifiant, IdentifiantEtablissement etablissement, NatureDEvenementDeCle nature,
                             String versionDeCle, String par, Instant le, String motif) {

    public EvenementDeCle {
        if (identifiant == null || etablissement == null || nature == null || le == null) {
            throw new RegleMetierViolee("refus.domaine.cles.evenement-cle-nomme-etablissement-nature-instant",
                    "Un événement de clé nomme son établissement, sa nature et son instant.");
        }
        if (par == null || par.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.cles.evenement-cle-nomme-qui-provoque",
                    "Un événement de clé nomme qui l'a provoqué.");
        }
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.cles.evenement-cle-dit-pourquoi",
                    "Un événement de clé dit pourquoi.");
        }
        motif = motif.strip();
    }
}
