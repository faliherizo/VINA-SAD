package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

import java.util.Objects;
import java.util.UUID;

/** Un tenant de la plateforme VHP, désigné par l'identifiant qu'elle lui a attribué à sa création. */
public record LocataireVhp(UUID valeur) {

    public LocataireVhp {
        Objects.requireNonNull(valeur, "valeur");
    }

    @Override
    public String toString() {
        return valeur.toString();
    }
}
