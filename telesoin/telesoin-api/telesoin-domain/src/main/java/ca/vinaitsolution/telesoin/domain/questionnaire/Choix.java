package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Option de réponse : un <strong>code stable</strong> et un libellé lisible.
 *
 * <p>La distinction est reprise du filtre d'orientation du socle existant, où une option de réponse
 * est un couple clé/valeur, et elle règle un problème précis. Reformuler « Un peu plus » en « Un peu
 * plus qu'hier » ne doit pas rendre incomparables les réponses déjà recueillies : c'est le code qui
 * part à l'extraction, le libellé n'étant que ce que l'usager a lu. Sans cette séparation, toute
 * amélioration de formulation coupe la série de données en deux — sur quatorze mois d'évaluation,
 * c'est une perte sèche.
 *
 * <p>Le code est normalisé en majuscules sans espace pour la même raison qu'un identifiant l'est
 * partout ailleurs : « OUI » et « oui » ne doivent pas coexister dans un fichier remis à l'équipe
 * d'évaluation.
 */
public record Choix(String code, String libelle) {

    public Choix {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-option-reponse-obligatoire",
                    "Le code d'une option de réponse est obligatoire.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.libelle-option-reponse-obligatoire",
                    "Le libellé d'une option de réponse est obligatoire.");
        }
        code = code.trim().toUpperCase().replace(' ', '_');
        libelle = libelle.trim();
        if (!code.matches("^[A-Z0-9][A-Z0-9_-]{0,63}$")) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-option-doit-etre-majuscules-chiffres-tirets",
                    "Le code d'option « {{code}} » doit être en majuscules, chiffres, tirets ou traits bas.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
    }

    /**
     * Option dont le code est dérivé du libellé.
     *
     * <p>Commodité de saisie, pas un choix par défaut souhaitable : un code dérivé change si le
     * libellé change. L'éditeur propose donc toujours de le fixer explicitement.
     */
    public static Choix depuisLeLibelle(String libelle) {
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.libelle-option-reponse-obligatoire",
                    "Le libellé d'une option de réponse est obligatoire.");
        }
        String code = java.text.Normalizer.normalize(libelle, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase()
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        return new Choix(code.isBlank() ? "OPTION" : code, libelle);
    }
}
