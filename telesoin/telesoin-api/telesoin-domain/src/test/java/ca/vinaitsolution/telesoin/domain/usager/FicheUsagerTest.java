package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Critères 3.2, 3.3 et 3.4 du Devis — la fiche usager SAD, ses invariants et son historique. */
@DisplayName("Fiche usager SAD")
class FicheUsagerTest {

    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final Instant MAINTENANT = Instant.parse("2027-01-15T17:00:00Z");
    private static final IdentifiantValeur DOMICILE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur POSTALE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur FRANCAIS = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur ENFANT = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur A_JOINDRE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur ICLSC = new IdentifiantValeur(UUID.randomUUID());
    private static final Map<IdentifiantValeur, String> LIBELLES = Map.of(DOMICILE, "Domicile", POSTALE,
            "Adresse postale", FRANCAIS, "Français", ENFANT, "Enfant", A_JOINDRE, "Personne à joindre", ICLSC,
            "I-CLSC");
    private static final Function<IdentifiantValeur, String> LIBELLE = LIBELLES::get;

    private static AdresseDeLUsager domicile(boolean lieuDePrestation) {
        return new AdresseDeLUsager(DOMICILE, " 12, rue de la Mer ", Optional.of("app. 3"), "Gaspé", Optional.of("QC"),
                Optional.of("g4x 1a1"), lieuDePrestation, Optional.of("Entrée par l'arrière"));
    }

    private static AdresseDeLUsager postale() {
        return new AdresseDeLUsager(POSTALE, "C.P. 45", null, "Gaspé", Optional.empty(), Optional.empty(), false,
                Optional.empty());
    }

    private static PersonneRessource fille() {
        return new PersonneRessource("Julie Tremblay", ENFANT, A_JOINDRE, Optional.of("418-555-0100"),
                Optional.of("julie@example.test"));
    }

    private static ContenuDeLaFiche contenu(List<AdresseDeLUsager> adresses, List<IdentifiantSource> identifiants) {
        return new ContenuDeLaFiche(Optional.of("d-2027/001"), Optional.of(FRANCAIS), Optional.of("Visites en matinée"),
                adresses, List.of(fille()), identifiants);
    }

    @Nested
    @DisplayName("Adresses (critère 3.2)")
    class Adresses {

        @Test
        @DisplayName("structurées, nettoyées, le code postal normalisé; rien de géocodé")
        void structuree() {
            AdresseDeLUsager adresse = domicile(true);

            assertThat(adresse.adresseCivique()).isEqualTo("12, rue de la Mer");
            assertThat(adresse.codePostal()).contains("G4X 1A1");
            assertThat(adresse.enClair(LIBELLE)).isEqualTo("Domicile : 12, rue de la Mer, app. 3, Gaspé (QC), G4X 1A1"
                    + " — lieu de prestation — accès : Entrée par l'arrière");
            assertThat(postale().enClair(LIBELLE)).isEqualTo("Adresse postale : C.P. 45, Gaspé");
            // US-614 : l'adresse seule, sans nature ni accès, telle qu'un formulaire la reprend.
            assertThat(adresse.postale()).isEqualTo("12, rue de la Mer, app. 3, Gaspé (QC), G4X 1A1");
            assertThat(postale().postale()).isEqualTo("C.P. 45, Gaspé");
            assertThat(new AdresseDeLUsager(DOMICILE, "1 rue A", null, "Gaspé", null, Optional.of("G4X1A1"), false,
                    null).codePostal()).contains("G4X 1A1");
        }

