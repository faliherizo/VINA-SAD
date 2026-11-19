package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Devis 20.3, 21.2, 21.4 (ADR-0027) — un moteur d'IA déclare qui le fournit et où il traite; hors du
 * Canada il n'est jamais sollicité; un modèle exige une autorisation en vigueur; chaque établissement
 * retient le sien, daté et motivé, sans rétroactivité.
 */
@DisplayName("Moteurs d'IA : lieu de traitement, verrou de souveraineté, choix de l'établissement (Devis 20.3)")
class MoteurDIaTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final LocalDate JOUR = LocalDate.parse("2027-03-16");
    private static final LieuDeTraitement QUEBEC = new LieuDeTraitement("CA", "Québec");
    private static final TraceDeSaisie SAISIE = new TraceDeSaisie("admin", Instant.parse("2027-03-16T15:00:00Z"));

    private static MoteurDIa moteur(LieuDeTraitement lieu, boolean fondeSurUnModele) {
        return new MoteurDIa("interpretation-essai", "Modèle d'essai", "Fournisseur d'essai", lieu, fondeSurUnModele,
                true);
    }

    private static RegistreDesAutorisationsIa autorise() {
        return new RegistreDesAutorisationsIa(GIM,
                List.of(AutorisationIaTest.autorisation(AutorisationIaTest.JANVIER, null, null)));
    }

    @Nested
    @DisplayName("lieu de traitement")
    class Lieu {

        @Test
        @DisplayName("le pays est un code ISO à deux lettres, normalisé; la région est exigée et bornée")
        void declaration() {
            LieuDeTraitement lieu = new LieuDeTraitement(" ca ", "  Québec  ");
            assertThat(lieu.pays()).isEqualTo("CA");
            assertThat(lieu.region()).isEqualTo("Québec");
            assertThat(lieu.estAuCanada()).isTrue();
            assertThat(new LieuDeTraitement("US", "Virginie").estAuCanada()).isFalse();

            assertThatThrownBy(() -> new LieuDeTraitement(null, "Québec"))
                    .isInstanceOf(MoteurIaInvalide.class).hasMessageContaining("« CA » pour le Canada");
            assertThatThrownBy(() -> new LieuDeTraitement("CAN", "Québec")).isInstanceOf(MoteurIaInvalide.class);
            assertThatThrownBy(() -> new LieuDeTraitement("C1", "Québec")).isInstanceOf(MoteurIaInvalide.class);
            assertThatThrownBy(() -> new LieuDeTraitement("CA", null)).hasMessageContaining("sa région");
            assertThatThrownBy(() -> new LieuDeTraitement("CA", "  ")).hasMessageContaining("sa région");
            assertThatThrownBy(() -> new LieuDeTraitement("CA", "x".repeat(121))).hasMessageContaining("120");
            assertThat(new LieuDeTraitement("CA", "x".repeat(120)).region()).hasSize(120);
        }

        @Test
        @DisplayName("un moteur intégré traite dans l'hébergement de la plateforme")
        void dansLaPlateforme() {
            assertThat(LieuDeTraitement.dansLaPlateforme())
                    .isEqualTo(new LieuDeTraitement("CA", LieuDeTraitement.REGION_DE_LA_PLATEFORME));
        }
    }

    @Nested
    @DisplayName("déclaration du moteur")
    class Declaration {

        @Test
        @DisplayName("clé en minuscules, signature et fournisseur exigés et bornés, lieu exigé")
        void validee() {
            MoteurDIa moteur = new MoteurDIa("assistant-ouvert-2", " Modèle m ", " Fournisseur ", QUEBEC, true, false);
            assertThat(moteur.signature()).isEqualTo("Modèle m");
            assertThat(moteur.fournisseur()).isEqualTo("Fournisseur");
            assertThat(moteur.estSoumisALAutorisation()).isTrue();
            assertThat(new MoteurDIa("a", "s", "f", QUEBEC, false, true).estSoumisALAutorisation())
                    .as("des règles, même hors du parc, ne sont pas de l'IA (ADR-0020)").isFalse();

            for (String cle : new String[] {null, "", "Majuscule", "fin-", "-debut", "deux--traits", "a b",
                    "x".repeat(61)}) {
                assertThatThrownBy(() -> new MoteurDIa(cle, "s", "f", QUEBEC, false, false))
                        .as("clé « %s »", cle).isInstanceOf(MoteurIaInvalide.class);
            }
            assertThat(new MoteurDIa("x".repeat(60), "s", "f", QUEBEC, false, false).cle()).hasSize(60);
            assertThatThrownBy(() -> new MoteurDIa("a", null, "f", QUEBEC, false, false))
                    .hasMessageContaining("sa signature");
            assertThatThrownBy(() -> new MoteurDIa("a", " ", "f", QUEBEC, false, false))
                    .hasMessageContaining("sa signature");
            assertThatThrownBy(() -> new MoteurDIa("a", "x".repeat(201), "f", QUEBEC, false, false))
                    .hasMessageContaining("200");
            assertThatThrownBy(() -> new MoteurDIa("a", "s", null, QUEBEC, false, false))
                    .hasMessageContaining("son fournisseur");
            assertThatThrownBy(() -> new MoteurDIa("a", "s", "f", null, false, false))
                    .hasMessageContaining("lieu de traitement");
        }
    }

    @Nested
    @DisplayName("verrou de souveraineté (20.3) et autorisation (10.26)")
    class Verrous {

        @Test
        @DisplayName("hors du Canada : refusé, avant toute autorisation, et la raison nomme le lieu")
        void horsDuCanada() {
            MoteurDIa ailleurs = moteur(new LieuDeTraitement("US", "Virginie"), true);

            assertThatThrownBy(ailleurs::exigerAuCanada).isInstanceOf(MoteurHorsDuCanada.class)
                    .hasMessageContaining("(US, Virginie)").hasMessageContaining("Devis 20.3");
            assertThat(ailleurs.empechementLe(autorise(), JOUR)).hasValueSatisfying(raison ->
                    assertThat(raison).contains("hors du Canada"));
            assertThatThrownBy(() -> ailleurs.exigerUtilisableLe(autorise(), JOUR, "Refusé"))
                    .isInstanceOf(MoteurHorsDuCanada.class);
            assertThatCode(moteur(QUEBEC, true)::exigerAuCanada).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("des règles au Canada servent sans registre")
        void reglesSansRegistre() {
            MoteurDIa regles = moteur(QUEBEC, false);
            assertThat(regles.empechementLe(null, JOUR)).isEmpty();
            assertThatCode(() -> regles.exigerUtilisableLe(null, JOUR, "Refusé")).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("un modèle exige une autorisation en vigueur, sans règle de continuité")
        void modeleSousAutorisation() {
            MoteurDIa modele = moteur(QUEBEC, true);
            RegistreDesAutorisationsIa vide = RegistreDesAutorisationsIa.vide(GIM);

            assertThat(modele.empechementLe(vide, JOUR)).hasValueSatisfying(raison ->
                    assertThat(raison).contains("aucune autorisation écrite"));
            assertThatThrownBy(() -> modele.exigerUtilisableLe(vide, JOUR, "Le moteur ne peut pas servir"))
                    .isInstanceOf(AutorisationIaRequise.class).hasMessageStartingWith("Le moteur ne peut pas servir");
            assertThat(modele.empechementLe(autorise(), JOUR)).isEmpty();
            assertThatCode(() -> modele.exigerUtilisableLe(autorise(), JOUR, "x")).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("choix de l'établissement")
    class Choix {

        private ChoixDeMoteurIa choix(String moteur, LocalDate effectifDu, Instant saisiA) {
            return new ChoixDeMoteurIa("interpretation", moteur, effectifDu, "Décision du comité",
                    new TraceDeSaisie("admin", saisiA));
        }

        @Test
        @DisplayName("un choix nomme son système et son moteur, se date et se motive")
        void valide() {
            ChoixDeMoteurIa choix = new ChoixDeMoteurIa("assistant", "assistant-local", JOUR, "  retour  ", SAISIE);
            assertThat(choix.motif()).isEqualTo("retour");

            String long61 = "x".repeat(61);
            for (String cle : new String[] {null, " ", long61}) {
                assertThatThrownBy(() -> new ChoixDeMoteurIa(cle, "m", JOUR, "motif", SAISIE))
                        .hasMessageContaining("son système et son moteur");
                assertThatThrownBy(() -> new ChoixDeMoteurIa("s", cle, JOUR, "motif", SAISIE))
                        .hasMessageContaining("son système et son moteur");
            }
            assertThatThrownBy(() -> new ChoixDeMoteurIa("s", "m", null, "motif", SAISIE))
                    .hasMessageContaining("date d'effet");
            assertThatThrownBy(() -> new ChoixDeMoteurIa("s", "m", JOUR, "motif", null))
                    .hasMessageContaining("date d'effet");
            for (String motif : new String[] {null, " ", "x".repeat(ChoixDeMoteurIa.LONGUEUR_DU_MOTIF + 1)}) {
                assertThatThrownBy(() -> new ChoixDeMoteurIa("s", "m", JOUR, motif, SAISIE))
                        .isInstanceOf(MoteurIaInvalide.class).hasMessageContaining("se motive");
            }
            assertThat(new ChoixDeMoteurIa("s", "m", JOUR, "x".repeat(500), SAISIE).motif()).hasSize(500);
        }

        @Test
        @DisplayName("le choix en vigueur est le dernier entré en effet, à date égale le dernier saisi")
        void enVigueur() {
            Instant matin = Instant.parse("2027-03-01T13:00:00Z");
            Instant soir = Instant.parse("2027-03-01T21:00:00Z");
            ChoixDesMoteursIa historique = new ChoixDesMoteursIa(GIM, List.of(
                    choix("interpretation-anthropic", LocalDate.parse("2027-03-01"), matin),
                    choix("interpretation-local", LocalDate.parse("2027-03-01"), soir),
                    choix("interpretation-anthropic", LocalDate.parse("2027-04-01"), matin),
                    new ChoixDeMoteurIa("assistant", "assistant-ouvert", LocalDate.parse("2027-01-01"), "m", SAISIE)));

            assertThat(historique.etablissement()).isEqualTo(GIM);
            assertThat(historique.enVigueurLe("interpretation", LocalDate.parse("2027-02-28"))).isEmpty();
            assertThat(historique.enVigueurLe("interpretation", JOUR)).map(ChoixDeMoteurIa::moteur)
                    .contains("interpretation-local");
            assertThat(historique.enVigueurLe("interpretation", LocalDate.parse("2027-04-01")))
                    .map(ChoixDeMoteurIa::moteur).contains("interpretation-anthropic");
            assertThat(historique.historique("interpretation")).extracting(ChoixDeMoteurIa::effectifDu)
                    .containsExactly(LocalDate.parse("2027-04-01"), LocalDate.parse("2027-03-01"),
                            LocalDate.parse("2027-03-01"));
            assertThat(historique.historique("assistant")).singleElement()
                    .extracting(ChoixDeMoteurIa::moteur).isEqualTo("assistant-ouvert");
            assertThat(new ChoixDesMoteursIa(GIM, null).historique("assistant")).isEmpty();
            assertThat(ChoixDesMoteursIa.aucun(GIM).enVigueurLe("assistant", JOUR)).isEmpty();
            assertThatThrownBy(() -> new ChoixDesMoteursIa(null, List.of())).isInstanceOf(MoteurIaInvalide.class);
        }

        @Test
        @DisplayName("un choix s'ajoute, aujourd'hui ou plus tard, jamais rétroactivement")
        void jamaisRetroactif() {
            ChoixDesMoteursIa aucun = ChoixDesMoteursIa.aucun(GIM);

            ChoixDesMoteursIa apres = aucun.choisir(choix("interpretation-local", JOUR, SAISIE.a()), JOUR);
            assertThat(apres.historique("interpretation")).hasSize(1);
            assertThat(aucun.historique("interpretation")).as("immuable").isEmpty();
            assertThat(apres.choisir(choix("interpretation-local", JOUR.plusDays(3), SAISIE.a()), JOUR)
                    .historique("interpretation")).hasSize(2);
            assertThatThrownBy(() -> aucun.choisir(choix("interpretation-local", JOUR.minusDays(1), SAISIE.a()), JOUR))
                    .isInstanceOf(MoteurIaInvalide.class).hasMessageContaining("rétroactivement");
        }
    }

    @Nested
    @DisplayName("régime d'un système selon le moteur retenu")
    class Regime {

        @Test
        @DisplayName("un modèle est soumis par son moteur; des règles, par leur module s'il l'exige, sinon non")
        void selonLeMoteurRetenu() {
            assertThat(AssujettissementALAutorisationIa.de(true, false)).isEqualTo(AssujettissementALAutorisationIa.PAR_SON_MOTEUR);
            assertThat(AssujettissementALAutorisationIa.de(true, true)).isEqualTo(AssujettissementALAutorisationIa.PAR_SON_MOTEUR);
            assertThat(AssujettissementALAutorisationIa.de(false, true)).isEqualTo(AssujettissementALAutorisationIa.PAR_SON_MODULE);
            assertThat(AssujettissementALAutorisationIa.de(false, false))
                    .isEqualTo(AssujettissementALAutorisationIa.AUCUN_REGLES_DETERMINISTES);
        }

        @Test
        @DisplayName("la fiche d'un système se lit dans ses libellés : nom, finalité, sources, cinq rubriques")
        void clesDeLaFiche() {
            SystemeDIa systeme = new SystemeDIa("alertes", new CleDeModule("telesurveillance"), "Règles", false,
                    AssujettissementALAutorisationIa.AUCUN_REGLES_DETERMINISTES);
            assertThat(systeme.cleNom()).isEqualTo("ia.systeme.alertes.nom");
            assertThat(systeme.cleFinalite()).isEqualTo("ia.systeme.alertes.finalite");
            assertThat(systeme.cleSources()).isEqualTo("ia.systeme.alertes.sources");
            assertThat(systeme.clesDeLaFiche()).containsExactly("ia.systeme.alertes.resultats",
                    "ia.systeme.alertes.limites", "ia.systeme.alertes.decisions", "ia.systeme.alertes.supervision",
                    "ia.systeme.alertes.evaluation");
        }
    }
}
