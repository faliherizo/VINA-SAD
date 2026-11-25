package ca.vinaitsolution.telesoin.domain.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Ce qu'une description de format refuse (critère 9.1, ADR-0110, US-463 CE-09). */
@DisplayName("Description d'un format de facture")
class DescriptionDeFormatTest {

    private static final DescriptionDeFormat TFP1 = DescriptionDeFormat.tfp1();

    private static void refuse(String extrait, ThrowingCallable geste) {
        assertThatThrownBy(geste).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    private static DescriptionDeFormat avec(Map<ChampDeFacture, ColonneDeFacture> colonnes) {
        return new DescriptionDeFormat(TFP1.structure(), colonnes, TFP1.ecriture(), TFP1.codes());
    }

    private static Map<ChampDeFacture, ColonneDeFacture> colonnes() {
        return new EnumMap<>(TFP1.colonnes());
    }

    @Test
    @DisplayName("chaque partie est exigée, et chaque champ obligatoire a sa colonne")
    void parties() {
        refuse("structure", () -> new DescriptionDeFormat(null, TFP1.colonnes(), TFP1.ecriture(), TFP1.codes()));
        refuse("structure", () -> new DescriptionDeFormat(TFP1.structure(), null, TFP1.ecriture(), TFP1.codes()));
        refuse("structure", () -> new DescriptionDeFormat(TFP1.structure(), TFP1.colonnes(), null, TFP1.codes()));
        refuse("structure", () -> new DescriptionDeFormat(TFP1.structure(), TFP1.colonnes(), TFP1.ecriture(), null));
        refuse("NAM, DATE, SERVICE, QUANTITE, MONTANT", () -> avec(Map.of()));
        assertThat(Arrays.stream(ChampDeFacture.values()).filter(ChampDeFacture::obligatoire)).hasSize(5);
    }

    @Test
    @DisplayName("sans en-tête, par position; deux champs jamais dans la même colonne")
    void colonnesCoherentes() {
        StructureDuFichier sansEntete = new StructureDuFichier(EncodageDeFacture.UTF_8, SeparateurDeChamps.VIRGULE,
                false, false, StructureDuFichier.LignesIgnorees.aucune());
        refuse("position", () -> new DescriptionDeFormat(sansEntete, TFP1.colonnes(), TFP1.ecriture(), TFP1.codes()));
        Map<ChampDeFacture, ColonneDeFacture> doubles = colonnes();
        doubles.put(ChampDeFacture.MONTANT, ColonneDeFacture.nommee(" N AM"));
        refuse("même colonne", () -> avec(doubles));
        Map<ChampDeFacture, ColonneDeFacture> memePlace = colonnes();
        memePlace.put(ChampDeFacture.MONTANT, ColonneDeFacture.en(2));
        memePlace.put(ChampDeFacture.DATE, ColonneDeFacture.en(2));
        refuse("même colonne", () -> avec(memePlace));
        refuse("l'un ou l'autre", () -> new ColonneDeFacture(null, null));
        refuse("l'un ou l'autre", () -> new ColonneDeFacture("a", 1));
        refuse("l'un ou l'autre", () -> new ColonneDeFacture(" ", null));
        refuse("de 1 à 100", () -> ColonneDeFacture.en(0));
        refuse("de 1 à 100", () -> ColonneDeFacture.en(101));
    }

    @Test
    @DisplayName("la colonne de l'unité ou du prestataire va avec sa table de correspondance")
    void tables() {
        Map<ChampDeFacture, ColonneDeFacture> unite = colonnes();
        unite.put(ChampDeFacture.UNITE, ColonneDeFacture.nommee("unite"));
        refuse("unités vont ensemble", () -> avec(unite));
        Map<ChampDeFacture, ColonneDeFacture> prestataire = colonnes();
        prestataire.put(ChampDeFacture.PRESTATAIRE, ColonneDeFacture.nommee("prestataire"));
        refuse("prestataires vont ensemble", () -> avec(prestataire));
        refuse("unités vont ensemble", () -> new DescriptionDeFormat(TFP1.structure(), TFP1.colonnes(),
                TFP1.ecriture(), new CorrespondanceDesCodes(Map.of("H", UniteFacturee.HEURE), null, null)));
    }

    @Test
    @DisplayName("un texte de description est court, sur une ligne, et ne commence pas une formule de tableur")
    void textes() {
        for (String formule : new String[] {"=A1", "+1", "-1", "@x"}) {
            refuse("ne commence pas", () -> ColonneDeFacture.nommee(formule));
        }
        refuse("ne commence pas", () -> ColonneDeFacture.nommee("a\u0007b"));
        refuse("1 à 60", () -> ColonneDeFacture.nommee("x".repeat(61)));
        refuse("1 à 60", () -> new CorrespondanceDesCodes(null, Map.of(" ", "AIDE"), null));
        refuse("1 à 5", () -> TexteDeFormat.exiger(null, 5, "Un texte"));
        assertThat(TexteDeFormat.debuteUneFormule("")).isFalse();
    }

    @Test
    @DisplayName("une table de correspondance est bornée, complète et sans ambiguïté")
    void correspondances() {
        Map<String, String> trop = IntStream.rangeClosed(0, 500).boxed()
                .collect(Collectors.toMap(rang -> "C" + rang, Function.<Integer>identity().andThen(String::valueOf)));
        refuse("500", () -> new CorrespondanceDesCodes(null, trop, null));
        Map<String, UUID> incomplete = new HashMap<>();
        incomplete.put("E", null);
        refuse("sa correspondance", () -> new CorrespondanceDesCodes(null, null, incomplete));
        refuse("qu'une fois", () -> new CorrespondanceDesCodes(null, Map.of("A1", "AIDE", " A1", "REPAS"), null));
        assertThat(CorrespondanceDesCodes.aucune().services()).isEmpty();
    }

    @Test
    @DisplayName("la structure et l'écriture des valeurs sont complètes, bornées et sans ambiguïté")
    void structureEtValeurs() {
        StructureDuFichier.LignesIgnorees aucune = StructureDuFichier.LignesIgnorees.aucune();
        refuse("encodage", () -> new StructureDuFichier(null, SeparateurDeChamps.VIRGULE, false, true, aucune));
        refuse("encodage", () -> new StructureDuFichier(EncodageDeFacture.UTF_8, null, false, true, aucune));
        refuse("encodage", () -> new StructureDuFichier(EncodageDeFacture.UTF_8, SeparateurDeChamps.VIRGULE, false,
                true, null));
        int[][] bornes = {{-1, 0}, {0, -1}, {51, 0}, {0, 51}};
        for (int[] borne : bornes) {
            refuse("De 0 à 50", () -> new StructureDuFichier.LignesIgnorees(borne[0], borne[1], null));
        }
        refuse("20 caractères", () -> new StructureDuFichier.LignesIgnorees(0, 0, "x".repeat(21)));
        refuse("20 caractères", () -> new StructureDuFichier.LignesIgnorees(0, 0, "a\tb"));
        assertThat(new StructureDuFichier.LignesIgnorees(50, 50, "#").ignore("a # b")).isFalse();
        assertThat(new StructureDuFichier.LignesIgnorees(0, 0, null).prefixe()).isEmpty();

        FormatDeDate date = new FormatDeDate("AAAA-MM-JJ");
        SeparateurDecimal point = SeparateurDecimal.POINT;
        SeparateurDeMilliers rien = SeparateurDeMilliers.AUCUN;
        UniteDeMontant dollars = UniteDeMontant.DOLLARS;
        UniteFacturee heure = UniteFacturee.HEURE;
        refuse("écriture", () -> new EcritureDesValeurs(null, point, rien, false, dollars, heure));
        refuse("écriture", () -> new EcritureDesValeurs(date, null, rien, false, dollars, heure));
        refuse("écriture", () -> new EcritureDesValeurs(date, point, null, false, dollars, heure));
        refuse("écriture", () -> new EcritureDesValeurs(date, point, rien, false, null, heure));
        refuse("écriture", () -> new EcritureDesValeurs(date, point, rien, false, dollars, null));
        refuse("milliers et les décimales", () -> new EcritureDesValeurs(date, point, SeparateurDeMilliers.POINT, false,
                dollars, heure));
        assertThat(SeparateurDeMilliers.POINT.seConfondAvec(SeparateurDecimal.VIRGULE)).isFalse();
        assertThat(SeparateurDeMilliers.ESPACE.seConfondAvec(point)).isFalse();
    }
}
