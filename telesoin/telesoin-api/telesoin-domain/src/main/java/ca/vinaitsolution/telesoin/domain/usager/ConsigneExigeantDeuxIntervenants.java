package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Une consigne de sécurité, non retirée, dont la catégorie exige deux intervenants (critère 3.5 du Devis,
 * ADR-0055), telle que le port {@link ConsignesExigeantDeuxIntervenants} la livre à la planification : en
 * clair et avec sa période de validité, pour que chaque occurrence soit jugée au jour où elle a lieu.
 *
 * @param enClair la catégorie, et le texte quand la personne peut lire les consignes
 * @param fin     le dernier jour où elle vaut, s'il est connu
 */
public record ConsigneExigeantDeuxIntervenants(String enClair, LocalDate debut, Optional<LocalDate> fin) {

    public ConsigneExigeantDeuxIntervenants {
        if (enClair == null || enClair.isBlank() || debut == null) {
            throw new RegleMetierViolee("refus.domaine.usager.consigne-exige-deux-intervenants-dit-clair-avec",
                    "Une consigne qui exige deux intervenants se dit en clair, avec son début.");
        }
        fin = fin == null ? Optional.empty() : fin;
    }

    /** Vrai si elle vaut ce jour-là : à compter de son début, jusqu'à sa fin comprise. */
    public boolean vautLe(LocalDate jour) {
        return !jour.isBefore(debut) && fin.map(dernierJour -> !jour.isAfter(dernierJour)).orElse(true);
    }
}
