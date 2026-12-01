package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les valeurs de référentiel qu'une fiche peut nommer, chargées une fois par requête : une fiche cite
 * une langue, des types d'adresse, des liens, des rôles et des systèmes, et les résoudre un à un
 * relirait les mêmes listes dix fois.
 *
 * <p>Désactivées comprises : ce qu'une fiche a retenu reste lisible (ADR-0004).
 */
final class ValeursDeLaFiche {

    private final Map<IdentifiantValeur, ValeurDeReferentiel> valeurs;

    private ValeursDeLaFiche(Map<IdentifiantValeur, ValeurDeReferentiel> valeurs) {
        this.valeurs = valeurs;
    }

    static ValeursDeLaFiche charger(ConsulterLesReferentiels referentiels, IdentifiantEtablissement etablissement,
                                    Collection<String> types) {
        return new ValeursDeLaFiche(types.stream()
                .flatMap(type -> referentiels.referentiel(etablissement, type).valeurs().stream())
                .collect(Collectors.toMap(ValeurDeReferentiel::id, Function.identity(), (premiere, autre) -> premiere)));
    }

    VueChoix choix(IdentifiantValeur id) {
        ValeurDeReferentiel valeur = valeurs.get(id);
        if (valeur == null) {
            throw new RessourceIntrouvable("refus.application.usager.valeur-referentiel-introuvable",
                    "Valeur de référentiel introuvable : {{id}}",
                    ParametreDeRefus.texte("id", String.valueOf(id.valeur())));
        }
        return VueChoix.de(valeur);
    }

    String libelle(IdentifiantValeur id) {
        return choix(id).libelle();
    }
}
