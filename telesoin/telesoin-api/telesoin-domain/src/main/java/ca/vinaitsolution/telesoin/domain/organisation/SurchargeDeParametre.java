package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Une valeur fixée pour un territoire ou une unité, à partir d'une date (critère 1.3, ADR-0024).
 *
 * <p>Jamais modifiée, comme celles de l'établissement (DYN-05) : une nouvelle surcharge s'ajoute. Une
 * surcharge <strong>sans valeur</strong> rend le paramètre à la valeur héritée à partir de sa date —
 * c'est ainsi qu'on retire une exception sans effacer qu'elle a existé.
 *
 * @param valeur valeur canonique, ou vide pour revenir à la valeur héritée
 */
public record SurchargeDeParametre(CibleDeSurcharge cible, CleDeModule module, String cle,
                                   Optional<String> valeur, LocalDate effectifDu, String auteur,
                                   Instant saisieA) {

    public SurchargeDeParametre {
        if (cible == null || module == null || cle == null || valeur == null || effectifDu == null
                || auteur == null || saisieA == null) {
            throw new RegleMetierViolee("refus.domaine.organisation.surcharge-parametre-porte-sa-cible-son-module-sa",
                    "Une surcharge de paramètre porte sa cible, son module, sa clé, sa "
                    + "valeur ou son retour à l'héritage, sa date d'effet, son auteur et son instant de saisie.");
        }
    }

    public boolean estUnRetourALHeritage() {
        return valeur.isEmpty();
    }
}