        @Test
        @DisplayName("une adresse précise sa nature, son numéro et sa municipalité")
        void obligatoires() {
            assertThatThrownBy(() -> new AdresseDeLUsager(null, "1 rue A", null, "Gaspé", null, null, false, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nature");
            assertThatThrownBy(() -> new AdresseDeLUsager(DOMICILE, " ", null, "Gaspé", null, null, false, null))
                    .hasMessageContaining("numéro civique");
            assertThatThrownBy(() -> new AdresseDeLUsager(DOMICILE, "1 rue A", null, null, null, null, false, null))
                    .hasMessageContaining("municipalité");
        }

        @ParameterizedTest
        @ValueSource(strings = {"12345", "G4X-1A1", "GGG 1A1"})
        @DisplayName("un code postal hors de la forme A1A 1A1 est refusé, avec ce qu'il fallait")
        void codePostal(String code) {
            assertThatThrownBy(() -> new AdresseDeLUsager(DOMICILE, "1 rue A", null, "Gaspé", null, Optional.of(code),
                    false, null)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("A1A 1A1");
        }

        @Test
        @DisplayName("chaque champ a sa longueur, et le message nomme le champ")
        void longueurs() {
            assertThatThrownBy(() -> new AdresseDeLUsager(DOMICILE, "x".repeat(201), null, "Gaspé", null, null, false,
                    null)).hasMessage("Le numéro civique et la rue tient en 200 caractères.");
            assertThatThrownBy(() -> new AdresseDeLUsager(DOMICILE, "1 rue A", null, "Gaspé", null,
                    Optional.of("G4X  1A1"), false, null)).hasMessageContaining("Le code postal tient en 7");
        }
    }

    @Nested
    @DisplayName("Personnes-ressources (critère 3.2)")
    class Personnes {

        @Test
        @DisplayName("sans compte, mais joignable, avec son lien et son rôle")
        void joignable() {
            assertThat(fille().enClair(LIBELLE))
                    .isEqualTo("Julie Tremblay (Enfant, Personne à joindre) : 418-555-0100, julie@example.test");
            assertThat(new PersonneRessource("Voisin", ENFANT, A_JOINDRE, Optional.empty(), Optional.of("v@x.ca"))
                    .enClair(LIBELLE)).endsWith(": v@x.ca");
            assertThat(new PersonneRessource("Voisin", ENFANT, A_JOINDRE, null, Optional.of("v@x.ca")).telephone())
                    .isEmpty();
        }

        @Test
        @DisplayName("une personne qu'on ne peut pas joindre n'en est pas une")
        void sansMoyen() {
            assertThatThrownBy(() -> new PersonneRessource("Voisin", ENFANT, A_JOINDRE, Optional.of(" "), null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("au moins un moyen");
        }

        @Test
        @DisplayName("le lien et le rôle sont obligatoires")
        void lienEtRole() {
            assertThatThrownBy(() -> new PersonneRessource("Voisin", null, A_JOINDRE, Optional.of("1"), null))
                    .hasMessageContaining("lien");
            assertThatThrownBy(() -> new PersonneRessource("Voisin", ENFANT, null, Optional.of("1"), null))
                    .hasMessageContaining("rôle");
        }

        @ParameterizedTest
        @ValueSource(strings = {"sans-arobase.ca", "@exemple.ca", "a@b@c.ca", "a@.ca", "a@bca", "a@b.ca.",
                "a b@c.ca"})
        @DisplayName("un courriel manifestement mal saisi est refusé")
        void courriel(String courriel) {
            assertThatThrownBy(() -> new PersonneRessource("Voisin", ENFANT, A_JOINDRE, Optional.empty(),
                    Optional.of(courriel))).hasMessageContaining("n'est pas une adresse de courriel");
        }
    }

    @Nested
    @DisplayName("Contenu de la fiche (critère 3.2)")
    class Contenu {

        @Test
        @DisplayName("tout est facultatif : la fiche vide n'invente rien")
        void vide() {
            ContenuDeLaFiche vide = ContenuDeLaFiche.vide();

            assertThat(vide.numeroDeDossier()).isEmpty();
            assertThat(vide.langue()).isEmpty();
            assertThat(vide.lieuDePrestation()).isEmpty();
            assertThat(new ContenuDeLaFiche(null, null, null, null, null, null)).isEqualTo(vide);
        }

        @Test
        @DisplayName("le numéro de dossier se normalise en majuscules et refuse les caractères étrangers")
        void numeroDeDossier() {
            assertThat(contenu(List.of(), List.of()).numeroDeDossier()).contains("D-2027/001");
            assertThatThrownBy(() -> new ContenuDeLaFiche(Optional.of("12 34"), null, null, null, null, null))
                    .hasMessageContaining("ne contient que des lettres");
        }

        @Test
        @DisplayName("une seule adresse est le lieu de prestation, et la fiche sait laquelle")
        void unSeulLieu() {
            assertThat(contenu(List.of(postale(), domicile(true)), List.of()).lieuDePrestation())
                    .contains(domicile(true));
            assertThatThrownBy(() -> contenu(List.of(domicile(true), domicile(true)), List.of()))
                    .hasMessageContaining("Une seule adresse est le lieu de prestation");
        }

        @Test
        @DisplayName("un identifiant source ne figure pas deux fois")
        void identifiantsUniques() {
            IdentifiantSource numero = new IdentifiantSource(ICLSC, "123456");

            assertThatThrownBy(() -> contenu(List.of(), List.of(numero, new IdentifiantSource(ICLSC, " 123456 "))))
                    .hasMessageContaining("deux fois");
            assertThatThrownBy(() -> new IdentifiantSource(null, "1")).hasMessageContaining("système");
            assertThat(numero.enClair(LIBELLE)).isEqualTo("I-CLSC : 123456");
        }

        @Test
        @DisplayName("les listes sont bornées")
        void bornes() {
            List<AdresseDeLUsager> onze = Collections.nCopies(ContenuDeLaFiche.ADRESSES_AU_PLUS + 1, postale());

            assertThatThrownBy(() -> contenu(onze, List.of())).hasMessage("Une fiche compte au plus 10 adresses.");
        }

        @Test
        @DisplayName("seuls les choix nouveaux sont à vérifier actifs; seuls les identifiants ajoutés, uniques")
        void choixNouveaux() {
            ContenuDeLaFiche precedent = contenu(List.of(postale()), List.of(new IdentifiantSource(ICLSC, "1")));
            ContenuDeLaFiche nouveau = contenu(List.of(postale(), domicile(true)),
                    List.of(new IdentifiantSource(ICLSC, "1"), new IdentifiantSource(ICLSC, "2")));

            assertThat(nouveau.choixNouveauxDepuis(precedent)).containsExactly(
                    new ContenuDeLaFiche.ChoixDeReferentiel(ReferentielsDeLaFiche.TYPE_D_ADRESSE, DOMICILE));
            assertThat(nouveau.choixNouveauxDepuis(ContenuDeLaFiche.vide())).extracting(
                    ContenuDeLaFiche.ChoixDeReferentiel::type).containsExactly(ReferentielsDeLaFiche.LANGUE,
                    ReferentielsDeLaFiche.TYPE_D_ADRESSE, ReferentielsDeLaFiche.TYPE_D_ADRESSE,
                    ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER, ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE,
                    ReferentielsDeLaFiche.SYSTEME_SOURCE);
            assertThat(nouveau.identifiantsAjoutesDepuis(precedent)).containsExactly(new IdentifiantSource(ICLSC, "2"));
        }
    }

    @Nested
    @DisplayName("Historique des modifications (critère 3.4)")
    class Historique {

        @Test
        @DisplayName("une révision dit chaque champ changé, avant et après, en clair")
        void revision() {
            FicheUsager vierge = FicheUsager.vierge(USAGER, GASPESIE);
            ContenuDeLaFiche nouveau = contenu(List.of(domicile(true)), List.of(new IdentifiantSource(ICLSC, "77")));

            FicheUsager.Revision revision = vierge.reviser(0, nouveau, LIBELLE, "inf.tremblay", MAINTENANT).orElseThrow();

            assertThat(revision.fiche().version()).isEqualTo(1);
            assertThat(revision.fiche().contenu()).isEqualTo(nouveau);
            assertThat(revision.modification().auteur()).isEqualTo("inf.tremblay");
            assertThat(revision.modification().survenueA()).isEqualTo(MAINTENANT);
            assertThat(revision.modification().changements()).extracting(ChangementDeChamp::champ).containsExactly(
                    "numeroDeDossier", "langue", "preferences", "adresses", "personnesRessources", "identifiantsSources");
            assertThat(revision.modification().changements().get(1))
                    .isEqualTo(new ChangementDeChamp(ChangementDeChamp.LANGUE, null, "Français"));
            assertThat(revision.modification().changements().get(1).libelle()).isEqualTo("Langue");
        }

        @Test
        @DisplayName("enregistrer une fiche identique ne laisse aucune version vide")
        void sansChangement() {
            FicheUsager fiche = new FicheUsager(USAGER, GASPESIE, 3, contenu(List.of(), List.of()));

            assertThat(fiche.reviser(3, contenu(List.of(), List.of()), LIBELLE, "inf", MAINTENANT)).isEmpty();
        }

        @Test
        @DisplayName("une fiche révisée depuis son ouverture n'est pas écrasée sans le savoir")
        void concurrente() {
            FicheUsager fiche = new FicheUsager(USAGER, GASPESIE, 3, ContenuDeLaFiche.vide());

            assertThatThrownBy(() -> fiche.reviser(2, ContenuDeLaFiche.vide(), LIBELLE, "inf", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rechargez-la");
        }

        @Test
        @DisplayName("l'identité réécrite entre aussi à l'historique, champ par champ")
        void identite() {
            Usager.Identite avant = new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"), "Tremblay",
                    "Louise", LocalDate.of(1948, 3, 12), "418-555-0148", null);
            Usager.Identite apres = new Usager.Identite(new NumeroAssuranceMaladie("GAGR52110518"), "Gagnon",
                    "Lou", LocalDate.of(1948, 3, 13), null, "lou@example.test");

            assertThat(ChangementDeChamp.deLIdentite(avant, apres)).extracting(ChangementDeChamp::champ)
                    .containsExactly("nam", "nom", "prenom", "dateDeNaissance", "telephone", "courriel");
            assertThat(ChangementDeChamp.deLIdentite(avant, avant)).isEmpty();
        }

        @Test
        @DisplayName("un changement porte sur un champ connu, dont la valeur change")
        void changementValide() {
            assertThatThrownBy(() -> new ChangementDeChamp("inconnu", "a", "b")).hasMessageContaining("inconnu");
            assertThatThrownBy(() -> new ChangementDeChamp(null, "a", "b")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChangementDeChamp(ChangementDeChamp.NOM, "a", "a"))
                    .hasMessageContaining("valeur qui change");
            assertThat(ChangementDeChamp.LIBELLES.keySet()).first().isEqualTo(ChangementDeChamp.NAM);
        }

        @Test
        @DisplayName("une modification est imputable, datée, et porte au moins un changement")
        void modificationValide() {
            List<ChangementDeChamp> un = List.of(new ChangementDeChamp(ChangementDeChamp.NOM, "a", "b"));

            assertThatThrownBy(() -> new ModificationDeLaFiche(null, GASPESIE, "inf", MAINTENANT, un))
                    .hasMessageContaining("usager");
            assertThatThrownBy(() -> new ModificationDeLaFiche(USAGER, null, "inf", MAINTENANT, un))
                    .hasMessageContaining("usager");
            assertThatThrownBy(() -> new ModificationDeLaFiche(USAGER, GASPESIE, "inf", null, un))
                    .hasMessageContaining("usager");
            assertThatThrownBy(() -> new ModificationDeLaFiche(USAGER, GASPESIE, " ", MAINTENANT, un))
                    .hasMessageContaining("auteur");
            assertThatThrownBy(() -> new ModificationDeLaFiche(USAGER, GASPESIE, "inf", MAINTENANT, null))
                    .hasMessageContaining("au moins un changement");
        }

        @Test
        @DisplayName("une version a un rang à partir de 1")
        void version() {
            ModificationDeLaFiche modification = new ModificationDeLaFiche(USAGER, GASPESIE, "inf", MAINTENANT,
                    List.of(new ChangementDeChamp(ChangementDeChamp.NOM, "a", "b")));

            assertThat(new VersionDeLaFiche(1, modification).numero()).isOne();
            assertThatThrownBy(() -> new VersionDeLaFiche(0, modification)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VersionDeLaFiche(1, null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une fiche nomme son usager, son établissement et son contenu; sa version n'est jamais négative")
        void ficheValide() {
            assertThatThrownBy(() -> new FicheUsager(null, GASPESIE, 0, ContenuDeLaFiche.vide()))
                    .hasMessageContaining("nomme");
            assertThatThrownBy(() -> new FicheUsager(USAGER, null, 0, ContenuDeLaFiche.vide()))
                    .hasMessageContaining("nomme");
            assertThatThrownBy(() -> new FicheUsager(USAGER, GASPESIE, 0, null)).hasMessageContaining("nomme");
            assertThatThrownBy(() -> new FicheUsager(USAGER, GASPESIE, -1, ContenuDeLaFiche.vide()))
                    .hasMessageContaining("négative");
        }
    }

    @Nested
    @DisplayName("Critères de recherche (critère 3.3)")
    class Recherche {

        @Test
        @DisplayName("chaque critère se normalise à la façon dont il se compare")
        void normalisation() {
            CriteresDeRecherche criteres = new CriteresDeRecherche(Optional.of(" TREM "), Optional.of("Lou"),
                    Optional.of(LocalDate.of(1948, 3, 12)), Optional.of("trel 4803-1212"), Optional.of("d-1"),
                    Optional.of("Rue de la Mer"), Optional.of(" 77 "));

            assertThat(criteres.nom()).contains("trem");
            assertThat(criteres.prenom()).contains("lou");
            assertThat(criteres.nam()).contains("TREL48031212");
            assertThat(criteres.numeroDeDossier()).contains("D-1");
            assertThat(criteres.adresse()).contains("rue de la mer");
            assertThat(criteres.identifiantSource()).contains("77");
        }

        @Test
        @DisplayName("au moins un critère : sinon c'est la liste du registre")
        void auMoinsUn() {
            assertThatThrownBy(() -> new CriteresDeRecherche(Optional.of(" "), null, null, Optional.empty(), null,
                    null, null)).hasMessageContaining("au moins un critère");
            assertThat(new CriteresDeRecherche(null, null, Optional.of(LocalDate.of(1948, 3, 12)), null, null, null,
                    null).nom()).isEmpty();
        }
    }
}
