package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lot I — critères 8.1 et 8.3 du Devis (ADR-0047) : la fiche d'un partenaire au répertoire, ses versions, ses
 * ententes de base et les comptes qui agissent en son nom.
 */
@DisplayName("Répertoire des partenaires (critères 8.1 et 8.3)")
class RepertoireDesPartenairesTest {

    static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ESSAI");
    static final IdentifiantValeur EESAD = new IdentifiantValeur(new UUID(1, 1));
    static final IdentifiantValeur AIDE = new IdentifiantValeur(new UUID(2, 1));
    static final IdentifiantValeur REPAS = new IdentifiantValeur(new UUID(2, 2));
    static final Instant LE = Instant.parse("2027-01-10T15:00:00Z");
    static final Coordonnees JOIGNABLE = new Coordonnees("12, rue de la Mer, Gaspé", "418-555-0101", "aide@eesad.ca");
    static final Responsable DIRECTRICE = new Responsable("Julie Cyr", "Directrice", JOIGNABLE);

    static FicheDuPartenaire fiche(StatutDuPartenaire statut, String motif) {
        return new FicheDuPartenaire("EÉSAD de la Côte", EESAD, JOIGNABLE, Set.of("gaspe", " rocher "),
                Set.of(AIDE, REPAS), Optional.of(40), List.of(DIRECTRICE), statut, motif);
    }

    static FicheDuPartenaire active() {
        return fiche(StatutDuPartenaire.ACTIF, null);
    }

    @Nested
    @DisplayName("Coordonnées et responsables")
    class CoordonneesEtResponsables {

        @Test
        @DisplayName("les textes sont nettoyés, et un téléphone ou un courriel suffit")
        void nettoyees() {
            Coordonnees seulTelephone = new Coordonnees("  ", " 418-555-0101 ", null);

            assertThat(seulTelephone.adresse()).isNull();
            assertThat(seulTelephone.telephone()).isEqualTo("418-555-0101");
            assertThat(new Coordonnees(null, "", "a@b.ca").courriel()).isEqualTo("a@b.ca");
        }

        @Test
        @DisplayName("sans téléphone ni courriel, on ne joint personne")
        void injoignable() {
            assertThatThrownBy(() -> new Coordonnees("Gaspé", null, " "))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("téléphone ou un courriel");
        }

