package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * FONC-S12 — version de l'application servie, telle que la construction l'a produite.
 *
 * <p>Le commit et l'instant de construction peuvent manquer — une image construite hors du dépôt
 * git n'en connaît pas le commit. Ils sont alors dits inconnus, jamais remplacés par une valeur
 * plausible : une version qu'on ne peut rattacher à rien ne doit pas paraître traçable.
 *
 * @param numero       version de la construction (Maven), obligatoire
 * @param commit       commit abrégé dont la construction est issue, s'il est connu
 * @param construiteLe instant de la construction, s'il est connu
 */
public record VersionDeLApplication(String numero, Optional<String> commit, Optional<Instant> construiteLe) {

    static final Pattern COMMIT = Pattern.compile("[0-9a-f]{7,40}");

    public VersionDeLApplication {
        if (numero == null || numero.isBlank()) {
            throw new LivraisonInvalide("refus.domaine.plateforme.version-porte-numero",
                    "Une version porte un numéro.");
        }
        if (commit == null || construiteLe == null) {
            throw new LivraisonInvalide("refus.domaine.plateforme.commit-instant-inconnu-dit-vide-non-nul",
                    "Un commit ou un instant inconnu se dit vide, non nul.");
        }
        if (commit.isPresent() && !COMMIT.matcher(commit.get()).matches()) {
            throw new LivraisonInvalide("refus.domaine.plateforme.commit-git",
                    "« {{commit}} » n'est pas un commit git.",
                    ParametreDeRefus.texte("commit", String.valueOf(commit.get())));
        }
    }
}
