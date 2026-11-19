package ca.vinaitsolution.telesoin.application.organisation;

import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;

/**
 * Une valeur de référentiel retenue — programme, service, type d'unité —, telle qu'un écran la
 * montre. Elle reste lisible désactivée : ce qui a été choisi ne disparaît pas de l'écran parce que
 * la liste a changé (ADR-0004).
 */
public record VueChoix(String id, String code, String libelle, boolean active) {

    public static VueChoix de(ValeurDeReferentiel valeur) {
        return new VueChoix(valeur.id().valeur().toString(), valeur.code(), valeur.libelles().francais(),
                valeur.active());
    }
}
