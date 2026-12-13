package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.dans;
import static ca.vinaitsolution.telesoin.persistance.DossierUsagerDuContratJpa.namNeuf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.CriteresDeRecherche;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.PersonneRessource;
import ca.vinaitsolution.telesoin.domain.usager.VersionDeLaFiche;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports de la fiche usager et de son historique (critères 3.2 à 3.4; US-601; ADR-0229), joué sur chaque
 * SGBD : une révision écrit d'un bloc l'en-tête, les listes et la version d'historique; la version refuse l'écrasement
 * d'une fiche révisée entre-temps, même quand la révision ne touche que les listes; la recherche cumule ses critères,
 * sans égard aux accents ni aux espaces du code postal, jokers échappés; rien ne franchit l'établissement.
 */
public interface ContratDeLaFicheUsager extends DossierUsagerDuContratJpa {

    DepotFichesUsager depotDesFichesUsager();

    DepotHistoriqueDeLaFiche depotDeLHistoriqueDeLaFiche();

    private DepotFichesUsager fiches() {
        return sousLaPortee(DepotFichesUsager.class, depotDesFichesUsager());
    }

    private DepotHistoriqueDeLaFiche historique() {
        return sousLaPortee(DepotHistoriqueDeLaFiche.class, depotDeLHistoriqueDeLaFiche());
    }

    /** Les valeurs de référentiel d'une fiche de cet établissement. */
    record Referentiels(IdentifiantValeur langue, IdentifiantValeur domicile, IdentifiantValeur lien,
                        IdentifiantValeur role, IdentifiantValeur systeme) {
    }

    private Referentiels referentiels(IdentifiantEtablissement ici) {
        return new Referentiels(valeur(ici, "langue"), valeur(ici, "type-d-adresse"),
                valeur(ici, "lien-avec-l-usager"), valeur(ici, "role-de-personne-ressource"),
                valeur(ici, "systeme-source"));
    }

    private static AdresseDeLUsager adresse(Referentiels valeurs, String civique, String municipalite,
                                            String codePostal, boolean prestation) {
        return new AdresseDeLUsager(valeurs.domicile(), civique, Optional.of("app. 2"), municipalite,
                Optional.of("QC"), Optional.ofNullable(codePostal), prestation, Optional.of("sonner deux fois"));
    }

    private static ContenuDeLaFiche contenu(Referentiels valeurs, String numero, List<AdresseDeLUsager> adresses,
                                            String source) {
        return new ContenuDeLaFiche(Optional.ofNullable(numero), Optional.of(valeurs.langue()),
                Optional.of("le matin"), adresses, List.of(new PersonneRessource("Lise Roy", valeurs.lien(),
                valeurs.role(), Optional.of("418-555-0100"), Optional.empty()), new PersonneRessource("Paul Roy",
                valeurs.lien(), valeurs.role(), Optional.empty(), Optional.of("paul@exemple.ca"))),
                source == null ? List.of() : List.of(new IdentifiantSource(valeurs.systeme(), source)));
    }

    private static FicheUsager.Revision revision(FicheUsager fiche, ContenuDeLaFiche nouveau, int minutes) {
        return fiche.reviser(fiche.version(), nouveau, valeur -> "libellé " + valeur.valeur(), "inf.roy", a(minutes))
                .orElseThrow();
    }

    private FicheUsager enregistree(IdentifiantEtablissement ici, IdentifiantUsager usager, ContenuDeLaFiche contenu) {
        FicheUsager.Revision premiere = revision(FicheUsager.vierge(usager, ici), contenu, 0);
        fiches().enregistrer(premiere);
        return premiere.fiche();
    }

    @Test
    @DisplayName("fiche : la première révision crée l'en-tête, les listes à leur rang et la version 1 de l'historique")
    default void premiereRevision() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Referentiels valeurs = referentiels(ici);
        IdentifiantUsager usager = usagerAuRegistre(ici, "Rita", "Gagnon");
        IdentifiantUsager sansFiche = usagerAuRegistre(ici, "Léo", "Côté");
        FicheUsager.Revision premiere = revision(FicheUsager.vierge(usager, ici), contenu(valeurs, "D-100",
                List.of(adresse(valeurs, "12 rue Principale", "Gaspé", "G4X 1A1", true),
                        adresse(valeurs, "3 rang Nord", "Percé", null, false)), "IC-100"), 0);

        fiches().enregistrer(premiere);

