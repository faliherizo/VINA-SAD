package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Un écran d'administration du module, que la plateforme liste dans son menu commun.
 *
 * @param chemin         relatif à l'interface du module
 * @param permission     celle qui l'ouvre, déclarée par le même manifeste
 * @param fonctionnalite celle dont il dépend; vide pour un écran du socle
 */
public record SectionVhp(String code, String cleLibelle, String chemin, String permission,
                         Optional<String> fonctionnalite) {

    private static final Pattern CODE = Pattern.compile("[a-z][a-z0-9-]{0,59}");
    private static final Pattern CHEMIN = Pattern.compile("(/[a-z0-9][a-z0-9-]*)+");

    public SectionVhp {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new ManifesteVhpInvalide("code de section « " + code + " »");
        }
        if (cleLibelle == null || cleLibelle.isBlank()) {
            throw new ManifesteVhpInvalide("section " + code + " sans clé de libellé");
        }
        if (chemin == null || !CHEMIN.matcher(chemin).matches()) {
            throw new ManifesteVhpInvalide("chemin « " + chemin + " » de la section " + code);
        }
        Objects.requireNonNull(permission, "permission");
        Objects.requireNonNull(fonctionnalite, "fonctionnalite");
    }
}
