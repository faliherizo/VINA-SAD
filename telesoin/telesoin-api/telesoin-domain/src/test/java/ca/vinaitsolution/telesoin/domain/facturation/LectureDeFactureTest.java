package ca.vinaitsolution.telesoin.domain.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.facturation.LectureDeFacture.Lecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Lecture d'une facture selon un format décrit (critère 9.1, ADR-0067 et ADR-0110, US-463 CE-01 à CE-08). */
@DisplayName("Lecture d'une facture selon un format décrit")
class LectureDeFactureTest {

    private static final UUID EESAD = UUID.randomUUID();
    private static final String ENTETE_TFP1 = "nam;date;service;quantite;montant\n";

    private static Lecture lire(DescriptionDeFormat format, String texte) {
        return LectureDeFacture.lire(format, new FichierDeFacture(EESAD, texte.getBytes(StandardCharsets.UTF_8)));
    }

    private static Lecture tfp1(String texte) {
        return lire(DescriptionDeFormat.tfp1(), texte);
    }

    private static Map<ChampDeFacture, ColonneDeFacture> positions(int nam, int date, int service, int quantite,
                                                                   int montant) {
        Map<ChampDeFacture, ColonneDeFacture> colonnes = new EnumMap<>(ChampDeFacture.class);
        colonnes.put(ChampDeFacture.NAM, ColonneDeFacture.en(nam));
        colonnes.put(ChampDeFacture.DATE, ColonneDeFacture.en(date));
        colonnes.put(ChampDeFacture.SERVICE, ColonneDeFacture.en(service));
        colonnes.put(ChampDeFacture.QUANTITE, ColonneDeFacture.en(quantite));
        colonnes.put(ChampDeFacture.MONTANT, ColonneDeFacture.en(montant));
        return colonnes;
    }

    private static StructureDuFichier sansEntete(SeparateurDeChamps separateur) {
        return new StructureDuFichier(EncodageDeFacture.UTF_8, separateur, false, false,
                StructureDuFichier.LignesIgnorees.aucune());
    }

    private static EcritureDesValeurs ecriture(String date, SeparateurDecimal decimale, SeparateurDeMilliers milliers,
                                               UniteDeMontant montant, UniteFacturee quantite) {
        return new EcritureDesValeurs(new FormatDeDate(date), decimale, milliers, true, montant, quantite);
    }

    private static DescriptionDeFormat barres(EcritureDesValeurs ecriture) {
        return new DescriptionDeFormat(sansEntete(SeparateurDeChamps.BARRE_VERTICALE), positions(1, 2, 3, 4, 5),
                ecriture, CorrespondanceDesCodes.aucune());
    }

    private static EcritureDesValeurs simple() {
        return ecriture("AAAA-MM-JJ", SeparateurDecimal.POINT, SeparateurDeMilliers.AUCUN, UniteDeMontant.DOLLARS,
                UniteFacturee.CELLE_DU_TARIF);
    }

