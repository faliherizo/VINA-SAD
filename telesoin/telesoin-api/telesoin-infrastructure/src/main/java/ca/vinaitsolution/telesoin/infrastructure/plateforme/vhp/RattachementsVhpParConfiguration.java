package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.RattachementsVhp;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Lit la correspondance établissement–tenant d'un réglage : {@code CODE=uuid,CODE2=uuid} (US-639, écart G-3).
 *
 * <p>Une seule valeur, et non une propriété par établissement : elle se pose d'une variable d'environnement. Toute
 * entrée mal écrite fait refuser le démarrage — ignorée, elle laisserait un établissement hors du contrôle de VHP sans
 * que personne ne le voie.
 */
public final class RattachementsVhpParConfiguration {

    private RattachementsVhpParConfiguration() {
    }

    public static RattachementsVhp lire(String reglage) {
        Map<IdentifiantEtablissement, LocataireVhp> lus = new LinkedHashMap<>();
        Arrays.stream(reglage.split(",")).map(String::strip).filter(entree -> !entree.isEmpty())
                .forEach(entree -> ajouter(lus, entree));
        return new RattachementsVhp(lus);
    }

    private static void ajouter(Map<IdentifiantEtablissement, LocataireVhp> lus, String entree) {
        String[] membres = entree.split("=", 2);
        if (membres.length < 2) {
            throw invalide(entree, null);
        }
        LocataireVhp deja = lus.put(etablissement(membres[0].strip(), entree), locataire(membres[1].strip(), entree));
        if (deja != null) {
            throw new IllegalArgumentException("Établissement rattaché deux fois à VHP : « " + entree + " ».");
        }
    }

    private static IdentifiantEtablissement etablissement(String code, String entree) {
        try {
            return new IdentifiantEtablissement(code);
        } catch (RegleMetierViolee codeInvalide) {
            throw invalide(entree, codeInvalide);
        }
    }

    private static LocataireVhp locataire(String identifiant, String entree) {
        try {
            return new LocataireVhp(UUID.fromString(identifiant));
        } catch (IllegalArgumentException pasUnUuid) {
            throw invalide(entree, pasUnUuid);
        }
    }

    private static IllegalArgumentException invalide(String entree, RuntimeException cause) {
        return new IllegalArgumentException("Rattachement VHP illisible : « " + entree
                + " », CODE_ETABLISSEMENT=identifiant-du-tenant attendu.", cause);
    }
}