        @Test
        @DisplayName("un courriel mal formé est refusé, et chaque texte a sa longueur maximale")
        void formats() {
            assertThatThrownBy(() -> new Coordonnees(null, null, "pas-un-courriel"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'est pas une adresse valide");
            assertThatThrownBy(() -> new Coordonnees("x".repeat(301), "1", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("L'adresse tient en 300 caractères.");
        }

        @Test
        @DisplayName("un responsable est nommé et joignable; sa fonction est facultative")
        void responsable() {
            assertThat(new Responsable(" Paul ", null, JOIGNABLE).nom()).isEqualTo("Paul");
            assertThatThrownBy(() -> new Responsable(" ", "Directeur", JOIGNABLE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Un responsable est nommé.");
            assertThatThrownBy(() -> new Responsable("Paul", null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("« Paul »");
        }
    }

    @Nested
    @DisplayName("Fiche du partenaire")
    class Fiche {

        @Test
        @DisplayName("les codes de territoire sont normalisés; un partenaire actif offre ses services")
        void normalisee() {
            FicheDuPartenaire fiche = active();

            assertThat(fiche.territoires()).containsExactlyInAnyOrder("GASPE", "ROCHER");
            assertThat(fiche.estActif()).isTrue();
            assertThat(fiche.offre(AIDE)).isTrue();
            assertThat(fiche.offre(new IdentifiantValeur(new UUID(9, 9)))).isFalse();
            assertThat(fiche.capacite()).contains(40);
        }

        @Test
        @DisplayName("nom, type, coordonnées et statut sont exigés")
        void exigences() {
            assertThatThrownBy(() -> new FicheDuPartenaire(" ", EESAD, JOIGNABLE, Set.of("G"), Set.of(AIDE),
                    Optional.empty(), List.of(DIRECTRICE), StatutDuPartenaire.ACTIF, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Un partenaire est nommé.");
            assertThatThrownBy(() -> new FicheDuPartenaire("N", null, JOIGNABLE, Set.of("G"), Set.of(AIDE),
                    Optional.empty(), List.of(DIRECTRICE), StatutDuPartenaire.ACTIF, null))
                    .hasMessageContaining("un type, des coordonnées et un statut");
            assertThatThrownBy(() -> new FicheDuPartenaire("N", EESAD, null, Set.of("G"), Set.of(AIDE),
                    Optional.empty(), List.of(DIRECTRICE), StatutDuPartenaire.ACTIF, null))
                    .hasMessageContaining("un type, des coordonnées et un statut");
            assertThatThrownBy(() -> new FicheDuPartenaire("N", EESAD, JOIGNABLE, Set.of("G"), Set.of(AIDE),
                    Optional.empty(), List.of(DIRECTRICE), null, null))
                    .hasMessageContaining("un type, des coordonnées et un statut");
        }

        @Test
        @DisplayName("il dessert au moins un territoire et offre au moins un service")
        void desserte() {
            Set<String> blancs = new HashSet<>(Arrays.asList(" ", null));
            assertThatThrownBy(() -> new FicheDuPartenaire("N", EESAD, JOIGNABLE, blancs, Set.of(AIDE),
                    null, List.of(DIRECTRICE), StatutDuPartenaire.ACTIF, null))
                    .hasMessage("Nommez au moins un territoire desservi par le partenaire.");
            assertThatThrownBy(() -> new FicheDuPartenaire("N", EESAD, JOIGNABLE, null, Set.of(AIDE),
                    null, List.of(DIRECTRICE), StatutDuPartenaire.ACTIF, null))
                    .hasMessage("Nommez au moins un territoire desservi par le partenaire.");
            assertThatThrownBy(() -> new FicheDuPartenaire("N", EESAD, JOIGNABLE, Set.of("G"), null,
                    null, List.of(DIRECTRICE), StatutDuPartenaire.ACTIF, null))
                    .hasMessage("Nommez au moins un service offert par le partenaire.");
        }

        @Test
        @DisplayName("il a de un à dix responsables, et une capacité déclarée compte au moins un mandat")
        void responsablesEtCapacite() {
            assertThatThrownBy(() -> new FicheDuPartenaire("N", EESAD, JOIGNABLE, Set.of("G"), Set.of(AIDE),
                    null, null, StatutDuPartenaire.ACTIF, null))
                    .hasMessage("Nommez au moins un responsable chez le partenaire.");
            List<Responsable> onze = new ArrayList<>(Collections.nCopies(11, DIRECTRICE));
            assertThatThrownBy(() -> new FicheDuPartenaire("N", EESAD, JOIGNABLE, Set.of("G"), Set.of(AIDE),
                    null, onze, StatutDuPartenaire.ACTIF, null))
                    .hasMessage("Le répertoire retient au plus 10 responsables par partenaire.");
            assertThatThrownBy(() -> new FicheDuPartenaire("N", EESAD, JOIGNABLE, Set.of("G"), Set.of(AIDE),
                    Optional.of(0), List.of(DIRECTRICE), StatutDuPartenaire.ACTIF, null))
                    .hasMessage("Une capacité déclarée compte au moins un mandat.");
            assertThat(new FicheDuPartenaire("N", EESAD, JOIGNABLE, Set.of("G"), Set.of(AIDE), null,
                    List.of(DIRECTRICE), StatutDuPartenaire.ACTIF, null).capacite()).isEmpty();
        }

        @Test
        @DisplayName("une suspension est motivée")
        void suspension() {
            assertThatThrownBy(() -> fiche(StatutDuPartenaire.SUSPENDU, " "))
                    .hasMessage("Une suspension dit pourquoi le partenaire est suspendu.");
            FicheDuPartenaire suspendue = fiche(StatutDuPartenaire.SUSPENDU, "Entente échue");

            assertThat(suspendue.estActif()).isFalse();
            assertThat(suspendue.statut().libelle()).isEqualTo("Suspendu");
            assertThat(StatutDuPartenaire.ACTIF.libelle()).isEqualTo("Actif");
        }
    }

    @Nested
    @DisplayName("Versions de la fiche")
    class Versions {

        @Test
        @DisplayName("l'inscription est la version 1; chaque modification en ajoute une, imputée et datée")
        void ajoutSeul() {
            Partenaire partenaire = Partenaire.inscrire(new UUID(4, 1), ICI, active(), "pilote", LE);

            Partenaire.Version deuxieme = partenaire.modifier(fiche(StatutDuPartenaire.SUSPENDU, "Entente échue"),
                    "admin", LE.plusSeconds(60));

            assertThat(deuxieme.numero()).isEqualTo(2);
            assertThat(partenaire.versions()).extracting(Partenaire.Version::numero).containsExactly(1, 2);
            assertThat(partenaire.actuelle()).isEqualTo(deuxieme);
            assertThat(partenaire.estActif()).isFalse();
            assertThat(partenaire.identifiant()).isEqualTo(new UUID(4, 1));
            assertThat(partenaire.etablissement()).isEqualTo(ICI);
        }

        @Test
        @DisplayName("une fiche identique n'est pas une version")
        void rienAChanger() {
            Partenaire partenaire = Partenaire.inscrire(new UUID(4, 1), ICI, active(), "pilote", LE);

            assertThatThrownBy(() -> partenaire.modifier(active(), "pilote", LE))
                    .hasMessage("Rien n'a changé dans la fiche du partenaire.");
        }

        @Test
        @DisplayName("les versions relues se rangent par numéro et se suivent sans trou")
        void reconstitution() {
            Partenaire.Version un = new Partenaire.Version(1, active(), "a", LE);
            Partenaire.Version deux = new Partenaire.Version(2, fiche(StatutDuPartenaire.SUSPENDU, "m"), "a", LE);

            assertThat(new Partenaire(new UUID(4, 1), ICI, List.of(deux, un)).actuelle()).isEqualTo(deux);
            assertThatThrownBy(() -> new Partenaire(new UUID(4, 1), ICI, List.of(deux)))
                    .hasMessageContaining("sans trou");
            assertThatThrownBy(() -> new Partenaire(new UUID(4, 1), ICI, List.of()))
                    .hasMessage("Un partenaire a au moins sa version d'inscription.");
            assertThatThrownBy(() -> new Partenaire(new UUID(4, 1), ICI, null))
                    .hasMessage("Un partenaire a au moins sa version d'inscription.");
        }

        @Test
        @DisplayName("une version est numérotée, imputable et datée")
        void versionValide() {
            assertThatThrownBy(() -> new Partenaire.Version(0, active(), "a", LE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Partenaire.Version(1, active(), null, LE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Partenaire.Version(1, active(), " ", LE)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Partenaire.Version(1, active(), "a", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Partenaire.Version(1, null, "a", LE)).isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("Ententes de base")
    class Ententes {

        static EntenteDePartenariat entente(LocalDate debut, LocalDate fin) {
            return new EntenteDePartenariat(new UUID(5, 1), new UUID(4, 1), ICI, " C-2027-01 ", Set.of(AIDE), debut,
                    Optional.ofNullable(fin), "pilote", LE);
        }

        @Test
        @DisplayName("une entente couvre ses services du premier au dernier jour")
        void periode() {
            EntenteDePartenariat entente = entente(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31));

            assertThat(entente.reference()).isEqualTo("C-2027-01");
            assertThat(entente.estEnVigueurLe(LocalDate.of(2026, 12, 31))).isFalse();
            assertThat(entente.estEnVigueurLe(LocalDate.of(2027, 1, 1))).isTrue();
            assertThat(entente.estEnVigueurLe(LocalDate.of(2027, 12, 31))).isTrue();
            assertThat(entente.estEnVigueurLe(LocalDate.of(2028, 1, 1))).isFalse();
            assertThat(entente.couvre(AIDE, LocalDate.of(2027, 6, 1))).isTrue();
            assertThat(entente.couvre(REPAS, LocalDate.of(2027, 6, 1))).isFalse();
            assertThat(entente.couvre(AIDE, LocalDate.of(2028, 6, 1))).isFalse();
            assertThat(entente(LocalDate.of(2027, 1, 1), null).estEnVigueurLe(LocalDate.of(2040, 1, 1))).isTrue();
        }

        @Test
        @DisplayName("une entente a une référence, un début, des services, une période cohérente, un auteur")
        void exigences() {
            LocalDate jour = LocalDate.of(2027, 1, 1);
            assertThatThrownBy(() -> new EntenteDePartenariat(new UUID(5, 1), new UUID(4, 1), ICI, " ", Set.of(AIDE),
                    jour, null, "p", LE)).hasMessage("Une entente a une référence et une date de début.");
            assertThatThrownBy(() -> new EntenteDePartenariat(new UUID(5, 1), new UUID(4, 1), ICI, "R", Set.of(AIDE),
                    null, null, "p", LE)).hasMessage("Une entente a une référence et une date de début.");
            assertThatThrownBy(() -> new EntenteDePartenariat(new UUID(5, 1), new UUID(4, 1), ICI, "R", null,
                    jour, null, "p", LE)).hasMessage("Une entente couvre au moins un service.");
            assertThatThrownBy(() -> entente(jour, jour.minusDays(1)))
                    .hasMessage("Une entente ne finit pas avant d'avoir commencé.");
            assertThatThrownBy(() -> new EntenteDePartenariat(new UUID(5, 1), new UUID(4, 1), ICI, "R", Set.of(AIDE),
                    jour, null, null, LE)).hasMessage("Une entente est imputable et datée.");
            assertThatThrownBy(() -> new EntenteDePartenariat(new UUID(5, 1), new UUID(4, 1), ICI, "R", Set.of(AIDE),
                    jour, null, " ", LE)).hasMessage("Une entente est imputable et datée.");
            assertThatThrownBy(() -> new EntenteDePartenariat(new UUID(5, 1), new UUID(4, 1), ICI, "R", Set.of(AIDE),
                    jour, null, "p", null)).hasMessage("Une entente est imputable et datée.");
            assertThat(entente(jour, jour).fin()).contains(jour);
        }

        @Test
        @DisplayName("une entente ne couvre que des services que le partenaire offre")
        void servicesOfferts() {
            EntenteDePartenariat entente = entente(LocalDate.of(2027, 1, 1), null);
            FicheDuPartenaire sansAide = new FicheDuPartenaire("N", EESAD, JOIGNABLE, Set.of("G"), Set.of(REPAS),
                    null, List.of(DIRECTRICE), StatutDuPartenaire.ACTIF, null);

            entente.exigerOfferts(active());
            assertThatThrownBy(() -> entente.exigerOfferts(sansAide))
                    .hasMessage("Une entente ne couvre que des services que le partenaire offre.");
        }
    }

    @Nested
    @DisplayName("Comptes rattachés")
    class Comptes {

        static CompteDePartenaire compte() {
            return new CompteDePartenaire(new UUID(6, 1), new UUID(4, 1), ICI, " eesad.julie ", "admin", LE, null);
        }

        @Test
        @DisplayName("un rattachement actif se retire une fois, motivé")
        void retrait() {
            CompteDePartenaire compte = compte();
            CompteDePartenaire retire = compte.retirer(new CompteDePartenaire.Retrait("admin", LE, " Départ "));

            assertThat(compte.compte()).isEqualTo("eesad.julie");
            assertThat(compte.estActif()).isTrue();
            assertThat(retire.estActif()).isFalse();
            assertThat(retire.retrait().orElseThrow().motif()).isEqualTo("Départ");
            assertThatThrownBy(() -> retire.retirer(new CompteDePartenaire.Retrait("admin", LE, "x")))
                    .hasMessage("Ce compte n'est déjà plus rattaché au partenaire.");
        }

        @Test
        @DisplayName("un retrait dit qui, quand, pourquoi; un rattachement nomme un compte et son auteur")
        void exigences() {
            assertThatThrownBy(() -> new CompteDePartenaire.Retrait(null, LE, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CompteDePartenaire.Retrait(" ", LE, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CompteDePartenaire.Retrait("a", null, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CompteDePartenaire.Retrait("a", LE, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CompteDePartenaire(new UUID(6, 1), new UUID(4, 1), ICI, null, "a", LE, null))
                    .hasMessage("Nommez le compte à rattacher au partenaire.");
            assertThatThrownBy(() -> new CompteDePartenaire(new UUID(6, 1), new UUID(4, 1), ICI, " ", "a", LE, null))
                    .hasMessage("Nommez le compte à rattacher au partenaire.");
            assertThatThrownBy(() -> new CompteDePartenaire(new UUID(6, 1), new UUID(4, 1), ICI, "c", null, LE, null))
                    .hasMessage("Un rattachement de compte est imputable et daté.");
            assertThatThrownBy(() -> new CompteDePartenaire(new UUID(6, 1), new UUID(4, 1), ICI, "c", " ", LE, null))
                    .hasMessage("Un rattachement de compte est imputable et daté.");
            assertThatThrownBy(() -> new CompteDePartenaire(new UUID(6, 1), new UUID(4, 1), ICI, "c", "a", null, null))
                    .hasMessage("Un rattachement de compte est imputable et daté.");
        }
    }
}