    @Test
    @DisplayName("CE-01 — TFP1 : en-tête, virgule décimale, NAM normalisé; chaque ligne fautive est dite à son numéro")
    void livre() {
        Lecture lue = tfp1("﻿" + ENTETE_TFP1 + "trel 4853-1216;2027-03-02;AIDE;1,5;52,50\n\n"
                + "TREL48531216;2027-02-30;AIDE;1;35\nTREL48531216;2027-03-02;AIDE;x;35\n"
                + "TREL48531216;2027-03-02;AIDE;1;35.001\nTREL48531216;2027-03-02;AIDE;1\n"
                + "TREL48531216;2027-03-02;AIDE;0;0\nTREL48531216;2027-03-02;AIDE;1,005;0\n");
        assertThat(lue.lues()).singleElement().satisfies(premiere -> {
            assertThat(premiere.numero()).isEqualTo(2);
            assertThat(premiere.ligne().nam()).isEqualTo("TREL48531216");
            assertThat(premiere.ligne().quantite()).isEqualByComparingTo("1.5");
            assertThat(premiere.ligne().montantEnCents()).isEqualTo(5_250);
            assertThat(premiere.ligne().unite()).isEmpty();
            assertThat(premiere.ligne().cle()).isEqualTo("TREL48531216|2027-03-02|AIDE");
        });
        assertThat(lue.erreurs()).containsExactly("Ligne 4 : date illisible (AAAA-MM-JJ attendu).",
                "Ligne 5 : quantité illisible.", "Ligne 6 : montant de plus de 2 décimale(s).",
                "Ligne 7 : 5 champs sont attendus, séparés par « ; ».",
                "Ligne 8 : Une ligne de facture a une quantité positive et un montant non négatif.",
                "Ligne 9 : quantité de plus de 2 décimale(s).");
        assertThat(tfp1("").erreurs()).containsExactly("La ligne d'en-tête manque.");
        assertThat(LectureDeFacture.lire(DescriptionDeFormat.tfp1(), new FichierDeFacture(EESAD, null)).erreurs())
                .hasSize(1);
        assertThat(tfp1("numero;date;service;quantite;montant\n").erreurs())
                .containsExactly("La ligne d'en-tête doit nommer, une fois chacune, les colonnes « nam ».");
        assertThat(tfp1("NAM; date;service;quantite;montant\n").erreurs())
                .containsExactly("La facture ne porte aucune ligne.");
    }

    @Test
    @DisplayName("CE-02 — colonnes par leur nom, dans un autre ordre, avec des colonnes de trop et des guillemets")
    void parNom() {
        DescriptionDeFormat tfp1 = DescriptionDeFormat.tfp1();
        Map<ChampDeFacture, ColonneDeFacture> colonnes = new EnumMap<>(tfp1.colonnes());
        colonnes.put(ChampDeFacture.MONTANT, ColonneDeFacture.nommee("Montant, total"));
        DescriptionDeFormat format = new DescriptionDeFormat(new StructureDuFichier(EncodageDeFacture.UTF_8,
                SeparateurDeChamps.VIRGULE, true, true, StructureDuFichier.LignesIgnorees.aucune()), colonnes, simple(),
                CorrespondanceDesCodes.aucune());
        Lecture lue = lire(format, "\"Montant, total\",Service,Nom,NAM,Date,\"Quantite\"\n"
                + "52.50,AIDE,\"Tremblay, \"\"Lou\"\"\",TREL48531216,2027-03-02,\"1.5\"\n"
                + "52.50,AIDE,\"\"\"\",TREL48531216,2027-03-02,\"\"\n52.50,\"AIDE,X,TREL48531216,2027-03-02,1\n");
        assertThat(lue.lignes()).singleElement().satisfies(ligne -> assertThat(ligne.montantEnCents()).isEqualTo(5_250));
        assertThat(lue.erreurs()).containsExactly("Ligne 3 : quantité illisible.",
                "Ligne 4 : un guillemet ouvert n'est pas refermé.");
        assertThat(DecoupageDeLigne.decouper("\"\"\"a\"\"\";b\"c\"", ';', true)).containsExactly("\"a\"", "bc");
        assertThat(DecoupageDeLigne.decouper("\"a;b", ';', false)).containsExactly("\"a", "b");
        assertThat(lire(format, "Montant,total,NAM,NAM,date,service,quantite\n").erreurs()).containsExactly(
                "La ligne d'en-tête doit nommer, une fois chacune, les colonnes « nam », « Montant, total ».");
        colonnes.put(ChampDeFacture.MONTANT, ColonneDeFacture.en(6));
        assertThat(lire(new DescriptionDeFormat(tfp1.structure(), colonnes, simple(), CorrespondanceDesCodes.aucune()),
                ENTETE_TFP1).erreurs()).containsExactly(
                "La ligne d'en-tête doit nommer, une fois chacune, les colonnes n° 6.");
        colonnes.put(ChampDeFacture.MONTANT, ColonneDeFacture.en(5));
        assertThat(lire(new DescriptionDeFormat(tfp1.structure(), colonnes, simple(), CorrespondanceDesCodes.aucune()),
                ENTETE_TFP1 + "TREL48531216;2027-03-02;AIDE;1;35\n").lignes()).hasSize(1);
    }

