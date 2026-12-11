package ca.vinaitsolution.telesoin.application.rapport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.FonctionnaliteNonOfferte;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.domain.rapport.AffichageDuRapport;
import ca.vinaitsolution.telesoin.domain.rapport.CatalogueDesDetails;
import ca.vinaitsolution.telesoin.domain.rapport.DepotRapports;
import ca.vinaitsolution.telesoin.domain.rapport.DepotVuesEnregistrees;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.DetailsDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.DictionnaireDeDonnees;
import ca.vinaitsolution.telesoin.domain.rapport.FiltreDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.domain.rapport.Rapport;
import ca.vinaitsolution.telesoin.domain.rapport.SensDuTri;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import ca.vinaitsolution.telesoin.domain.rapport.TriDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.domain.rapport.VueEnregistree;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critères 11.2 et 11.3 du Devis (ADR-0034) : rapport filtré et trié, vues enregistrées et partagées sous
 * permission, détail nominatif borné à la portée d'équipe, dictionnaire de données.
 */
@DisplayName("Rapports : filtres, vues, détail et dictionnaire (critères 11.2 et 11.3)")
class VuesEtDetailDesRapportsTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("CISSS-GASPESIE");
    private static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");
    private static final PortefeuilleRapport PERIODE = PortefeuilleRapport.derniersJours(30, MAINTENANT);
    private static final IdentifiantEquipe EST = new IdentifiantEquipe(UUID.fromString("00000000-0000-4000-8000-0000000000e1"));
    private static final IdentifiantEquipe SUD = new IdentifiantEquipe(UUID.fromString("00000000-0000-4000-8000-0000000000e2"));
    private static final IdentifiantEquipe DISSOUTE = new IdentifiantEquipe(UUID.fromString("00000000-0000-4000-8000-0000000000e3"));
    private static final List<String> PILOTAGE = List.of("rapports.rapports.consulter", "rapports.rapports.produire",
            "rapports.vues.partager", "rapports.detail.consulter", "demandes.demandes.consulter",
            "rapports.dictionnaire.consulter", "telesurveillance.alertes.consulter", "objets-connectes.parc.consulter");
    private static final ModulesOfferts TOUS_LES_MODULES = (contexte, module) -> true;
    private static final List<String> EXTRACTION = List.of("rapports.rapports.consulter", "rapports.rapports.produire",
            "rapports.dictionnaire.consulter");

    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final VuesEnMemoire vues = new VuesEnMemoire();
    private final DetailEnMemoire detail = new DetailEnMemoire(DetailsDesRapports.DELAIS_DES_DEMANDES);
    private final DetailEnMemoire alertes = new DetailEnMemoire(DetailsDesRapports.ALERTES);
    private final DetailEnMemoire parc = new DetailEnMemoire(DetailsDesRapports.PARC);
    private final CatalogueDesDetails details = new CatalogueDesDetails(List.of(detail, alertes, parc));
    private GererLesVuesEnregistrees gerer;
    private ForerUnIndicateur forer;
    private IdentifiantUsager louise;

    @BeforeEach
    void preparer() {
        organisation.enregistrerEquipe(Equipe.constituer(EST, ICI, "CLSC-EST", "Soutien à domicile Est",
                Set.of("pilote", "collegue")));
        organisation.enregistrerEquipe(Equipe.constituer(SUD, ICI, "CLSC-SUD", "Soutien à domicile Sud",
                Set.of("voisine")));
        Equipe dissoute = Equipe.constituer(DISSOUTE, ICI, "CLSC-SUD", "Ancienne équipe", Set.of("pilote"));
        dissoute.desactiver();
        organisation.enregistrerEquipe(dissoute);
        AtomicLong compteur = new AtomicLong();
        gerer = new GererLesVuesEnregistrees(vues, organisation, Clock.fixed(MAINTENANT, ZoneOffset.UTC),
                () -> new UUID(0xF, compteur.incrementAndGet()));
        forer = new ForerUnIndicateur(details, organisation, usagers,
                new OffreDesRapports(TOUS_LES_MODULES, (contexte, fonctionnalite) -> true));
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"), "Tremblay",
                "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE, MAINTENANT,
                "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
    }

    private static ContexteAutorisation en(String utilisateur, List<String> permissions) {
        return new ContexteAutorisation(utilisateur, ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE), Set.copyOf(permissions));
    }

    private static VueEnregistree.Parametres parametres(String nom) {
        return new VueEnregistree.Parametres(nom, TypeRapport.DELAIS_DES_DEMANDES, 90, null,
                new AffichageDuRapport(List.of(new FiltreDeColonne("service", OperateurDeFiltre.CONTIENT, "soins")),
                        Optional.of(new TriDeColonne("mediane_heures", SensDuTri.DECROISSANT))));
    }

    @Nested
    @DisplayName("Rapport filtré et trié")
    class Production {

    /** Tous les modules facultatifs offerts : ces essais portent sur autre chose que le catalogue. */
    private static final ModulesOfferts TOUS_OFFERTS = (contexte, module) -> true;


        private final DepotRapports depot = (contexte, type, portefeuille) -> new Rapport(type, portefeuille, List.of(
                List.of("OXYMETRE", "EN_STOCK", "3", "0"), List.of("BALANCE", "ATTRIBUE", "12", "1")), MAINTENANT);

        @Test
        @DisplayName("applique filtres et tri aux lignes du rapport, sous la permission de produire")
        void filtreEtTrie() {
            ProduireUnRapport produire = new ProduireUnRapport(depot, TOUS_OFFERTS, (contexte, fonctionnalite) -> true, details);
            AffichageDuRapport affichage = new AffichageDuRapport(List.of(),
                    Optional.of(new TriDeColonne("nombre", SensDuTri.DECROISSANT)));

            Rapport rapport = produire.executer(en("pilote", PILOTAGE), TypeRapport.PARC, PERIODE, affichage);

            assertThat(rapport.lignes()).extracting(ligne -> ligne.get(0)).containsExactly("BALANCE", "OXYMETRE");
            assertThatThrownBy(() -> produire.executer(en("x", List.of()), TypeRapport.PARC, PERIODE, affichage))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("refuse une colonne inconnue avant de lire quoi que ce soit")
        void colonneInconnue() {
            List<TypeRapport> lus = new ArrayList<>();
            ProduireUnRapport produire = new ProduireUnRapport((contexte, type, portefeuille) -> {
                lus.add(type);
                return depot.produire(contexte, type, portefeuille);
            }, TOUS_OFFERTS, (contexte, fonctionnalite) -> true, details);

            assertThatThrownBy(() -> produire.executer(en("pilote", PILOTAGE), TypeRapport.PARC, PERIODE,
                    new AffichageDuRapport(List.of(new FiltreDeColonne("usager_id", OperateurDeFiltre.EGAL, "x")),
                            Optional.empty()))).isInstanceOf(RegleMetierViolee.class);
            assertThat(lus).isEmpty();
        }

        @Test
        @DisplayName("le catalogue n'annonce le détail qu'à qui peut l'ouvrir")
        void catalogueEtDetail() {
            ProduireUnRapport produire = new ProduireUnRapport(depot, TOUS_OFFERTS, (contexte, fonctionnalite) -> true, details);

            assertThat(produire.catalogue(en("pilote", PILOTAGE)))
                    .filteredOn(vue -> vue.code().equals("delais_des_demandes")).singleElement()
                    .satisfies(vue -> assertThat(vue.dimensionsDuDetail()).containsExactly("service", "territoire",
                            "intervalle"));
            assertThat(produire.catalogue(en("pilote", PILOTAGE)))
                    .filteredOn(vue -> vue.code().equals("parc")).singleElement()
                    .satisfies(vue -> assertThat(vue.dimensionsDuDetail()).containsExactly("famille", "etat"));
            assertThat(produire.catalogue(en("analyste", EXTRACTION)))
                    .allSatisfy(vue -> assertThat(vue.dimensionsDuDetail()).isEmpty());
        }

        @Test
        @DisplayName("US-618 : le détail d'un rapport inscrit n'est annoncé qu'avec le droit de ses données")
        void catalogueEtDroitDesDonnees() {
            ProduireUnRapport produire = new ProduireUnRapport(depot, TOUS_OFFERTS, (contexte, fonctionnalite) -> true,
                    details);
            List<String> sansAlertes = PILOTAGE.stream()
                    .filter(permission -> !permission.equals("telesurveillance.alertes.consulter")).toList();

            assertThat(produire.catalogue(en("pilote", PILOTAGE)))
                    .filteredOn(vue -> vue.code().equals("alertes")).singleElement()
                    .satisfies(vue -> assertThat(vue.dimensionsDuDetail()).containsExactly("niveau"));
            assertThat(produire.catalogue(en("pilote", sansAlertes)))
                    .filteredOn(vue -> vue.code().equals("alertes")).singleElement()
                    .satisfies(vue -> assertThat(vue.dimensionsDuDetail()).isEmpty());
            assertThat(produire.catalogue(en("pilote", PILOTAGE)))
                    .filteredOn(vue -> vue.code().equals("utilisation")).singleElement()
                    .satisfies(vue -> assertThat(vue.dimensionsDuDetail()).isEmpty());
        }
    }

    @Nested
    @DisplayName("Vues enregistrées")
    class Vues {

        @Test
        @DisplayName("chacun enregistre ses vues et les retrouve; un nom ne sert qu'une fois par auteur")
        void enregistrer() {
            GererLesVuesEnregistrees.VueDeVue vue = gerer.enregistrer(en("pilote", PILOTAGE), parametres("Attente"),
                    VueEnregistree.Partage.personnel());

            assertThat(vue.mienne()).isTrue();
            assertThat(vue.codeRapport()).isEqualTo("delais_des_demandes");
            assertThat(vue.titreRapport()).isEqualTo(TypeRapport.DELAIS_DES_DEMANDES.titre());
            assertThat(vue.triColonne()).isEqualTo("mediane_heures");
            assertThat(vue.triSens()).isEqualTo("DECROISSANT");
            assertThat(vue.filtres()).hasSize(1);
            assertThat(vue.partage()).isEqualTo("PERSONNELLE");
            assertThat(vue.equipe()).isNull();
            assertThat(vue.modifieeA()).isEqualTo(MAINTENANT);
            assertThat(gerer.lister(en("pilote", PILOTAGE))).extracting(GererLesVuesEnregistrees.VueDeVue::nom)
                    .containsExactly("Attente");
            assertThat(gerer.lister(en("collegue", PILOTAGE))).isEmpty();
            assertThatThrownBy(() -> gerer.enregistrer(en("pilote", PILOTAGE), parametres("Attente"),
                    VueEnregistree.Partage.personnel())).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà une vue");
            // Un autre auteur peut reprendre le même nom.
            gerer.enregistrer(en("collegue", PILOTAGE), parametres("Attente"), VueEnregistree.Partage.personnel());
        }

        @Test
        @DisplayName("une vue sans tri se lit sans colonne ni sens de tri")
        void sansTri() {
            GererLesVuesEnregistrees.VueDeVue vue = gerer.enregistrer(en("pilote", PILOTAGE),
                    new VueEnregistree.Parametres("Parc", TypeRapport.PARC, 7, null, null),
                    VueEnregistree.Partage.personnel());

            assertThat(vue.triColonne()).isNull();
            assertThat(vue.triSens()).isNull();
        }

        @Test
        @DisplayName("partager exige la permission de partager; à une équipe, seulement l'une de ses équipes actives")
        void partager() {
            VueEnregistree.Partage aLEst = new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, EST);

            assertThatThrownBy(() -> gerer.enregistrer(en("analyste", EXTRACTION), parametres("A"), aLEst))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.enregistrer(en("pilote", PILOTAGE), parametres("B"),
                    new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, SUD))).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("vos équipes actives");
            assertThatThrownBy(() -> gerer.enregistrer(en("pilote", PILOTAGE), parametres("C"),
                    new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, DISSOUTE))).isInstanceOf(AccesRefuse.class);

            GererLesVuesEnregistrees.VueDeVue partagee = gerer.enregistrer(en("pilote", PILOTAGE), parametres("D"), aLEst);

            assertThat(partagee.libelleEquipe()).isEqualTo("Soutien à domicile Est");
            assertThat(gerer.lister(en("collegue", PILOTAGE))).singleElement()
                    .satisfies(vue -> assertThat(vue.mienne()).isFalse());
            assertThat(gerer.lister(en("voisine", PILOTAGE))).isEmpty();
        }

        @Test
        @DisplayName("une vue partagée à l'établissement se voit de tous, ne se modifie et ne se supprime que par son auteur")
        void partageDEtablissement() {
            GererLesVuesEnregistrees.VueDeVue vue = gerer.enregistrer(en("pilote", PILOTAGE), parametres("Commune"),
                    new VueEnregistree.Partage(PorteeDuPartage.ETABLISSEMENT, null));

            assertThat(gerer.lister(en("voisine", EXTRACTION))).hasSize(1);
            assertThatThrownBy(() -> gerer.modifier(en("voisine", PILOTAGE), vue.identifiant(), parametres("X"),
                    VueEnregistree.Partage.personnel())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.supprimer(en("voisine", PILOTAGE), vue.identifiant()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("l'auteur modifie et supprime sa vue; une vue qu'on ne voit pas est introuvable")
        void modifierEtSupprimer() {
            GererLesVuesEnregistrees.VueDeVue vue = gerer.enregistrer(en("pilote", PILOTAGE), parametres("Avant"),
                    VueEnregistree.Partage.personnel());
            gerer.enregistrer(en("pilote", PILOTAGE), parametres("Autre"), VueEnregistree.Partage.personnel());

            GererLesVuesEnregistrees.VueDeVue modifiee = gerer.modifier(en("pilote", PILOTAGE), vue.identifiant(),
                    parametres("Après"), new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, EST));

            assertThat(modifiee.nom()).isEqualTo("Après");
            assertThat(modifiee.equipe()).isEqualTo(EST.toString());
            assertThatThrownBy(() -> gerer.modifier(en("pilote", PILOTAGE), vue.identifiant(), parametres("Autre"),
                    VueEnregistree.Partage.personnel())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gerer.modifier(en("voisine", PILOTAGE), vue.identifiant(), parametres("Y"),
                    VueEnregistree.Partage.personnel())).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.supprimer(en("pilote", PILOTAGE), "pas-un-identifiant"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.supprimer(en("pilote", PILOTAGE), UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);

            gerer.supprimer(en("pilote", PILOTAGE), vue.identifiant());

            assertThat(gerer.lister(en("pilote", PILOTAGE))).extracting(GererLesVuesEnregistrees.VueDeVue::nom)
                    .containsExactly("Autre");
        }

        @Test
        @DisplayName("l'auteur qui a quitté l'équipe voit encore sa vue, nommée par l'équipe qu'elle vise")
        void auteurSortiDeLEquipe() {
            GererLesVuesEnregistrees.VueDeVue vue = gerer.enregistrer(en("pilote", PILOTAGE), parametres("Est"),
                    new VueEnregistree.Partage(PorteeDuPartage.EQUIPE, EST));
            organisation.enregistrerEquipe(Equipe.constituer(EST, ICI, "CLSC-EST", "Soutien à domicile Est",
                    Set.of("collegue")));

            assertThat(gerer.lister(en("pilote", PILOTAGE))).singleElement()
                    .satisfies(lue -> assertThat(lue.libelleEquipe()).isEqualTo("Soutien à domicile Est"));
            vues.equipeRetiree(vue.identifiant());
            assertThat(gerer.lister(en("pilote", PILOTAGE))).singleElement()
                    .satisfies(lue -> assertThat(lue.libelleEquipe()).isEqualTo("Équipe retirée"));
        }

        @Test
        @DisplayName("lister exige la consultation des rapports; enregistrer et supprimer, la production")
        void permissions() {
            assertThatThrownBy(() -> gerer.lister(en("x", List.of()))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.enregistrer(en("x", List.of("rapports.rapports.consulter")),
                    parametres("V"), VueEnregistree.Partage.personnel())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.supprimer(en("x", List.of("rapports.rapports.consulter")),
                    UUID.randomUUID().toString())).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Accès au détail")
    class Detail {

        private final Map<String, String> ligne = Map.of("service", "Soins infirmiers", "territoire", "GASPE",
                "intervalle", "RECEPTION_ASSIGNATION");

        @Test
        @DisplayName("nomme l'usager et l'équipe de chaque demande comptée, avec son écran")
        void nominatif() {
            detail.lignes.add(new LigneDeDetail("d-1", louise, EST, List.of("2026-11-01T10:00:00Z",
                    "2026-11-01T14:00:00Z", "4.0")));
            detail.lignes.add(new LigneDeDetail("d-2", new IdentifiantUsager(UUID.randomUUID()), DISSOUTE,
                    List.of("a", "b", "1.0")));
            organisation.enregistrerEquipe(Equipe.constituer(DISSOUTE, ICI, "X", "Ancienne équipe", Set.of("ancien")));
            IdentifiantEquipe inconnue = new IdentifiantEquipe(UUID.randomUUID());
            detail.lignes.add(new LigneDeDetail("d-3", louise, inconnue, List.of("a", "b", "2.0")));

            ForerUnIndicateur.VueDuDetail vue = forer.detail(en("pilote", PILOTAGE), TypeRapport.DELAIS_DES_DEMANDES,
                    PERIODE, ligne);

            assertThat(vue.code()).isEqualTo("delais_des_demandes");
            assertThat(vue.ligne()).containsEntry("territoire", "GASPE");
            assertThat(vue.colonnes()).extracting(ForerUnIndicateur.VueColonne::nom)
                    .containsExactly("usager", "equipe", "recue_a", "jalon_a", "delai_heures");
            assertThat(vue.elements()).first().satisfies(element -> {
                assertThat(element.lien()).isEqualTo("/demandes/d-1");
                assertThat(element.cellules()).containsExactly("Tremblay, Louise", "Soutien à domicile Est",
                        "2026-11-01T10:00:00Z", "2026-11-01T14:00:00Z", "4.0");
            });
            assertThat(vue.elements().get(1).cellules()).startsWith("Personne suivie", "Ancienne équipe");
            assertThat(vue.elements().get(2).cellules().get(1)).isEqualTo("Équipe retirée");
            assertThat(vue.tronque()).isFalse();
            assertThat(vue.debut()).isEqualTo(MAINTENANT.minus(Duration.ofDays(30)));
            assertThat(vue.fin()).isEqualTo(MAINTENANT);
            assertThat(usagers.interrogationsParIdentifiants).as("un seul appel pour nommer la liste").isOne();
        }

        @Test
        @DisplayName("passe au dépôt la portée d'équipe de la consultation des demandes")
        void porteeDEquipe() {
            ContexteAutorisation limitee = en("pilote", PILOTAGE).avecPortee(Set.of("demandes.demandes.consulter"));

            forer.detail(limitee, TypeRapport.DELAIS_DES_DEMANDES, PERIODE, ligne);
            assertThat(detail.portee.limiteeAuxEquipes()).isTrue();
            assertThat(detail.portee.equipes()).containsExactly(EST);

            forer.detail(en("pilote", PILOTAGE), TypeRapport.DELAIS_DES_DEMANDES, PERIODE, ligne);
            assertThat(detail.portee.limiteeAuxEquipes()).isFalse();
        }

        @Test
        @DisplayName("US-618 : les alertes se bornent à la portée d'équipe de leur propre droit")
        void porteeDesAlertes() {
            ContexteAutorisation limitee = en("pilote", PILOTAGE).avecPortee(Set.of("telesurveillance.alertes.consulter"));
            alertes.lignes.add(new LigneDeDetail("a-1", louise, null, List.of("2026-11-01T10:00:00Z", "OUVERTE", "",
                    "", "false")));

            ForerUnIndicateur.VueDuDetail vue = forer.detail(limitee, TypeRapport.ALERTES, PERIODE,
                    Map.of("niveau", "URGENTE"));

            assertThat(alertes.portee.limiteeAuxEquipes()).isTrue();
            assertThat(alertes.portee.equipes()).containsExactly(EST);
            assertThat(vue.elements()).singleElement().satisfies(element -> {
                assertThat(element.lien()).isEqualTo("/usagers/" + louise);
                assertThat(element.cellules()).startsWith("Tremblay, Louise", "Sans équipe");
            });
            forer.detail(en("pilote", PILOTAGE).avecPortee(Set.of("demandes.demandes.consulter")), TypeRapport.ALERTES,
                    PERIODE, Map.of("niveau", "URGENTE"));
            assertThat(alertes.portee.limiteeAuxEquipes()).as("la portée d'un autre droit ne s'applique pas").isFalse();
        }

        @Test
        @DisplayName("US-618 : un appareil ne nomme personne et se lit sur tout l'établissement, sans écran propre")
        void parcAnonyme() {
            parc.lignes.add(LigneDeDetail.anonyme("SN-1", List.of("SN-1", "Oxy 3", "2026-01-01T00:00:00Z", "true",
                    "2")));
            ContexteAutorisation limitee = en("pilote", PILOTAGE).avecPortee(Set.of("objets-connectes.parc.consulter"));

            ForerUnIndicateur.VueDuDetail vue = forer.detail(limitee, TypeRapport.PARC, PERIODE,
                    Map.of("famille", "OXYMETRE", "etat", "ATTRIBUE"));

            assertThat(parc.portee.limiteeAuxEquipes()).isFalse();
            assertThat(vue.colonnes()).extracting(ForerUnIndicateur.VueColonne::nom).doesNotContain("usager");
            assertThat(vue.elements()).singleElement().satisfies(element -> {
                assertThat(element.lien()).isNull();
                assertThat(element.cellules()).containsExactly("SN-1", "Oxy 3", "2026-01-01T00:00:00Z", "true", "2");
            });
            assertThat(usagers.interrogationsParIdentifiants).as("aucun usager à nommer").isZero();
        }

        @Test
        @DisplayName("montre au plus 500 éléments et dit qu'il y en a d'autres")
        void tronque() {
            IntStream.range(0, DetailOffert.LIGNES_AU_PLUS + 1).forEach(rang -> detail.lignes.add(
                    new LigneDeDetail("d-" + rang, louise, EST, List.of("a", "b", "1.0"))));

            ForerUnIndicateur.VueDuDetail vue = forer.detail(en("pilote", PILOTAGE), TypeRapport.DELAIS_DES_DEMANDES,
                    PERIODE, ligne);

            assertThat(vue.tronque()).isTrue();
            assertThat(vue.elements()).hasSize(DetailOffert.LIGNES_AU_PLUS);
        }

        @Test
        @DisplayName("exige le droit au détail, puis celui de lire les demandes; refuse un rapport sans détail")
        void portes() {
            List<String> sansDemandes = List.of("rapports.detail.consulter");

            assertThatThrownBy(() -> forer.detail(en("analyste", EXTRACTION), TypeRapport.DELAIS_DES_DEMANDES, PERIODE,
                    ligne)).isInstanceOf(AccesRefuse.class).hasMessageContaining("rapports.detail.consulter");
            assertThatThrownBy(() -> forer.detail(en("x", sansDemandes), TypeRapport.DELAIS_DES_DEMANDES, PERIODE,
                    ligne)).isInstanceOf(AccesRefuse.class).hasMessageContaining("demandes.demandes.consulter");
            assertThatThrownBy(() -> forer.detail(en("pilote", PILOTAGE), TypeRapport.UTILISATION, PERIODE, ligne))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> forer.detail(en("x", List.of("rapports.detail.consulter",
                    "demandes.demandes.consulter")), TypeRapport.ALERTES, PERIODE, Map.of("niveau", "URGENTE")))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("telesurveillance.alertes.consulter");
            assertThatThrownBy(() -> forer.detail(en("pilote", PILOTAGE), TypeRapport.DELAIS_DES_DEMANDES, PERIODE,
                    Map.of("service", "S"))).isInstanceOf(RegleMetierViolee.class);
            assertThat(detail.appels + alertes.appels).isZero();
        }

        @Test
        @DisplayName("US-618 : le détail d'un rapport d'un module non offert ne s'ouvre pas")
        void moduleInactif() {
            ForerUnIndicateur sansTelesurveillance = new ForerUnIndicateur(details, organisation, usagers,
                    new OffreDesRapports((contexte, module) -> false, (contexte, fonctionnalite) -> true));

            assertThatThrownBy(() -> sansTelesurveillance.detail(en("pilote", PILOTAGE), TypeRapport.ALERTES, PERIODE,
                    Map.of("niveau", "URGENTE"))).isInstanceOf(ModuleInactif.class);
            assertThat(alertes.appels).isZero();
        }

        @Test
        @DisplayName("US-567 : le détail d'un rapport retiré à l'établissement ne s'ouvre pas")
        void rapportRetire() {
            ForerUnIndicateur sansDelais = new ForerUnIndicateur(details, organisation, usagers,
                    new OffreDesRapports(TOUS_LES_MODULES, (contexte, fonctionnalite) -> false));

            assertThatThrownBy(() -> sansDelais.detail(en("pilote", PILOTAGE), TypeRapport.DELAIS_DES_DEMANDES,
                    PERIODE, ligne)).isInstanceOf(FonctionnaliteNonOfferte.class)
                    .hasMessageContaining("rapports.delaisDesDemandes");
            assertThat(detail.appels).isZero();
        }
    }

    @Test
    @DisplayName("le dictionnaire de données se lit sous sa permission")
    void dictionnaireDeDonnees() {
        DictionnaireDeDonnees.Contenu contenu = new DictionnaireDeDonnees.Contenu("081", List.of(), List.of());
        ConsulterLeDictionnaireDeDonnees consulter = new ConsulterLeDictionnaireDeDonnees(() -> contenu);

        assertThat(consulter.lire(en("pilote", PILOTAGE))).isSameAs(contenu);
        assertThatThrownBy(() -> consulter.lire(en("x", List.of()))).isInstanceOf(AccesRefuse.class);
    }

    /** Les vues en mémoire, filtrées comme le fait l'adaptateur JDBC. */
    private static final class VuesEnMemoire implements DepotVuesEnregistrees {

        private final Map<UUID, VueEnregistree> vues = new LinkedHashMap<>();

        @Override
        public void enregistrer(VueEnregistree vue) {
            vues.put(vue.identifiant(), vue);
        }

        @Override
        public Optional<VueEnregistree> vue(IdentifiantEtablissement etablissement, UUID identifiant) {
            return Optional.ofNullable(vues.get(identifiant)).filter(vue -> vue.etablissement().equals(etablissement));
        }

        @Override
        public List<VueEnregistree> visibles(IdentifiantEtablissement etablissement, String utilisateur,
                                             Set<IdentifiantEquipe> equipes) {
            return vues.values().stream().filter(vue -> vue.etablissement().equals(etablissement))
                    .filter(vue -> vue.estVisiblePar(utilisateur, equipes)).toList();
        }

        @Override
        public boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf) {
            return vues.values().stream().anyMatch(vue -> vue.etablissement().equals(etablissement)
                    && vue.appartientA(proprietaire) && vue.parametres().nom().equals(nom)
                    && !vue.identifiant().equals(sauf));
        }

        @Override
        public void supprimer(IdentifiantEtablissement etablissement, UUID identifiant) {
            vues.remove(identifiant);
        }

        /** Simule une équipe disparue de l'organisation, que la vue désigne encore. */
        void equipeRetiree(String identifiant) {
            VueEnregistree vue = vues.get(UUID.fromString(identifiant));
            vues.put(vue.identifiant(), new VueEnregistree(vue.identifiant(), vue.etablissement(), vue.proprietaire(),
                    vue.parametres(), new VueEnregistree.Partage(PorteeDuPartage.EQUIPE,
                    new IdentifiantEquipe(UUID.randomUUID())), vue.creeeA(), vue.modifieeA()));
        }
    }

    /** Retient la portée reçue : c'est elle qui prouve que le détail est borné comme la liste d'origine. */
    private static final class DetailEnMemoire implements SourceDuDetail {

        private final DetailOffert offert;
        private final List<LigneDeDetail> lignes = new ArrayList<>();
        private PorteeDeLecture portee;
        private int appels;

        DetailEnMemoire(DetailOffert offert) {
            this.offert = offert;
        }

        @Override
        public DetailOffert offert() {
            return offert;
        }

        @Override
        public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                          Map<String, String> ligne, PorteeDeLecture porteeRecue) {
            appels++;
            this.portee = porteeRecue;
            return lignes;
        }
    }
}
