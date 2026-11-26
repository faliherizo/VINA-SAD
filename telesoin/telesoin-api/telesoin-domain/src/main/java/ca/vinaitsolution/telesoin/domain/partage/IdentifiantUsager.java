package ca.vinaitsolution.telesoin.domain.partage;

import java.util.UUID;

/** Identifiant technique d'un usager, distinct de son NAM. */
public record IdentifiantUsager(UUID valeur) {

    public IdentifiantUsager {
        if (valeur == null) {
            throw new RegleMetierViolee("refus.domaine.partage.identifiant-usager-obligatoire",
                    "L'identifiant d'usager est obligatoire.");
        }
    }

    public static IdentifiantUsager de(String texte) {
        return new IdentifiantUsager(UUID.fromString(texte));
    }

    @Override
    public String toString() {
        return valeur.toString();
    }
}