        assertThat(fiches().deLUsager(dans(ici), usager)).contains(premiere.fiche());
        assertThat(fiches().deCes(dans(ici), List.of(usager, sansFiche))).containsExactly(premiere.fiche());
        assertThat(fiches().deCes(dans(ici), List.of())).isEmpty();
        assertThat(fiches().deLUsager(dans(ici), sansFiche)).isEmpty();
        List<VersionDeLaFiche> versions = historique().deLUsager(dans(ici), usager);
        assertThat(versions).singleElement().satisfies(version -> {
            assertThat(version.numero()).isOne();
            assertThat(version.modification()).isEqualTo(premiere.modification());
        });
    }

    @Test
    @DisplayName("fiche : une révision des seules listes avance la version; une révision d'une version dépassée est refusée")
    default void revisionsSuccessives() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Referentiels valeurs = referentiels(ici);
        IdentifiantUsager usager = usagerAuRegistre(ici, "Rita", "Gagnon");
        FicheUsager premiere = enregistree(ici, usager, contenu(valeurs, "D-200",
                List.of(adresse(valeurs, "12 rue Principale", "Gaspé", "G4X 1A1", true)), "IC-200"));
        FicheUsager.Revision deuxieme = revision(premiere, contenu(valeurs, "D-200",
                List.of(adresse(valeurs, "8 rue du Quai", "Gaspé", "G4X 2B2", true)), null), 5);

        fiches().enregistrer(deuxieme);

        assertThat(deuxieme.fiche().version()).isEqualTo(2);
        assertThat(fiches().deLUsager(dans(ici), usager)).contains(deuxieme.fiche());
        assertThat(historique().deLUsager(dans(ici), usager)).extracting(VersionDeLaFiche::numero)
                .containsExactly(2, 1);
        assertThat(historique().deLUsager(dans(ici), usager).get(0).modification())
                .as("les changements, dans l'ordre où la fiche présente ses champs")
                .isEqualTo(deuxieme.modification());

        FicheUsager.Revision depassee = revision(premiere, contenu(valeurs, "D-201", List.of(), null), 9);
        assertThatThrownBy(() -> fiches().enregistrer(depassee)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("modifiée par quelqu'un d'autre");
        FicheUsager.Revision recreee = revision(FicheUsager.vierge(usager, ici), contenu(valeurs, null, List.of(),
                null), 9);
        assertThatThrownBy(() -> fiches().enregistrer(recreee)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("modifiée par quelqu'un d'autre");
        assertThat(fiches().deLUsager(dans(ici), usager)).contains(deuxieme.fiche());
        assertThat(historique().deLUsager(dans(ici), usager)).hasSize(2);
    }

    @Test
    @DisplayName("fiche : le numéro de dossier et l'identifiant source désignent leur porteur dans l'établissement")
    default void porteurs() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Referentiels valeurs = referentiels(ici);
        IdentifiantUsager usager = usagerAuRegistre(ici, "Rita", "Gagnon");
        enregistree(ici, usager, contenu(valeurs, "D-300", List.of(), "IC-300"));

        assertThat(fiches().porteurDuNumeroDeDossier(dans(ici), "D-300")).contains(usager);
        assertThat(fiches().porteurDuNumeroDeDossier(dans(ici), "D-301")).isEmpty();
        assertThat(fiches().porteurDeLIdentifiant(dans(ici), new IdentifiantSource(valeurs.systeme(), "IC-300")))
                .contains(usager);
        assertThat(fiches().porteurDeLIdentifiant(dans(ici), new IdentifiantSource(valeurs.systeme(), "IC-301")))
                .isEmpty();
        assertThat(fiches().porteurDeLIdentifiant(dans(ici), new IdentifiantSource(valeurs.langue(), "IC-300")))
                .isEmpty();
    }

    private static CriteresDeRecherche par(String nom, String prenom, LocalDate naissance, String nam,
                                           String dossier, String adresse, String source) {
        return new CriteresDeRecherche(Optional.ofNullable(nom), Optional.ofNullable(prenom),
                Optional.ofNullable(naissance), Optional.ofNullable(nam), Optional.ofNullable(dossier),
                Optional.ofNullable(adresse), Optional.ofNullable(source));
    }

    private List<IdentifiantUsager> trouves(IdentifiantEtablissement ici, CriteresDeRecherche criteres) {
        return fiches().rechercher(dans(ici), criteres, new Pagination(0, 50)).elements();
    }

    @Test
    @DisplayName("recherche : chaque critère, seul ou cumulé, par le début, sans égard aux accents, jokers échappés")
    default void rechercheParCritere() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Referentiels valeurs = referentiels(ici);
        String nam = namNeuf();
        IdentifiantUsager belanger = usagerNomme(ici, "Émile", "Bélanger", LocalDate.of(1941, 3, 4), nam);
        IdentifiantUsager bedard = usagerNomme(ici, "Rita", "Bédard", LocalDate.of(1950, 6, 7), namNeuf());
        IdentifiantUsager tremblay = usagerNomme(ici, "Rita", "Tremblay_%", LocalDate.of(1950, 6, 7), namNeuf());
        enregistree(ici, belanger, contenu(valeurs, "D-400", List.of(adresse(valeurs, "12 rue Élise", "Gaspé",
                "G4X 1A1", true)), "IC-400"));

        assertThat(trouves(ici, par("belanger", null, null, null, null, null, null))).containsExactly(belanger);
        assertThat(trouves(ici, par("BE", null, null, null, null, null, null))).containsExactly(bedard, belanger);
        assertThat(trouves(ici, par(null, "emile", null, null, null, null, null))).containsExactly(belanger);
        assertThat(trouves(ici, par(null, "rita", LocalDate.of(1950, 6, 7), null, null, null, null)))
                .containsExactly(bedard, tremblay);
        assertThat(trouves(ici, par(null, null, null, nam, null, null, null))).containsExactly(belanger);
        assertThat(trouves(ici, par(null, null, null, null, "d-400", null, null))).containsExactly(belanger);
        assertThat(trouves(ici, par(null, null, null, null, null, "12 rue elise", null))).containsExactly(belanger);
        assertThat(trouves(ici, par(null, null, null, null, null, "gaspe", null))).containsExactly(belanger);
        assertThat(trouves(ici, par(null, null, null, null, null, "g4x1", null))).containsExactly(belanger);
        assertThat(trouves(ici, par(null, null, null, null, null, null, "IC-400"))).containsExactly(belanger);
        assertThat(trouves(ici, par("tremblay_", null, null, null, null, null, null))).containsExactly(tremblay);
        assertThat(trouves(ici, par("b%", null, null, null, null, null, null))).isEmpty();
        assertThat(trouves(ici, par("bel", "rita", null, null, null, null, null))).isEmpty();
        assertThat(trouves(ici, par(null, null, null, null, "D-401", null, null))).isEmpty();
    }

    @Test
    @DisplayName("recherche : paginée par nom, prénom puis identifiant, avec le total de tous les trouvés")
    default void recherchePaginee() {
        IdentifiantEtablissement ici = etablissementNeuf();
        LocalDate naissance = LocalDate.of(1944, 2, 2);
        IdentifiantUsager carl = usagerNomme(ici, "Carl", "Roy", naissance, namNeuf());
        IdentifiantUsager anne = usagerNomme(ici, "Anne", "Roy", naissance, namNeuf());
        IdentifiantUsager bob = usagerNomme(ici, "Bob", "Boucher", naissance, namNeuf());
        CriteresDeRecherche criteres = par(null, null, naissance, null, null, null, null);

        Page<IdentifiantUsager> premiere = fiches().rechercher(dans(ici), criteres, new Pagination(0, 2));
        Page<IdentifiantUsager> seconde = fiches().rechercher(dans(ici), criteres, new Pagination(1, 2));

        assertThat(premiere.elements()).containsExactly(bob, anne);
        assertThat(premiere.total()).isEqualTo(3);
        assertThat(seconde.elements()).containsExactly(carl);
        assertThat(seconde.numeroPage()).isOne();
        assertThat(seconde.taillePage()).isEqualTo(2);
    }

    @Test
    @DisplayName("fiche : rien ne franchit l'établissement — fiche, historique, porteurs, recherche")
    default void rienNeFranchitLEtablissement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        Referentiels valeurs = referentiels(ici);
        IdentifiantUsager usager = usagerAuRegistre(ici, "Rita", "Gagnon");
        enregistree(ici, usager, contenu(valeurs, "D-500", List.of(adresse(valeurs, "12 rue Principale", "Gaspé",
                "G4X 1A1", true)), "IC-500"));

        assertThat(fiches().deLUsager(dans(ailleurs), usager)).isEmpty();
        assertThat(fiches().deCes(dans(ailleurs), List.of(usager))).isEmpty();
        assertThat(historique().deLUsager(dans(ailleurs), usager)).isEmpty();
        assertThat(fiches().porteurDuNumeroDeDossier(dans(ailleurs), "D-500")).isEmpty();
        assertThat(fiches().porteurDeLIdentifiant(dans(ailleurs), new IdentifiantSource(valeurs.systeme(),
                "IC-500"))).isEmpty();
        assertThat(trouves(ailleurs, par("gagnon", null, null, null, null, null, null))).isEmpty();
        assertThat(trouves(ailleurs, par(null, null, null, null, "D-500", null, null))).isEmpty();
        assertThat(fiches().rechercher(dans(ailleurs), par("gagnon", null, null, null, null, null, null),
                new Pagination(0, 10)).total()).isZero();
    }
}
