package ca.vinaitsolution.telesoin.application.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.analytique.ActivationAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DonneesDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PointAForer;
import ca.vinaitsolution.telesoin.domain.analytique.PointDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ValeurDeFiltre;
import ca.vinaitsolution.telesoin.domain.analytique.TableauDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.TuileDeTableau;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Tableaux de bord graphiques : composer, enregistrer, partager, rafraîchir (critère 11.3, ADR-0139)")
class TableauxDeBordTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantEtablissement AILLEURS = new IdentifiantEtablissement("SQ-AT");
    private static final Instant T0 = Instant.parse("2026-11-26T14:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(T0, ZoneOffset.UTC);
    private static final DefinitionDeGraphique PAR_ETAT = new DefinitionDeGraphique("demandes",
            TypeDeGraphique.BARRES, MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("etat"), List.of());

    private static ContexteAutorisation qui(String utilisateur, IdentifiantEtablissement ici, String... permissions) {
        return new ContexteAutorisation(utilisateur, ici, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE), Set.of(permissions));
    }

    private static ContexteAutorisation pilote(String utilisateur) {
        return qui(utilisateur, ICI, ConstruireDesRapportsAnalytiques.PERMISSION, DroitsDuConstructeur.PARTAGER);
    }

    private static TableauDeBord.Contenu contenu(String nom, PorteeDuPartage partage, DefinitionDeGraphique graphique) {
        return new TableauDeBord.Contenu(nom, List.of(new TuileDeTableau("Demandes par état", graphique)), partage);
    }

    @Nested
    @DisplayName("Composer un graphique")
    class Composer {

        private final DoublesAnalytiques.Lecteur lecteur = new DoublesAnalytiques.Lecteur();
        private final DoublesAnalytiques.Agregateur agregateur = new DoublesAnalytiques.Agregateur();
        private final DoublesAnalytiques.Activations activations = new DoublesAnalytiques.Activations().tout(ICI);
        private final ComposerDesGraphiquesAnalytiques graphiques = new ComposerDesGraphiquesAnalytiques(lecteur,
                agregateur, activations);

        @Test
        @DisplayName("le graphique lit l'établissement de l'appelant, sur la requête vérifiée par le dictionnaire")
        void composer() {
            agregateur.points.add(PointDeGraphique.de(new Cellule.Texte("RECUE"), BigDecimal.TEN));
            DonneesDeGraphique donnees = graphiques.composer(pilote("louise"), PAR_ETAT);
            assertThat(donnees.type()).isEqualTo(TypeDeGraphique.BARRES);
            assertThat(donnees.points()).extracting(PointDeGraphique::etiquette)
                    .containsExactly(new Cellule.Texte("RECUE"));
            assertThat(agregateur.etablissement).isEqualTo(ICI);
            assertThat(agregateur.derniere.colonneRegroupee()).hasValueSatisfying(c -> assertThat(c.nom())
                    .isEqualTo("etat"));
        }

        @Test
        @DisplayName("une colonne hors du dictionnaire est refusée avant toute lecture")
        void listeBlanche() {
            assertThatThrownBy(() -> graphiques.composer(pilote("louise"), new DefinitionDeGraphique("demandes",
                    TypeDeGraphique.BARRES, MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("usager_id"),
                    List.of()))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager_id");
            assertThat(agregateur.derniere).isNull();
        }

        @Test
        @DisplayName("sans la permission de construire, ou sans le constructeur activé, rien ne se lit")
        void droits() {
            assertThatThrownBy(() -> graphiques.composer(qui("lea", ICI), PAR_ETAT)).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining(ConstruireDesRapportsAnalytiques.PERMISSION);
            activations.parEtablissement.put(ICI, new ActivationAnalytique(true, true, false));
            assertThatThrownBy(() -> graphiques.composer(pilote("louise"), PAR_ETAT)).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining(ActivationAnalytique.CONSTRUCTEUR);
            assertThat(agregateur.derniere).isNull();
        }
    }

    @Nested
    @DisplayName("US-618 : détail d'un point de tuile (critère 11.2)")
    class Forer {

        private final DoublesAnalytiques.Lecteur lecteur = new DoublesAnalytiques.Lecteur();
        private final DoublesAnalytiques.Activations activations = new DoublesAnalytiques.Activations().tout(ICI);
        private final ForerUneTuile forer = new ForerUneTuile(lecteur, activations);

        @Test
        @DisplayName("lit, dans l'établissement de l'appelant, les lignes de la vue qui composent le point")
        void detail() {
            ResultatAnalytique lu = forer.detail(pilote("louise"), PAR_ETAT, new PointAForer("RECUE", false, false));

            assertThat(lecteur.etablissement).isEqualTo(ICI);
            assertThat(lecteur.page).isEqualTo(PageDeLecture.premieres(ConstruireDesRapportsAnalytiques.APERCU));
            assertThat(lecteur.derniere.compter()).isFalse();
            assertThat(lecteur.derniere.filtres()).singleElement().satisfies(filtre -> {
                assertThat(filtre.colonne().nom()).isEqualTo("etat");
                assertThat(filtre.valeur()).isEqualTo(new ValeurDeFiltre.Texte("RECUE"));
            });
            assertThat(lu.entetes()).containsExactly("etablissement", "etat", "heures");
            assertThat(lu.lignes()).singleElement().satisfies(ligne -> assertThat(ligne.getFirst())
                    .isEqualTo(new Cellule.Texte(ICI.code())));
        }

        @Test
        @DisplayName("mêmes droits que la tuile : sans la permission de construire ou sans activation, rien ne se lit")
        void droits() {
            PointAForer point = new PointAForer("RECUE", false, false);
            assertThatThrownBy(() -> forer.detail(qui("lea", ICI), PAR_ETAT, point)).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining(ConstruireDesRapportsAnalytiques.PERMISSION);
            assertThatThrownBy(() -> forer.detail(pilote("louise"), new DefinitionDeGraphique("demandes",
                    TypeDeGraphique.BARRES, MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("usager_id"),
                    List.of()), point)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager_id");
            activations.parEtablissement.put(ICI, new ActivationAnalytique(true, true, false));
            assertThatThrownBy(() -> forer.detail(pilote("louise"), PAR_ETAT, point)).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining(ActivationAnalytique.CONSTRUCTEUR);
            assertThat(lecteur.derniere).isNull();
        }
    }

    @Nested
    @DisplayName("Tableaux enregistrés")
    class Enregistres {

        private final DoublesAnalytiques.Lecteur lecteur = new DoublesAnalytiques.Lecteur();
        private final DoublesAnalytiques.Activations activations = new DoublesAnalytiques.Activations().tout(ICI)
                .tout(AILLEURS);
        private final DoublesAnalytiques.Tableaux depot = new DoublesAnalytiques.Tableaux();
        private final GererLesTableauxDeBord tableaux = new GererLesTableauxDeBord(depot, lecteur, activations, HORLOGE,
                UUID::randomUUID);

        @Test
        @DisplayName("l'auteur enregistre, liste, modifie et supprime son tableau, daté par l'horloge")
        void cycleDeVie() {
            TableauDeBord tableau = tableaux.enregistrer(pilote("louise"), contenu(" Suivi ", null, PAR_ETAT));
            assertThat(tableau.nom()).isEqualTo("Suivi");
            assertThat(tableau.creeA()).isEqualTo(T0);
            assertThat(tableau.etablissement()).isEqualTo(ICI);
            assertThat(tableau.proprietaire()).isEqualTo("louise");
            assertThat(tableaux.lister(pilote("louise"))).containsExactly(tableau);
            TableauDeBord modifie = tableaux.modifier(pilote("louise"), tableau.identifiant().toString(),
                    contenu("Suivi mensuel", PorteeDuPartage.ETABLISSEMENT, PAR_ETAT));
            assertThat(modifie.nom()).isEqualTo("Suivi mensuel");
            assertThat(modifie.estPartage()).isTrue();
            tableaux.supprimer(pilote("louise"), tableau.identifiant().toString());
            assertThat(depot.tous).isEmpty();
        }

        @Test
        @DisplayName("une tuile qui ne se lirait pas ne s'enregistre pas")
        void tuileVerifiee() {
            DefinitionDeGraphique horsDictionnaire = new DefinitionDeGraphique("usagers", TypeDeGraphique.INDICATEUR,
                    MesureDeGraphique.compte(), null, List.of());
            assertThatThrownBy(() -> tableaux.enregistrer(pilote("louise"), contenu("Suivi", null, horsDictionnaire)))
                    .hasMessageContaining("Aucune vue analytique « usagers »");
            TableauDeBord tableau = tableaux.enregistrer(pilote("louise"), contenu("Suivi", null, PAR_ETAT));
            assertThatThrownBy(() -> tableaux.modifier(pilote("louise"), tableau.identifiant().toString(),
                    contenu("Suivi", null, horsDictionnaire))).hasMessageContaining("usagers");
            assertThat(depot.tous.get(tableau.identifiant()).tuiles().getFirst().graphique()).isEqualTo(PAR_ETAT);
        }

        @Test
        @DisplayName("un nom ne sert qu'une fois par auteur, sauf au tableau qui le porte")
        void nomUnique() {
            TableauDeBord tableau = tableaux.enregistrer(pilote("louise"), contenu("Suivi", null, PAR_ETAT));
            assertThatThrownBy(() -> tableaux.enregistrer(pilote("louise"), contenu("Suivi", null, PAR_ETAT)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Vous avez déjà un tableau de bord nommé « Suivi ».");
            assertThat(tableaux.modifier(pilote("louise"), tableau.identifiant().toString(),
                    contenu("Suivi", null, PAR_ETAT)).nom()).isEqualTo("Suivi");
            assertThat(tableaux.enregistrer(pilote("marc"), contenu("Suivi", null, PAR_ETAT)).proprietaire())
                    .isEqualTo("marc");
        }

        @Test
        @DisplayName("partager à l'établissement exige le droit de partage; garder pour soi ne l'exige pas")
        void partage() {
            ContexteAutorisation sansPartage = qui("eve", ICI, ConstruireDesRapportsAnalytiques.PERMISSION);
            assertThatThrownBy(() -> tableaux.enregistrer(sansPartage, contenu("Suivi", PorteeDuPartage.ETABLISSEMENT,
                    PAR_ETAT))).isInstanceOf(AccesRefuse.class).hasMessageContaining(DroitsDuConstructeur.PARTAGER);
            assertThat(tableaux.enregistrer(sansPartage, contenu("Suivi", PorteeDuPartage.PERSONNELLE, PAR_ETAT))
                    .estPartage()).isFalse();
        }

        @Test
        @DisplayName("un tableau partagé se voit de tous, ne se modifie ni ne se supprime que par son auteur")
        void partageSansCession() {
            TableauDeBord partage = tableaux.enregistrer(pilote("louise"),
                    contenu("Commun", PorteeDuPartage.ETABLISSEMENT, PAR_ETAT));
            TableauDeBord personnel = tableaux.enregistrer(pilote("louise"), contenu("Mien", null, PAR_ETAT));
            assertThat(tableaux.lister(pilote("marc"))).containsExactly(partage);
            assertThatThrownBy(() -> tableaux.supprimer(pilote("marc"), partage.identifiant().toString()))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("Seule la personne");
            assertThatThrownBy(() -> tableaux.modifier(pilote("marc"), partage.identifiant().toString(),
                    contenu("Pris", null, PAR_ETAT))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> tableaux.supprimer(pilote("marc"), personnel.identifiant().toString()))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("introuvable");
            assertThat(depot.tous).hasSize(2);
        }

        @Test
        @DisplayName("un tableau d'un autre établissement, ou un identifiant mal formé, est introuvable")
        void cloisonnement() {
            TableauDeBord ici = tableaux.enregistrer(pilote("louise"), contenu("Commun", PorteeDuPartage.ETABLISSEMENT,
                    PAR_ETAT));
            ContexteAutorisation voisine = qui("louise", AILLEURS, ConstruireDesRapportsAnalytiques.PERMISSION);
            assertThat(tableaux.lister(voisine)).isEmpty();
            assertThatThrownBy(() -> tableaux.supprimer(voisine, ici.identifiant().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> tableaux.supprimer(pilote("louise"), "pas-un-uuid"))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessage("Tableau de bord introuvable : pas-un-uuid");
            assertThatThrownBy(() -> tableaux.supprimer(pilote("louise"), null))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("lister, enregistrer et supprimer exigent la permission et le constructeur activé")
        void droits() {
            assertThatThrownBy(() -> tableaux.lister(qui("lea", ICI))).isInstanceOf(AccesRefuse.class);
            activations.parEtablissement.put(ICI, new ActivationAnalytique(false, false, false));
            assertThatThrownBy(() -> tableaux.lister(pilote("louise"))).hasMessageContaining(ActivationAnalytique.CONSTRUCTEUR);
            assertThatThrownBy(() -> tableaux.enregistrer(pilote("louise"), contenu("Suivi", null, PAR_ETAT)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> tableaux.supprimer(pilote("louise"), UUID.randomUUID().toString()))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(depot.tous).isEmpty();
        }
    }
}
