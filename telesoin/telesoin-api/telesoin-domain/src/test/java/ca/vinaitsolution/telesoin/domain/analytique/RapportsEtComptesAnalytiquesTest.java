package ca.vinaitsolution.telesoin.domain.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Rapports enregistrés, comptes de lecture et activation (critère 11.3, ADR-0098)")
class RapportsEtComptesAnalytiquesTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-11-24T14:00:00Z");
    private static final DefinitionDeRapport DEFINITION = new DefinitionDeRapport("demandes", List.of("etat"),
            List.of(), true);

    @Nested
    @DisplayName("Rapport enregistré")
    class Rapport {

        private RapportAnalytique rapport(PorteeDuPartage partage) {
            return RapportAnalytique.nouveau(UUID.randomUUID(), ICI, "louise",
                    new RapportAnalytique.Contenu(" Demandes par état ", DEFINITION, partage), T0);
        }

        @Test
        @DisplayName("personnel par défaut, visible de son auteur seul; partagé, de tout l'établissement")
        void visibilite() {
            RapportAnalytique personnel = rapport(null);
            assertThat(personnel.nom()).isEqualTo("Demandes par état");
            assertThat(personnel.partage()).isEqualTo(PorteeDuPartage.PERSONNELLE);
            assertThat(personnel.estVisiblePar("louise")).isTrue();
            assertThat(personnel.estVisiblePar("marc")).isFalse();
            RapportAnalytique partage = rapport(PorteeDuPartage.ETABLISSEMENT);
            assertThat(partage.estPartage()).isTrue();
            assertThat(partage.estVisiblePar("marc")).isTrue();
        }

        @Test
        @DisplayName("il ne se partage pas à une équipe")
        void equipe() {
            assertThatThrownBy(() -> rapport(PorteeDuPartage.EQUIPE)).hasMessageContaining("se partage à l'établissement");
        }

        @Test
        @DisplayName("seul l'auteur le modifie; la date de modification ne précède jamais la création")
        void modification() {
            RapportAnalytique rapport = rapport(null);
            RapportAnalytique.Contenu nouveau = new RapportAnalytique.Contenu("Autre", DEFINITION,
                    PorteeDuPartage.ETABLISSEMENT);
            RapportAnalytique modifie = rapport.modifier("louise", nouveau, T0.plusSeconds(60));
            assertThat(modifie.nom()).isEqualTo("Autre");
            assertThat(modifie.creeA()).isEqualTo(T0);
            assertThat(modifie.modifieA()).isEqualTo(T0.plusSeconds(60));
            assertThat(rapport.modifier("louise", nouveau, T0.minusSeconds(5)).modifieA()).isEqualTo(T0);
            assertThatThrownBy(() -> rapport.modifier("marc", nouveau, T0)).hasMessageContaining("Seule la personne");
        }

        @Test
        @DisplayName("il porte identifiant, établissement, auteur, nom d'au plus 120 caractères, définition et dates")
        void invariantes() {
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new RapportAnalytique(null, ICI, "a", "n", DEFINITION, null, T0, T0))
                    .hasMessageContaining("identifiant");
            assertThatThrownBy(() -> new RapportAnalytique(id, null, "a", "n", DEFINITION, null, T0, T0))
                    .hasMessageContaining("identifiant");
            assertThatThrownBy(() -> new RapportAnalytique(id, ICI, null, "n", DEFINITION, null, T0, T0))
                    .hasMessageContaining("identifiant");
            assertThatThrownBy(() -> new RapportAnalytique(id, ICI, " ", "n", DEFINITION, null, T0, T0))
                    .hasMessageContaining("identifiant");
            assertThatThrownBy(() -> new RapportAnalytique(id, ICI, "a", " ", DEFINITION, null, T0, T0))
                    .hasMessageContaining("porte un nom");
            assertThatThrownBy(() -> new RapportAnalytique(id, ICI, "a", null, DEFINITION, null, T0, T0))
                    .hasMessageContaining("porte un nom");
            assertThatThrownBy(() -> new RapportAnalytique(id, ICI, "a", "n".repeat(121), DEFINITION, null, T0, T0))
                    .hasMessageContaining("120 caractères");
            assertThatThrownBy(() -> new RapportAnalytique(id, ICI, "a", "n", null, null, T0, T0))
                    .hasMessageContaining("définition");
            assertThatThrownBy(() -> new RapportAnalytique(id, ICI, "a", "n", DEFINITION, null, null, T0))
                    .hasMessageContaining("daté");
            assertThatThrownBy(() -> new RapportAnalytique(id, ICI, "a", "n", DEFINITION, null, T0, null))
                    .hasMessageContaining("daté");
            assertThatThrownBy(() -> new RapportAnalytique(id, ICI, "a", "n", DEFINITION, null, T0, T0.minusSeconds(1)))
                    .hasMessageContaining("daté");
        }
    }

    @Nested
    @DisplayName("Comptes de lecture")
    class Comptes {

        @Test
        @DisplayName("le nom d'un compte reprend le code de l'établissement et l'usage, sans accents ni ponctuation")
        void nom() {
            assertThat(NomDeCompteDeLecture.pour(ICI, " Power BI — Équipe ").valeur())
                    .isEqualTo("bi_sq_cn_power_bi_equipe");
            assertThat(NomDeCompteDeLecture.pour(ICI, "x".repeat(40)).valeur()).isEqualTo("bi_sq_cn_" + "x".repeat(20));
            assertThat(NomDeCompteDeLecture.pour(new IdentifiantEtablissement("T-" + "9".repeat(25)), "bi").valeur())
                    .isEqualTo("bi_t_" + "9".repeat(18) + "_bi");
            assertThat(new NomDeCompteDeLecture("bi_abc")).hasToString("bi_abc");
            assertThatThrownBy(() -> NomDeCompteDeLecture.pour(ICI, " — ")).hasMessageContaining("Nommez l'usage");
            assertThatThrownBy(() -> NomDeCompteDeLecture.pour(ICI, null)).hasMessageContaining("Nommez l'usage");
            assertThatThrownBy(() -> new NomDeCompteDeLecture("postgres")).hasMessageContaining("invalide");
            assertThatThrownBy(() -> new NomDeCompteDeLecture("bi_\"x\"")).hasMessageContaining("invalide");
            assertThatThrownBy(() -> new NomDeCompteDeLecture(null)).hasMessageContaining("invalide");
        }

        @Test
        @DisplayName("un mot de passe compte de 24 à 200 caractères et ne s'écrit jamais")
        void motDePasse() {
            MotDePasseDeLecture motDePasse = new MotDePasseDeLecture("a".repeat(24));
            assertThat(motDePasse).hasToString("********");
            assertThat(motDePasse.valeur()).hasSize(24);
            assertThatThrownBy(() -> new MotDePasseDeLecture("a".repeat(23))).hasMessageContaining("24 à 200");
            assertThatThrownBy(() -> new MotDePasseDeLecture("a".repeat(201))).hasMessageContaining("24 à 200");
            assertThatThrownBy(() -> new MotDePasseDeLecture(null)).hasMessageContaining("24 à 200");
        }

        @Test
        @DisplayName("un compte est accordé daté; révoqué, il dit par qui et quand")
        void compte() {
            NomDeCompteDeLecture nom = new NomDeCompteDeLecture("bi_sq_cn_bi");
            CompteDeLecture actif = CompteDeLecture.accorde(nom, ICI, "exploitant", T0);
            assertThat(actif.estActif()).isTrue();
            assertThat(actif.revocation()).isEmpty();
            CompteDeLecture revoque = new CompteDeLecture(nom, ICI, "exploitant", T0, "exploitant", T0);
            assertThat(revoque.estActif()).isFalse();
            assertThat(revoque.revocation()).contains(T0);
            assertThatThrownBy(() -> new CompteDeLecture(nom, ICI, "e", T0, "e", null)).hasMessageContaining("révocation");
            assertThatThrownBy(() -> new CompteDeLecture(nom, ICI, "e", T0, null, T0)).hasMessageContaining("révocation");
            assertThatThrownBy(() -> CompteDeLecture.accorde(null, ICI, "e", T0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> CompteDeLecture.accorde(nom, null, "e", T0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> CompteDeLecture.accorde(nom, ICI, null, T0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> CompteDeLecture.accorde(nom, ICI, " ", T0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> CompteDeLecture.accorde(nom, ICI, "e", null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Activation, pages et résultats")
    class Lecture {

        @Test
        @DisplayName("chaque mécanisme non activé est refusé en nommant son paramètre")
        void activation() {
            ActivationAnalytique eteinte = new ActivationAnalytique(false, false, false);
            assertThatThrownBy(eteinte::exigerLAccesEnLecture).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining(ActivationAnalytique.ACCES_EN_LECTURE);
            assertThatThrownBy(eteinte::exigerLeFluxOData).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining(ActivationAnalytique.FLUX_ODATA);
            assertThatThrownBy(eteinte::exigerLeConstructeur).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining(ActivationAnalytique.CONSTRUCTEUR);
            ActivationAnalytique allumee = new ActivationAnalytique(true, true, true);
            allumee.exigerLAccesEnLecture();
            allumee.exigerLeFluxOData();
            allumee.exigerLeConstructeur();
            assertThat(allumee.constructeur()).isTrue();
        }

        @Test
        @DisplayName("une page compte de 1 à 50 000 lignes, à un décalage positif")
        void page() {
            assertThat(PageDeLecture.premieres(10)).isEqualTo(new PageDeLecture(0, 10));
            assertThatThrownBy(() -> new PageDeLecture(-1, 10)).hasMessageContaining("négatif");
            assertThatThrownBy(() -> new PageDeLecture(0, 0)).hasMessageContaining("50 000");
            assertThatThrownBy(() -> new PageDeLecture(0, 50_001)).hasMessageContaining("50 000");
        }

        @Test
        @DisplayName("chaque cellule a sa forme texte; chaque ligne autant de cellules que d'en-têtes")
        void resultat() {
            List<Cellule> ligne = List.of(new Cellule.Texte("RECUE"), new Cellule.Nombre(new BigDecimal("1.50")),
                    new Cellule.Jour(LocalDate.parse("2026-11-20")), new Cellule.Moment(T0), new Cellule.Booleen(true),
                    new Cellule.Booleen(false), new Cellule.Vide());
            assertThat(ligne).extracting(Cellule::enTexte)
                    .containsExactly("RECUE", "1.50", "2026-11-20", "2026-11-24T14:00:00Z", "vrai", "faux", "");
            ResultatAnalytique resultat = new ResultatAnalytique(List.of("a", "b", "c", "d", "e", "f", "g"),
                    List.of(ligne), true);
            assertThat(resultat.suite()).isTrue();
            assertThatThrownBy(() -> new ResultatAnalytique(List.of("a"), List.of(ligne), false))
                    .hasMessageContaining("autant de cellules");
        }
    }
}