    @Test
    @DisplayName("CE-03 — colonnes par position, sans en-tête, lignes à ignorer en tête, en pied et par leur début")
    void parPosition() {
        DescriptionDeFormat format = new DescriptionDeFormat(new StructureDuFichier(EncodageDeFacture.UTF_8,
                SeparateurDeChamps.TABULATION, false, false, new StructureDuFichier.LignesIgnorees(2, 1, "#")),
                positions(5, 4, 3, 2, 1), simple(), CorrespondanceDesCodes.aucune());
        Lecture lue = lire(format, "Facture 12\nEÉSAD\n# note\n35\t1\tAIDE\t2027-03-02\tTREL48531216\tlibre\n"
                + "35\t1\tAIDE\t2027-03-02\nTOTAL\t35\n");
        assertThat(lue.lignes()).singleElement().satisfies(ligne -> assertThat(ligne.rang()).isEqualTo(1));
        assertThat(lue.erreurs()).containsExactly("Ligne 5 : 5 champs sont attendus, séparés par « tabulation ».");
        assertThat(lire(format, "un\n").erreurs()).containsExactly("La facture ne porte aucune ligne.");
    }

    @Test
    @DisplayName("CE-04 — l'encodage décrit est exigé : un octet qui n'en est pas est refusé, jamais remplacé")
    void encodages() {
        String texte = "TREL48531216|2027-03-02|RÉPIT|1|35";
        DescriptionDeFormat latin = new DescriptionDeFormat(new StructureDuFichier(EncodageDeFacture.WINDOWS_1252,
                SeparateurDeChamps.BARRE_VERTICALE, false, false, StructureDuFichier.LignesIgnorees.aucune()),
                positions(1, 2, 3, 4, 5), simple(), CorrespondanceDesCodes.aucune());
        byte[] octets = texte.getBytes(Charset.forName("windows-1252"));
        assertThat(LectureDeFacture.lire(latin, new FichierDeFacture(EESAD, octets)).lignes().getFirst()
                .codeDeService()).isEqualTo("RÉPIT");
        assertThat(LectureDeFacture.lire(barres(simple()), new FichierDeFacture(EESAD, octets)).erreurs())
                .containsExactly("Le fichier n'est pas encodé en UTF-8.");
        assertThat(EncodageDeFacture.ISO_8859_1.decoder(new byte[] {(byte) 0xE9})).contains("é");
    }

