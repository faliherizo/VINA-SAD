package ca.vinaitsolution.telesoin.domain.protocole;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Version publiée d'un protocole : immuable, datée, attribuée.
 *
 * <p>C'est la seule forme qu'un épisode de suivi peut référencer. Une fois publiée, elle n'est jamais
 * modifiée : ajuster le protocole revient à publier la version suivante, et les usagers déjà inscrits
 * demeurent rattachés à la leur jusqu'à migration explicite (décision AD-03).
 */
public record VersionPubliee(String code, int numeroVersion, IdentifiantEtablissement etablissement,
                             String libelle, List<ParametreSuivi> parametres, List<RegleAlerte> regles,
                             List<String> questionnaires, Instant publieeA, String publieePar) {

    public VersionPubliee {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.protocole.code-protocole-obligatoire",
                    "Le code du protocole est obligatoire.");
        }
        if (numeroVersion < 1) {
            throw new RegleMetierViolee("refus.domaine.protocole.numero-version-commence-1",
                    "Le numéro de version commence à 1.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.protocole.version-publiee-porte-toujours-etablissement",
                    "Une version publiée porte toujours son établissement.");
        }
        if (publieeA == null) {
            throw new RegleMetierViolee("refus.domaine.protocole.date-publication-obligatoire",
                    "La date de publication est obligatoire.");
        }
        if (publieePar == null || publieePar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.protocole.auteur-publication-doit-etre-identifie-tracabilite-exige",
                    "L'auteur de la publication doit être identifié — la traçabilité l'exige.");
        }
        parametres = parametres == null ? List.of() : List.copyOf(parametres);
        regles = regles == null ? List.of() : List.copyOf(regles);
        questionnaires = questionnaires == null ? List.of() : List.copyOf(questionnaires);

        if (parametres.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.protocole.version-publiee-suit-moins-parametre",
                    "Une version publiée suit au moins un paramètre.");
        }
    }

    /** Fige un brouillon validé en version. Le brouillon demeure et peut continuer d'évoluer. */
    public static VersionPubliee depuis(BrouillonProtocole brouillon, int numeroVersion,
                                        Instant maintenant, String auteur) {
        brouillon.exigerPubliable();
        return new VersionPubliee(brouillon.code(), numeroVersion, brouillon.etablissement(),
                brouillon.libelle(), brouillon.parametres(), brouillon.regles(),
                brouillon.questionnaires(), maintenant, auteur);
    }
}
