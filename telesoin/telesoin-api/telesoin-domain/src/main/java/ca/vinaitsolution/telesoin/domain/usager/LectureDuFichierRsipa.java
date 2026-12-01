package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * La lecture d'un fichier exporté du RSIPA selon le format de l'établissement (addenda 1, Q13; critères 4.4 et 3.2;
 * ADR-0177). Fonction pure : des octets et un format entrent, une ligne lue ou rejetée sort pour chaque ligne du
 * fichier; rien n'est écrit, rien n'est deviné.
 *
 * <p>Le fichier entier est refusé quand il ne peut pas être lu tel que le format le décrit — encodage étranger,
 * en-tête sans les colonnes nommées, plus de {@value #LIGNES_MAXIMUM} lignes. Une ligne fautive, elle, est rejetée
 * seule, avec son numéro et son motif, sans que ce qu'elle porte soit recopié.
 */
public final class LectureDuFichierRsipa {

    public static final int LIGNES_MAXIMUM = 5_000;

    private LectureDuFichierRsipa() {
    }

    /**
     * @param aujourdHui le jour de l'établissement : une évaluation datée après lui est rejetée
     */
    public static List<LigneRsipa> lire(FichierRsipa fichier, FormatDImportRsipa format, LocalDate aujourdHui) {
        FormatDImportRsipa.Structure structure = format.structure();
        List<String> lignes = structure.encodage().decoder(fichier.octets()).orElseThrow(() -> new RegleMetierViolee(
                "refus.domaine.usager.rsipa-encodage-etranger",
                "Le fichier n'est pas encodé en {{encodage}}, comme le format le dit.",
                ParametreDeRefus.texte("encodage", structure.encodage().name()))).lines().toList();
        int entete = entete(lignes);
        char separateur = structure.separateur().signe();
        LectureDUneLigneRsipa lecteur = new LectureDUneLigneRsipa(rangs(lignes.get(entete), separateur, format),
                structure, aujourdHui);
        List<LigneRsipa> lues = new ArrayList<>();
        for (int rang = entete + 1; rang < lignes.size(); rang++) {
            if (!lignes.get(rang).isBlank()) {
                exigerLaTaille(lues.size());
                lues.add(lecteur.lire(rang + 1, lignes.get(rang)));
            }
        }
        if (lues.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-aucune-evaluation",
                    "Le fichier ne porte aucune évaluation après son en-tête.");
        }
        return List.copyOf(lues);
    }

    private static int entete(List<String> lignes) {
        for (int rang = 0; rang < lignes.size(); rang++) {
            if (!lignes.get(rang).isBlank()) {
                return rang;
            }
        }
        throw new RegleMetierViolee("refus.domaine.usager.rsipa-fichier-vide", "Le fichier est vide.");
    }

    private static void exigerLaTaille(int dejaLues) {
        if (dejaLues >= LIGNES_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-trop-de-lignes",
                    "Le fichier porte plus de {{maximum}} évaluations : scindez l'export du RSIPA.",
                    ParametreDeRefus.nombre("maximum", LIGNES_MAXIMUM));
        }
    }

    /** Le rang de la colonne de chaque renseignement que le format nomme, retrouvé par son en-tête. */
    private static Map<ChampRsipa, Integer> rangs(String entete, char separateur, FormatDImportRsipa format) {
        List<String> cellules = DecoupageRsipa.decouper(entete, separateur).orElseThrow(() -> new RegleMetierViolee(
                "refus.domaine.usager.rsipa-entete-illisible", "L'en-tête du fichier ne se découpe pas en colonnes."));
        Map<String, Integer> parNom = new HashMap<>();
        for (int rang = cellules.size() - 1; rang >= 0; rang--) {
            parNom.put(cle(cellules.get(rang)), rang);
        }
        Map<ChampRsipa, Integer> rangs = new EnumMap<>(ChampRsipa.class);
        format.colonnes().forEach((champ, nom) -> {
            Integer rang = parNom.get(cle(nom));
            if (rang != null) {
                rangs.put(champ, rang);
            }
        });
        exigerLesColonnes(format, rangs);
        return rangs;
    }

    private static void exigerLesColonnes(FormatDImportRsipa format, Map<ChampRsipa, Integer> rangs) {
        String absentes = format.colonnes().entrySet().stream().filter(colonne -> !rangs.containsKey(colonne.getKey()))
                .map(Map.Entry::getValue).collect(Collectors.joining(", "));
        if (!absentes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-colonnes-absentes",
                    "L'en-tête du fichier n'a pas les colonnes que le format nomme : {{colonnes}}.",
                    ParametreDeRefus.texte("colonnes", absentes));
        }
    }

    /** Un en-tête se compare sans ses blancs ni sa casse : « Profil_ISO_SMAF » vaut « PROFIL_ISO_SMAF ». */
    private static String cle(String nom) {
        return nom.strip().toLowerCase(Locale.ROOT);
    }
}
