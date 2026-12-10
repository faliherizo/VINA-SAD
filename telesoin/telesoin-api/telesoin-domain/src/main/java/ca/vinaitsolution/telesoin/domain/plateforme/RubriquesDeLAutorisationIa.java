package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Ce sur quoi l'organisme s'est prononcé : les rubriques a) à e) de la demande d'autorisation
 * (Contrat 10.26.02).
 *
 * <p>Toutes sont exigées, y compris les tiers : « aucun » est une réponse que l'organisme doit avoir
 * lue, un champ vide n'en est pas une. Les catégories de renseignements (b) peuvent, elles, être
 * vides : une IA qui ne traite que le mode d'emploi de l'application n'en touche aucune.
 *
 * @param natureEtFinalites a) nature et finalités de l'utilisation envisagée
 * @param typesDeDonnees    b) types de données traitées
 * @param categories        b) dont renseignements personnels, de santé, confidentiels
 * @param mesures           c) mesures de sécurité, de gouvernance et de transparence
 * @param tiers             d) fournisseurs, sous-contractants ou services infonuagiques tiers
 * @param lieuDeTraitement  e) lieu d'hébergement ou de traitement des données
 */
public record RubriquesDeLAutorisationIa(String natureEtFinalites, String typesDeDonnees,
                                         Set<CategorieDeRenseignements> categories, String mesures,
                                         String tiers, String lieuDeTraitement) {

    public RubriquesDeLAutorisationIa {
        natureEtFinalites = exiger(natureEtFinalites, "a) la nature et les finalités");
        typesDeDonnees = exiger(typesDeDonnees, "b) les types de données traitées");
        mesures = exiger(mesures, "c) les mesures de sécurité, de gouvernance et de transparence");
        tiers = exiger(tiers, "d) les tiers impliqués (écrire « aucun » s'il n'y en a pas)");
        lieuDeTraitement = exiger(lieuDeTraitement, "e) le lieu d'hébergement ou de traitement");
        categories = categories == null || categories.isEmpty()
                ? Collections.unmodifiableSet(EnumSet.noneOf(CategorieDeRenseignements.class))
                : Collections.unmodifiableSet(EnumSet.copyOf(categories));
    }

    /** Longueur d'un texte du registre : un résumé de ce que dit l'écrit, que l'écrit lui-même complète. */
    public static final int LONGUEUR_MAXIMALE = 4000;

    private static String exiger(String valeur, String rubrique) {
        if (valeur == null || valeur.isBlank()) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.rubrique-d-autorisation-manquante",
                    "Rubrique manquante (Contrat 10.26.02) : {{rubrique}}.",
                    ParametreDeRefus.texte("rubrique", rubrique));
        }
        return borner(valeur.strip(), rubrique);
    }

    /** Refuse un texte trop long plutôt que de le tronquer : une condition coupée ne dit plus la même chose. */
    static String borner(String texte, String quoi) {
        if (texte.length() > LONGUEUR_MAXIMALE) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.depasse-caracteres-resumez-ecrit-organisme-fait-foi",
                    "{{quoi}} dépasse {{longueurMaximale}} caractères : résumez, l'écrit de l'organisme fait "
                    + "foi.",
                    ParametreDeRefus.texte("quoi", String.valueOf(quoi)),
                    ParametreDeRefus.nombre("longueurMaximale", LONGUEUR_MAXIMALE));
        }
        return texte;
    }
}
