package ca.vinaitsolution.telesoin.domain.partage;

import java.util.UUID;

/** Équipe clinique responsable d'un ensemble d'usagers et d'alertes. */
public record IdentifiantEquipe(UUID valeur) {

    public IdentifiantEquipe {
        if (valeur == null) {
            throw new RegleMetierViolee("refus.domaine.partage.identifiant-equipe-obligatoire",
                    "L'identifiant d'équipe est obligatoire.");
        }
    }

    @Override
    public String toString() {
        return valeur.toString();
    }
}
