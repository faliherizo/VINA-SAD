package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * La description d'un format d'import des factures (critère 9.1, ADR-0110) : la structure du fichier, la colonne de
 * chaque champ, l'écriture des valeurs et la correspondance des codes. Elle suffit à lire un fichier : changer de
 * format ne demande aucun développement.
 */
public record DescriptionDeFormat(StructureDuFichier structure, Map<ChampDeFacture, ColonneDeFacture> colonnes,
                                  EcritureDesValeurs ecriture, CorrespondanceDesCodes codes) {

    public DescriptionDeFormat {
        if (structure == null || colonnes == null || ecriture == null || codes == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.format-dit-structure-fichier-ses-colonnes-ses",
                    "Un format dit la structure du fichier, ses colonnes, ses valeurs et ses codes.");
        }
        colonnes = colonnes.isEmpty() ? Map.of() : Collections.unmodifiableMap(new EnumMap<>(colonnes));
        exigerLesColonnes(structure, colonnes);
        exigerLesTables(colonnes, codes);
    }

    /** Le format livré par défaut : TFP1 (ADR-0067). */
    public static DescriptionDeFormat tfp1() {
        Map<ChampDeFacture, ColonneDeFacture> colonnes = new EnumMap<>(ChampDeFacture.class);
        colonnes.put(ChampDeFacture.NAM, ColonneDeFacture.nommee("nam"));
        colonnes.put(ChampDeFacture.DATE, ColonneDeFacture.nommee("date"));
        colonnes.put(ChampDeFacture.SERVICE, ColonneDeFacture.nommee("service"));
        colonnes.put(ChampDeFacture.QUANTITE, ColonneDeFacture.nommee("quantite"));
        colonnes.put(ChampDeFacture.MONTANT, ColonneDeFacture.nommee("montant"));
        return new DescriptionDeFormat(new StructureDuFichier(EncodageDeFacture.UTF_8,
                SeparateurDeChamps.POINT_VIRGULE, false, true, StructureDuFichier.LignesIgnorees.aucune()), colonnes,
                new EcritureDesValeurs(new FormatDeDate("AAAA-MM-JJ"), SeparateurDecimal.POINT_OU_VIRGULE,
                        SeparateurDeMilliers.AUCUN, false, UniteDeMontant.DOLLARS, UniteFacturee.CELLE_DU_TARIF),
                CorrespondanceDesCodes.aucune());
    }

    private static void exigerLesColonnes(StructureDuFichier structure, Map<ChampDeFacture, ColonneDeFacture> colonnes) {
        List<String> absents = Arrays.stream(ChampDeFacture.values()).filter(ChampDeFacture::obligatoire)
                .filter(champ -> !colonnes.containsKey(champ)).map(Enum::name).toList();
        if (!absents.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.facturation.champs-sans-colonne",
                    "Ces champs n'ont pas de colonne : {{champs}}.", ParametreDeRefus.texte("champs", String.join(", ", absents)));
        }
        if (!structure.entete() && colonnes.values().stream().anyMatch(ColonneDeFacture::parNom)) {
            throw new RegleMetierViolee("refus.domaine.facturation.sans-ligne-tete-chaque-colonne-designe-sa",
                    "Sans ligne d'en-tête, chaque colonne se désigne par sa position.");
        }
        long distinctes = colonnes.values().stream().map(colonne -> colonne.parNom()
                ? ColonneDeFacture.normaliser(colonne.nom()) : "#" + colonne.position()).distinct().count();
        if (distinctes < colonnes.size()) {
            throw new RegleMetierViolee("refus.domaine.facturation.deux-champs-lisent-meme-colonne",
                    "Deux champs ne se lisent pas dans la même colonne.");
        }
    }

    private static void exigerLesTables(Map<ChampDeFacture, ColonneDeFacture> colonnes, CorrespondanceDesCodes codes) {
        if (colonnes.containsKey(ChampDeFacture.UNITE) == codes.unites().isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.facturation.colonne-unite-correspondance-unites-vont",
                    "La colonne de l'unité et la correspondance des unités vont ensemble.");
        }
        if (colonnes.containsKey(ChampDeFacture.PRESTATAIRE) == codes.prestataires().isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.facturation.colonne-prestataire-correspondance-prestataires",
                    "La colonne du prestataire et la correspondance des prestataires vont ensemble.");
        }
    }
}