    @Test
    @DisplayName("CE-05 — dates AAAA, AA, séparées ou non; une date impossible est refusée")
    void dates() {
        Map.of("JJ/MM/AAAA", "02/03/2027", "AAAAMMJJ", "20270302", "JJ-MM-AA", "02-03-27", "MM.JJ.AAAA", "03.02.2027",
                "aammjj", "270302").forEach((motif, texte) -> assertThat(new FormatDeDate(motif).lire(texte))
                .as(motif).contains(LocalDate.of(2027, 3, 2)));
        assertThat(new FormatDeDate("JJ/MM/AAAA").lire("30/02/2027")).isEmpty();
        assertThat(new FormatDeDate("JJ/MM/AAAA").lire("2/3/2027")).isEmpty();
        assertThat(new FormatDeDate("JJ/MM/AAAA").lire("02-03-2027")).isEmpty();
        for (String refuse : List.of("", "dd/MM/yyyy", "JJ/JJ/AAAA", "AAAA", "AAAA'x'MMJJ")) {
            assertThatThrownBy(() -> new FormatDeDate(refuse)).isInstanceOf(RegleMetierViolee.class);
        }
        assertThatThrownBy(() -> new FormatDeDate(null)).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("CE-06 — milliers, dollar, cents, minutes, quarts d'heure et codes d'unité se convertissent")
    void nombres() {
        EcritureDesValeurs quebec = ecriture("AAAA-MM-JJ", SeparateurDecimal.VIRGULE, SeparateurDeMilliers.ESPACE,
                UniteDeMontant.DOLLARS, UniteFacturee.QUART_D_HEURE);
        assertThat(lire(barres(quebec), "TREL48531216|2027-03-02|AIDE|6|1 234,56 $").lignes()).singleElement()
                .satisfies(ligne -> {
                    assertThat(ligne.quantite()).isEqualByComparingTo("1.5");
                    assertThat(ligne.montantEnCents()).isEqualTo(123_456);
                    assertThat(ligne.unite()).contains(UniteDeTarif.HEURE);
                });
        EcritureDesValeurs cents = ecriture("AAAA-MM-JJ", SeparateurDecimal.POINT, SeparateurDeMilliers.VIRGULE,
                UniteDeMontant.CENTS, UniteFacturee.MINUTE);
        Lecture lue = lire(barres(cents), "TREL48531216|2027-03-02|AIDE|80|$4,667\nTREL48531216|2027-03-02|AIDE|80|46.67");
        assertThat(lue.lignes().getFirst().quantite()).isEqualByComparingTo("1.333333");
        assertThat(lue.lignes().getFirst().montantEnCents()).isEqualTo(4_667);
        assertThat(lue.erreurs()).containsExactly("Ligne 2 : montant de plus de 0 décimale(s).");

        Map<ChampDeFacture, ColonneDeFacture> colonnes = positions(1, 2, 3, 4, 5);
        colonnes.put(ChampDeFacture.UNITE, ColonneDeFacture.en(6));
        DescriptionDeFormat parCode = new DescriptionDeFormat(sansEntete(SeparateurDeChamps.BARRE_VERTICALE), colonnes,
                simple(), new CorrespondanceDesCodes(Map.of("V", UniteFacturee.VISITE), null, null));
        Lecture unites = lire(parCode, "TREL48531216|2027-03-02|AIDE|1|35|V\nTREL48531216|2027-03-02|AIDE|1|35|H");
        assertThat(unites.lignes().getFirst().unite()).contains(UniteDeTarif.VISITE);
        assertThat(unites.erreurs()).containsExactly("Ligne 2 : unité inconnue de la table de correspondance.");
    }

    @Test
    @DisplayName("CE-06 — un nombre mal écrit n'est jamais deviné")
    void nombresRefuses() {
        EcritureDesValeurs point = ecriture("AAAA-MM-JJ", SeparateurDecimal.POINT, SeparateurDeMilliers.APOSTROPHE,
                UniteDeMontant.DOLLARS, UniteFacturee.CELLE_DU_TARIF);
        for (String refuse : List.of("", "1,5", "1.5.2", ".5", "5.", "-1", "1E999999", "'1", "1.5'0", "1234567890123",
                "1'''''''''''''''''''''''''2", "١")) {
            assertThat(NombreFacture.lire(refuse, point)).as(refuse).isEmpty();
        }
        assertThat(NombreFacture.lire("1'000.50", point)).hasValueSatisfying(nombre ->
                assertThat(nombre).isEqualByComparingTo("1000.5"));
        assertThat(NombreFacture.lire("7", point)).isPresent();
        assertThat(NombreFacture.lire("1 $", DescriptionDeFormat.tfp1().ecriture())).isEmpty();
        assertThat(SeparateurDecimal.POINT_OU_VIRGULE.admet('.')).isTrue();
        assertThat(SeparateurDecimal.POINT_OU_VIRGULE.admet(',')).isTrue();
        assertThat(SeparateurDecimal.VIRGULE.admet('.')).isFalse();
        assertThat(SeparateurDecimal.POINT_OU_VIRGULE.admet('x')).isFalse();
    }

    @Test
    @DisplayName("CE-07 — un code de service se traduit; un code de prestataire d'un autre fait refuser la ligne")
    void codes() {
        Map<ChampDeFacture, ColonneDeFacture> colonnes = positions(1, 2, 3, 4, 5);
        colonnes.put(ChampDeFacture.PRESTATAIRE, ColonneDeFacture.en(6));
        DescriptionDeFormat format = new DescriptionDeFormat(sansEntete(SeparateurDeChamps.BARRE_VERTICALE), colonnes,
                simple(), new CorrespondanceDesCodes(Map.of(), Map.of("A1", "AIDE"),
                Map.of("E-77", EESAD, "E-78", UUID.randomUUID())));
        Lecture lue = lire(format, "TREL48531216|2027-03-02|A1|1|35|E-77\nTREL48531216|2027-03-02|REPAS|1|9|E-77\n"
                + "TREL48531216|2027-03-02|A1|1|35|E-78\nTREL48531216|2027-03-02|A1|1|35|?\n");
        assertThat(lue.lignes()).extracting(LigneDeFacture::codeDeService).containsExactly("AIDE", "REPAS");
        assertThat(lue.erreurs()).containsExactly(
                "Ligne 3 : la ligne nomme un autre prestataire que celui de la facture.",
                "Ligne 4 : la ligne nomme un autre prestataire que celui de la facture.");
    }

    @Test
    @DisplayName("CE-08 — un fichier hostile est refusé, et ce qu'il porte n'est pas recopié au message")
    void hostile() {
        Lecture lue = tfp1(ENTETE_TFP1 + "TREL48531216;2027-03-02;=CMD();1;35\n+TREL;2027-03-02;AIDE;1;35\n"
                + "TREL48531216;2027-03-02;A\u0000;1;35\nTREL48531216;2027-03-02;<b>;1;35\n"
                + "TREL48531216;2027-03-02;AIDE;1E999999;35\n" + "x".repeat(4_001) + "\n"
                + ";".repeat(200) + "\n");
        assertThat(lue.lignes()).isEmpty();
        assertThat(lue.erreurs()).hasSize(7).noneMatch(erreur -> erreur.contains("CMD") || erreur.contains("<b>"))
                .contains("Ligne 7 : la ligne dépasse 4 000 caractères.",
                        "Ligne 8 : la ligne porte plus de 200 champs.");
        assertThat(LectureDeFacture.lire(DescriptionDeFormat.tfp1(), new FichierDeFacture(EESAD,
                new byte[FichierDeFacture.TAILLE_MAXIMALE + 1])).erreurs()).containsExactly("Le fichier dépasse 2 Mio.");
        String ligne = "TREL48531216|2027-03-02|AIDE|1|35\n";
        assertThat(lire(barres(simple()), ligne.repeat(10_001)).erreurs())
                .containsExactly("Une facture tient au plus 10 000 lignes.");
        assertThat(lire(barres(simple()), ligne.repeat(10_002)).erreurs())
                .containsExactly("Une facture tient au plus 10 000 lignes.");
        assertThat(lire(barres(simple()), ligne.repeat(10_000)).lignes()).hasSize(10_000);
        String fautives = IntStream.range(0, 150).mapToObj(rang -> "x").collect(Collectors.joining("\n"));
        assertThat(lire(barres(simple()), fautives).erreurs()).hasSize(101).last()
                .isEqualTo("La lecture s'arrête après 100 lignes fautives.");
    }

    @Test
    @DisplayName("un fichier se désigne par son empreinte, sans être conservé")
    void empreinte() {
        FichierDeFacture vide = new FichierDeFacture(EESAD, null);
        assertThat(vide.empreinte()).isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
        assertThatThrownBy(() -> vide.condenser("inconnu")).isInstanceOf(IllegalStateException.class);
    }
}
