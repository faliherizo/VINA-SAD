package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import java.util.HashSet;
import java.util.List;

/**
 * Ce qu'une personne compose dans le constructeur de rapports (critère 11.3, ADR-0098) : une vue analytique, les
 * colonnes à montrer, des filtres et, au besoin, le compte des lignes par combinaison de ces colonnes.
 *
 * <p>Rien n'y est vérifié contre le catalogue : une définition enregistrée peut survivre à une colonne retirée, et
 * c'est en la rejouant ({@link CatalogueAnalytique#valider}) qu'on l'apprend. Sa forme, elle, est contrainte ici.
 *
 * @param compter vrai pour rendre une ligne par combinaison des colonnes choisies et son nombre de lignes
 */
public record DefinitionDeRapport(String vue, List<String> colonnes, List<Filtre> filtres, boolean compter) {

    public static final int COLONNES_AU_PLUS = 20;
    public static final int FILTRES_AU_PLUS = 10;
    private static final int VALEUR_AU_PLUS = 200;

    /** Un filtre saisi : colonne, comparaison et valeur, encore du texte. */
    public record Filtre(String colonne, OperateurDeFiltre operateur, String valeur) {

        public Filtre {
            if (colonne == null || colonne.isBlank() || operateur == null) {
                throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.filtre-nomme-colonne-comparaison",
                        "Un filtre nomme sa colonne et sa comparaison.");
            }
            if (valeur == null || valeur.isBlank()) {
                throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.filtre-attend-valeur",
                        "Le filtre sur « {{colonne}} » attend une valeur.",
                        ParametreDeRefus.texte("colonne", String.valueOf(colonne)));
            }
            colonne = colonne.strip();
            valeur = valeur.strip();
            if (valeur.length() > VALEUR_AU_PLUS) {
                throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.valeur-filtre-depasse-200-caracteres",
                        "La valeur d'un filtre ne dépasse pas 200 caractères.");
            }
        }
    }

    public DefinitionDeRapport {
        if (vue == null || vue.isBlank()) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.rapport-designe-vue-analytique",
                    "Un rapport désigne une vue analytique.");
        }
        vue = vue.strip();
        colonnes = colonnes == null ? List.of() : colonnes.stream().map(String::strip).toList();
        if (colonnes.isEmpty()) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.choisissez-moins-colonne",
                    "Choisissez au moins une colonne.");
        }
        if (colonnes.size() > COLONNES_AU_PLUS) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.rapport-montre-20-colonnes",
                    "Un rapport montre au plus 20 colonnes.");
        }
        if (new HashSet<>(colonnes).size() != colonnes.size()) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.colonne-choisie-fois",
                    "Une colonne n'est choisie qu'une fois.");
        }
        filtres = filtres == null ? List.of() : List.copyOf(filtres);
        if (filtres.size() > FILTRES_AU_PLUS) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.rapport-porte-10-filtres",
                    "Un rapport porte au plus 10 filtres.");
        }
    }
}
