package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Comment l'établissement lit un fichier exporté du RSIPA (addenda 1, Q13; ADR-0177) : encodage, séparateur, écriture
 * des jours, système source de l'identifiant, et la colonne de chaque renseignement, nommée par son en-tête.
 *
 * <p>Le format réel de l'export du RSIPA n'est pas public : le {@linkplain #gabaritDHypothese() gabarit d'hypothèse}
 * livré (version 0) reste à confirmer avec l'organisme. L'établissement décrit le format réel sans livraison, en une
 * version nouvelle; une version ne se modifie pas, et la plus récente l'emporte.
 *
 * @param version     0 pour le gabarit d'hypothèse, puis 1, 2…
 * @param structure   le découpage du fichier
 * @param colonnes    l'en-tête de la colonne de chaque renseignement lu
 * @param declaration qui a décrit cette version, quand et pourquoi; absente du seul gabarit
 */
public record FormatDImportRsipa(int version, Structure structure, Map<ChampRsipa, String> colonnes,
                                 Optional<Declaration> declaration) {

    static final int NOM_DE_COLONNE_MAXIMAL = 60;
    static final int MOTIF_MAXIMAL = 500;
    private static final Pattern SYSTEME_SOURCE = Pattern.compile("[A-Z0-9_-]{1,32}");

    /**
     * Le découpage du fichier.
     *
     * @param systemeSource le code du système qui a attribué l'identifiant source (référentiel {@code systeme-source},
     *                      code ou code externe)
     */
    public record Structure(EncodageRsipa encodage, SeparateurRsipa separateur, EcritureDesDatesRsipa dates,
                            String systemeSource) {

        public Structure {
            if (encodage == null || separateur == null || dates == null) {
                throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-structure-complete",
                        "Un format du RSIPA dit l'encodage, le séparateur et l'écriture des jours du fichier.");
            }
            systemeSource = systemeSource == null ? "" : systemeSource.strip().toUpperCase(Locale.ROOT);
            if (!SYSTEME_SOURCE.matcher(systemeSource).matches()) {
                throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-systeme-source",
                        "Le système source s'écrit en 32 lettres, chiffres ou traits au plus.");
            }
        }
    }

    /** Qui a décrit la version, quand, et pourquoi. */
    public record Declaration(String motif, String par, Instant le) {

        public Declaration {
            motif = motif == null ? "" : motif.strip();
            if (motif.isEmpty() || motif.length() > MOTIF_MAXIMAL) {
                throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-motif",
                        "Une version du format dit son motif, en 500 caractères au plus.");
            }
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-declaration",
                        "Une version du format nomme qui l'a décrite, et quand.");
            }
        }
    }

    public FormatDImportRsipa {
        declaration = declaration == null ? Optional.empty() : declaration;
        if (version < 0 || structure == null || (version == 0) == declaration.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-version-declaree",
                    "Une version du format est numérotée et déclarée; seul le gabarit d'hypothèse, version 0, ne l'est pas.");
        }
        colonnes = colonnes(colonnes);
    }

    /**
     * Le gabarit d'hypothèse livré : un export du RSIPA en UTF-8, séparé par des points-virgules, aux jours écrits
     * AAAA-MM-JJ, l'identifiant source attribué par le système {@code RSIPA}. ⛔ À confirmer avec l'organisme sur un
     * export réel du RSIPA.
     */
    public static FormatDImportRsipa gabaritDHypothese() {
        Map<ChampRsipa, String> colonnes = new EnumMap<>(ChampRsipa.class);
        colonnes.put(ChampRsipa.NAM, "NAM");
        colonnes.put(ChampRsipa.IDENTIFIANT_SOURCE, "NO_USAGER_RSIPA");
        colonnes.put(ChampRsipa.NOM, "NOM");
        colonnes.put(ChampRsipa.DATE_EVALUATION, "DATE_EVALUATION");
        colonnes.put(ChampRsipa.PROFIL_ISO_SMAF, "PROFIL_ISO_SMAF");
        colonnes.put(ChampRsipa.SCORE_SMAF, "SCORE_SMAF");
        colonnes.put(ChampRsipa.TYPE_EVALUATION, "TYPE_EVALUATION");
        colonnes.put(ChampRsipa.NUMERO_EVALUATION, "NO_EVALUATION");
        colonnes.put(ChampRsipa.SOMMAIRE_OEMC, "SOMMAIRE_OEMC");
        return new FormatDImportRsipa(0, new Structure(EncodageRsipa.UTF_8, SeparateurRsipa.POINT_VIRGULE,
                EcritureDesDatesRsipa.AAAA_MM_JJ, "RSIPA"), colonnes, Optional.empty());
    }

    /** Le format qui lit les fichiers : la plus récente des versions déclarées, à défaut le gabarit d'hypothèse. */
    public static FormatDImportRsipa enVigueur(List<FormatDImportRsipa> declarees) {
        return declarees.isEmpty() ? gabaritDHypothese() : declarees.getLast();
    }

    /** Le numéro de la prochaine version déclarée : un de plus que celle en vigueur. */
    public static int prochaineVersion(List<FormatDImportRsipa> declarees) {
        return enVigueur(declarees).version() + 1;
    }

    /** Vrai pour le gabarit livré, que l'établissement n'a pas encore remplacé. */
    public boolean estLeGabarit() {
        return version == 0;
    }

    private static Map<ChampRsipa, String> colonnes(Map<ChampRsipa, String> saisies) {
        Map<ChampRsipa, String> propres = new EnumMap<>(ChampRsipa.class);
        Set<String> vues = new HashSet<>();
        (saisies == null ? Map.<ChampRsipa, String>of() : saisies).forEach((champ, nom) -> {
            String propre = nomDeColonne(nom);
            if (!propre.isEmpty()) {
                exigerDistincte(vues, propre);
                propres.put(champ, propre);
            }
        });
        for (ChampRsipa champ : ChampRsipa.values()) {
            if (champ.estObligatoire() && !propres.containsKey(champ)) {
                throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-colonne-obligatoire",
                        "Le format nomme la colonne de « {{champ}} ».", ParametreDeRefus.texte("champ", champ.name()));
            }
        }
        if (!propres.containsKey(ChampRsipa.NAM) && !propres.containsKey(ChampRsipa.IDENTIFIANT_SOURCE)) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-identifiant-fiable",
                    "Le format nomme la colonne du NAM ou celle de l'identifiant source : un usager ne s'apparie jamais par son nom.");
        }
        // Dans l'ordre des renseignements, pour que l'écran et l'export les montrent toujours de même.
        return Collections.unmodifiableMap(propres);
    }

    private static String nomDeColonne(String nom) {
        String propre = nom == null ? "" : nom.strip();
        if (propre.length() > NOM_DE_COLONNE_MAXIMAL || TexteRsipa.aUnControle(propre)
                || TexteRsipa.commenceParUneFormule(propre)) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-nom-de-colonne",
                    "Un nom de colonne tient en 60 caractères, sur une ligne, et ne commence pas par =, +, - ou @.");
        }
        return propre;
    }

    private static void exigerDistincte(Set<String> vues, String nom) {
        if (!vues.add(nom.toLowerCase(Locale.ROOT))) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-colonnes-distinctes",
                    "Deux renseignements ne se lisent pas de la même colonne.");
        }
    }
}
