package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critères 3.2 à 3.5 du Devis — fiche synthèse, recherche multicritère, historique de la fiche et
 * consignes de sécurité, par leurs cas d'utilisation.
 */
@DisplayName("Fiche usager SAD (critères 3.2 à 3.5)")
class FicheUsagerApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-01-15T17:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2027, 1, 15);
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT,
            ZoneOffset.UTC);

    private DepotsEnMemoire.Usagers usagers;
    private FicheUsagerEnMemoire.Historique historique;
    private FicheUsagerEnMemoire.Fiches fiches;
    private FicheUsagerEnMemoire.Consignes consignes;
    private ReferentielsDEssai referentiels;
    private GererLaFicheUsager fiche;
    private RechercherDesUsagers recherche;
    private GererLesConsignesDeSecurite securite;
    private IdentifiantUsager louise;
    private IdentifiantUsager robert;

    @BeforeEach
    void preparer() {
        usagers = new DepotsEnMemoire.Usagers();
        historique = new FicheUsagerEnMemoire.Historique();
        fiches = new FicheUsagerEnMemoire.Fiches(usagers, historique);
        consignes = new FicheUsagerEnMemoire.Consignes();
        referentiels = new ReferentielsDEssai();
        fiche = new GererLaFicheUsager(usagers, fiches, historique, referentiels.consultation(), CALENDRIER);
        recherche = new RechercherDesUsagers(usagers, fiches);
        AtomicLong compteur = new AtomicLong();
        securite = new GererLesConsignesDeSecurite(usagers, consignes, referentiels.consultation(), CALENDRIER,
                () -> new UUID(0xC, compteur.incrementAndGet()));
        louise = inscrire(ICI, "TREL48031212", "Tremblay", "Louise", LocalDate.of(1948, 3, 12));
        robert = inscrire(ICI, "GAGR52110518", "Gagnon", "Robert", LocalDate.of(1952, 11, 5));
    }

    private IdentifiantUsager inscrire(IdentifiantEtablissement etablissement, String nam, String nom, String prenom,
                                       LocalDate naissance) {
        Usager usager = Usager.inscrire(etablissement, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom,
                prenom, naissance, "418-555-0100", null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("inf.tremblay", ICI, Set.of(), Set.of(role));
    }

    private static ContexteAutorisation avec(String... permissions) {
        return new ContexteAutorisation("role.perso", ICI, Set.of(), Set.of(), Set.of(permissions));
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private GererLaFicheUsager.CommandeAdresse domicile(boolean prestation) {
        return new GererLaFicheUsager.CommandeAdresse(valeur(ReferentielsDeLaFiche.TYPE_D_ADRESSE, "DOMICILE"),
                "12, rue de la Mer", "app. 3", "Gaspé", "QC", "G4X 1A1", prestation, "Entrée arrière");
    }

    private GererLaFicheUsager.CommandeFiche commande(int version, String numero, String identifiantSource) {
        return new GererLaFicheUsager.CommandeFiche(version, numero, valeur(ReferentielsDeLaFiche.LANGUE, "FR"),
                "Visites en matinée", List.of(domicile(true)),
                List.of(new GererLaFicheUsager.CommandePersonne("Julie Tremblay",
                        valeur(ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER, "ENFANT"),
                        valeur(ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE, "PERSONNE_A_JOINDRE"),
                        "418-555-0101", null)),
                List.of(new GererLaFicheUsager.CommandeIdentifiant(valeur(ReferentielsDeLaFiche.SYSTEME_SOURCE,
                        "ICLSC"), identifiantSource)));
    }

    @Nested
    @DisplayName("Fiche synthèse (critère 3.2)")
    class Synthese {

        @Test
        @DisplayName("un usager sans fiche SAD a une fiche vide : l'identité du registre, rien d'inventé")
        void vierge() {
            GererLaFicheUsager.VueFiche vue = fiche.consulter(en(Role.ROLE_TS_PILOTAGE), louise);

            assertThat(vue.identite().nomAffichage()).isEqualTo("Tremblay, Louise");
            assertThat(vue.identite().namFormate()).isEqualTo("TREL-4803-1212");
            assertThat(vue.version()).isZero();
            assertThat(vue.langue()).isNull();
            assertThat(vue.adresses()).isEmpty();
        }

        @Test
        @DisplayName("regroupe identifiants, coordonnées, personnes-ressources, préférences et langue")
        void complete() {
            GererLaFicheUsager.VueFiche vue = fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise,
                    commande(0, "d-001", "ICLSC-77"));

            assertThat(vue.version()).isEqualTo(1);
            assertThat(vue.numeroDeDossier()).isEqualTo("D-001");
            assertThat(vue.langue().libelle()).isEqualTo("Français");
            assertThat(vue.preferences()).isEqualTo("Visites en matinée");
            assertThat(vue.adresses()).singleElement().satisfies(adresse -> {
                assertThat(adresse.type().libelle()).isEqualTo("Domicile");
                assertThat(adresse.lieuDePrestation()).isTrue();
                assertThat(adresse.codePostal()).isEqualTo("G4X 1A1");
            });
            assertThat(vue.personnesRessources()).singleElement().satisfies(personne -> {
                assertThat(personne.lien().libelle()).isEqualTo("Enfant");
                assertThat(personne.courriel()).isNull();
            });
            assertThat(vue.identifiantsSources()).singleElement()
                    .satisfies(identifiant -> assertThat(identifiant.systeme().libelle()).isEqualTo("I-CLSC"));
            assertThat(fiche.consulter(en(Role.ROLE_TS_INSCRIPTION), louise)).isEqualTo(vue);
        }

        @Test
        @DisplayName("la lecture est réservée aux permissions de la fiche; l'usager d'un autre établissement est introuvable")
        void cloisonnement() {
            assertThatThrownBy(() -> fiche.consulter(en(Role.ROLE_TS_PARC), louise)).isInstanceOf(AccesRefuse.class);
            assertThat(fiche.consulter(avec("usager.fiches.consulter"), louise).usager()).isEqualTo(louise.toString());
            IdentifiantUsager ailleurs = inscrire(VOISIN, "TREL48031212", "Gagnon", "Paul", LocalDate.of(1940, 1, 1));

            assertThatThrownBy(() -> fiche.consulter(en(Role.ROLE_TS_INTERVENANT), ailleurs))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Modification de la fiche")
    class Modification {

        @Test
        @DisplayName("réservée à l'intervenant et à l'inscription; le pilotage lit sans modifier")
        void permission() {
            assertThatThrownBy(() -> fiche.modifier(en(Role.ROLE_TS_PILOTAGE), louise, commande(0, null, "1")))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(fiche.modifier(avec("usager.fiches.modifier"), louise, commande(0, null, "1")).version())
                    .isOne();
        }

        @Test
        @DisplayName("un choix nouveau doit être actif; ce qui est déjà retenu le reste, même désactivé depuis")
        void choixActifs() {
            fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise, commande(0, null, "1"));
            referentiels.desactiver(ICI, ReferentielsDeLaFiche.LANGUE, valeur(ReferentielsDeLaFiche.LANGUE, "FR"));

            GererLaFicheUsager.VueFiche vue = fiche.modifier(en(Role.ROLE_TS_INTERVENANT),
                    louise, new GererLaFicheUsager.CommandeFiche(1, "D-9", valeur(ReferentielsDeLaFiche.LANGUE,
                    "FR"), null, null, null, null));

            assertThat(vue.langue().active()).as("la langue retenue reste lisible désactivée").isFalse();
            assertThatThrownBy(() -> fiche.modifier(en(Role.ROLE_TS_INTERVENANT), robert, commande(0, null, "2")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivée");
        }

        @Test
        @DisplayName("numéro de dossier et identifiant source ne désignent qu'un usager")
        void unicite() {
            fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise, commande(0, "D-1", "77"));

            assertThatThrownBy(() -> fiche.modifier(en(Role.ROLE_TS_INTERVENANT), robert, commande(0, "d-1", "78")))
                    .hasMessageContaining("numéro de dossier est déjà");
            assertThatThrownBy(() -> fiche.modifier(en(Role.ROLE_TS_INTERVENANT), robert, commande(0, "D-2", "77")))
                    .hasMessageContaining("« 77 » est déjà");
            assertThat(fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise, commande(1, "D-1", "77")).version())
                    .as("garder les siens n'est pas un conflit").isOne();
        }

        @Test
        @DisplayName("une saisie concurrente n'écrase pas la première")
        void concurrente() {
            fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise, commande(0, "D-1", "77"));

            assertThatThrownBy(() -> fiche.modifier(en(Role.ROLE_TS_INSCRIPTION), louise, commande(0, "D-2", "77")))
                    .hasMessageContaining("rechargez-la");
        }

        @Test
        @DisplayName("une saisie incomplète est refusée par le domaine, qui dit quoi corriger")
        void saisieIncomplete() {
            assertThatThrownBy(() -> fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise,
                    new GererLaFicheUsager.CommandeFiche(0, null, null, null, List.of(new GererLaFicheUsager
                            .CommandeAdresse(null, "1 rue A", null, "Gaspé", null, null, true, null)), null, null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nature");
        }

        @Test
        @DisplayName("une valeur qu'aucun référentiel de la fiche ne connaît est signalée, non inventée")
        void valeurInconnue() {
            fiches.contenu.put(louise, new ca.vinaitsolution.telesoin.domain.usager.FicheUsager(louise, ICI, 1,
                    new ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche(java.util.Optional.empty(),
                            java.util.Optional.of(new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(
                                    UUID.randomUUID())), java.util.Optional.empty(), null, null, null)));

            assertThatThrownBy(() -> fiche.consulter(en(Role.ROLE_TS_INTERVENANT), louise))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("Valeur de référentiel introuvable");
        }

        @Test
        @DisplayName("une fiche d'un usager inconnu ne se crée pas")
        void inconnu() {
            assertThatThrownBy(() -> fiche.modifier(en(Role.ROLE_TS_INTERVENANT),
                    new IdentifiantUsager(UUID.randomUUID()), commande(0, null, "1")))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Historique de la fiche (critère 3.4)")
    class Historique {

        @Test
        @DisplayName("chaque modification, avec son auteur, sa date et ses valeurs avant et après; la plus récente d'abord")
        void versions() {
            fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise, commande(0, "D-1", "77"));
            fiche.modifier(avec("usager.fiches.modifier"), louise, new GererLaFicheUsager.CommandeFiche(1, "D-2", null,
                    null, List.of(), List.of(), List.of()));

            List<GererLaFicheUsager.VueVersion> versions = fiche.historique(en(Role.ROLE_TS_PILOTAGE), louise);

            assertThat(versions).extracting(GererLaFicheUsager.VueVersion::numero).containsExactly(2, 1);
            assertThat(versions.get(0).auteur()).isEqualTo("role.perso");
            assertThat(versions.get(0).survenueA()).isEqualTo(MAINTENANT);
            assertThat(versions.get(0).changements()).first().satisfies(changement -> {
                assertThat(changement.libelle()).isEqualTo("Numéro de dossier");
                assertThat(changement.avant()).isEqualTo("D-1");
                assertThat(changement.apres()).isEqualTo("D-2");
            });
            assertThat(versions.get(1).changements()).anySatisfy(changement ->
                    assertThat(changement.apres()).startsWith("Domicile : 12, rue de la Mer"));
        }

        @Test
        @DisplayName("enregistrer sans rien changer ne crée pas de version")
        void sansChangement() {
            fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise, commande(0, "D-1", "77"));
            fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise, commande(1, "D-1", "77"));

            assertThat(fiche.historique(en(Role.ROLE_TS_INTERVENANT), louise)).hasSize(1);
        }

        @Test
        @DisplayName("se lit sous la permission de consultation de la fiche")
        void permission() {
            assertThatThrownBy(() -> fiche.historique(en(Role.ROLE_TS_EXTRACTION), louise))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Recherche multicritère (critère 3.3)")
    class Recherche {

        private Page<RechercherDesUsagers.VueResultat> chercher(RechercherDesUsagers.CommandeRecherche commande) {
            return recherche.rechercher(en(Role.ROLE_TS_INTERVENANT), commande, Pagination.premiere());
        }

        @Test
        @DisplayName("par nom, prénom, naissance, NAM, numéro de dossier, adresse et identifiant source")
        void criteresDistincts() {
            fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise, commande(0, "D-1", "77"));

            assertThat(chercher(new RechercherDesUsagers.CommandeRecherche("trem", null, null, null, null, null, null))
                    .elements()).extracting(RechercherDesUsagers.VueResultat::nomAffichage)
                    .containsExactly("Tremblay, Louise");
            assertThat(chercher(new RechercherDesUsagers.CommandeRecherche(null, null, LocalDate.of(1952, 11, 5), null,
                    null, null, null)).elements()).extracting(RechercherDesUsagers.VueResultat::nomAffichage)
                    .containsExactly("Gagnon, Robert");
            RechercherDesUsagers.VueResultat trouvee = chercher(new RechercherDesUsagers.CommandeRecherche(null, null,
                    null, null, "d-1", "gaspé", "77")).elements().get(0);
            assertThat(trouvee.numeroDeDossier()).isEqualTo("D-1");
            assertThat(trouvee.adresse()).isEqualTo("12, rue de la Mer, Gaspé");
            assertThat(chercher(new RechercherDesUsagers.CommandeRecherche(null, null, null, "GAGR 5211 0518", null,
                    null, null)).elements()).singleElement().satisfies(robert -> {
                        assertThat(robert.numeroDeDossier()).isNull();
                        assertThat(robert.adresse()).isNull();
                    });
        }

        @Test
        @DisplayName("sans lieu de prestation, l'adresse montrée est la première")
        void premiereAdresse() {
            fiche.modifier(en(Role.ROLE_TS_INTERVENANT), louise, new GererLaFicheUsager.CommandeFiche(0, null, null,
                    null, List.of(domicile(false)), null, null));

            assertThat(chercher(new RechercherDesUsagers.CommandeRecherche(null, "louise", null, null, null, null,
                    null)).elements().get(0).adresse()).isEqualTo("12, rue de la Mer, Gaspé");
        }

        @Test
        @DisplayName("les suggestions d'un sélecteur attendent trois caractères et s'arrêtent à dix (US-635)")
        void suggestions() {
            ContexteAutorisation intervenante = en(Role.ROLE_TS_INTERVENANT);

            assertThat(recherche.suggerer(intervenante, "tr")).isEmpty();
            assertThat(recherche.suggerer(intervenante, "  tr ")).isEmpty();
            assertThat(recherche.suggerer(intervenante, null)).isEmpty();
            assertThat(recherche.suggerer(intervenante, " trem ")).extracting(RechercherDesUsagers.VueResultat::nomAffichage)
                    .containsExactly("Tremblay, Louise");
            for (int jour = 1; jour <= 12; jour++) {
                inscrire(ICI, namValide("BEAU4801%02d1".formatted(jour)), "Beaulieu", "Anne" + jour,
                        LocalDate.of(1948, 1, jour));
            }
            assertThat(recherche.suggerer(intervenante, "beaulieu")).hasSize(RechercherDesUsagers.SUGGESTIONS_MAXIMUM);
        }

        @Test
        @DisplayName("les suggestions restent dans l'établissement et sous la permission du registre")
        void suggestionsCloisonnees() {
            inscrire(new IdentifiantEtablissement("SQ-AT"), namValide("TREM4803121"), "Tremblay", "Marc",
                    LocalDate.of(1948, 3, 12));

            assertThat(recherche.suggerer(en(Role.ROLE_TS_INTERVENANT), "tremblay"))
                    .extracting(RechercherDesUsagers.VueResultat::nomAffichage).containsExactly("Tremblay, Louise");
            assertThatThrownBy(() -> recherche.suggerer(en(Role.ROLE_TS_PARC), "tremblay"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> recherche.suggerer(en(Role.ROLE_TS_USAGER), "tremblay"))
                    .isInstanceOf(AccesRefuse.class);
        }

        /** Le premier chiffre de contrôle qui rend ce numéro valide. */
        private static String namValide(String sansControle) {
            return java.util.stream.IntStream.rangeClosed(0, 9).mapToObj(chiffre -> sansControle + chiffre)
                    .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
        }

        @Test
        @DisplayName("réservée à qui consulte le registre")
        void permission() {
            assertThatThrownBy(() -> recherche.rechercher(en(Role.ROLE_TS_PARC),
                    new RechercherDesUsagers.CommandeRecherche("t", null, null, null, null, null, null),
                    Pagination.premiere())).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Consignes de sécurité (critère 3.5)")
    class Consignes {

        private GererLesConsignesDeSecurite.CommandeConsigne aDeux(LocalDate debut, LocalDate fin) {
            return new GererLesConsignesDeSecurite.CommandeConsigne(
                    valeur(ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, "INTERVENTION_A_DEUX"),
                    "Chien non attaché : visite à deux", debut, fin);
        }

        @Test
        @DisplayName("une consigne en vigueur est mise en évidence; une consigne à venir ou échue ne l'est pas")
        void enVigueur() {
            GererLesConsignesDeSecurite.VueConsigne donnee = securite.consigner(en(Role.ROLE_TS_INTERVENANT), louise,
                    aDeux(AUJOURDHUI, null));
            securite.consigner(en(Role.ROLE_TS_PILOTAGE), louise, aDeux(AUJOURDHUI.plusDays(3), null));
            securite.consigner(en(Role.ROLE_TS_PILOTAGE), louise, aDeux(AUJOURDHUI.minusDays(9),
                    AUJOURDHUI.minusDays(1)));

            assertThat(donnee.enVigueur()).isTrue();
            assertThat(donnee.categorie().libelle()).isEqualTo("Intervention à deux");
            assertThat(donnee.auteur()).isEqualTo("inf.tremblay");
            assertThat(securite.enVigueur(en(Role.ROLE_TS_INSCRIPTION), louise))
                    .extracting(GererLesConsignesDeSecurite.VueConsigne::identifiant)
                    .containsExactly(donnee.identifiant());
            assertThat(securite.toutes(en(Role.ROLE_TS_INSCRIPTION), louise)).hasSize(3);
            assertThat(securite.enVigueur(en(Role.ROLE_TS_INTERVENANT), robert)).isEmpty();
        }

        @Test
        @DisplayName("la lecture des consignes en vigueur de plusieurs usagers se fait en une interrogation")
        void enLot() {
            securite.consigner(en(Role.ROLE_TS_INTERVENANT), louise, aDeux(AUJOURDHUI, null));
            securite.consigner(en(Role.ROLE_TS_INTERVENANT), robert, aDeux(AUJOURDHUI, AUJOURDHUI));

            Map<IdentifiantUsager, List<GererLesConsignesDeSecurite.VueConsigne>> parUsager =
                    securite.enVigueurPour(en(Role.ROLE_TS_INTERVENANT), List.of(louise, robert));

            assertThat(parUsager).containsOnlyKeys(louise, robert);
            assertThat(consignes.interrogationsEnVigueur).isOne();
        }

        @Test
        @DisplayName("3.5 : le port des consignes en vigueur les livre en une lecture, catégorie en toutes lettres")
        void portDesConsignesEnVigueur() {
            securite.consigner(en(Role.ROLE_TS_INTERVENANT), louise, aDeux(AUJOURDHUI, null));
            ConsignesEnVigueurDeLaFiche port = new ConsignesEnVigueurDeLaFiche(securite);

            assertThat(port.de(en(Role.ROLE_TS_PILOTAGE), List.of(louise, robert)))
                    .containsOnlyKeys(louise).extractingByKey(louise).asInstanceOf(
                            org.assertj.core.api.InstanceOfAssertFactories.list(
                                    ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee.class))
                    .singleElement().satisfies(consigne -> {
                        assertThat(consigne.categorie()).isEqualTo("Intervention à deux");
                        assertThat(consigne.texte()).isNotBlank();
                    });
            assertThat(consignes.interrogationsEnVigueur).isOne();
            assertThat(port.de(en(Role.ROLE_TS_PILOTAGE), List.of())).as("aucun usager : aucune lecture").isEmpty();
            assertThat(port.de(en(Role.ROLE_TS_PARC), List.of(louise))).as("sans le droit de lire : rien").isEmpty();
            assertThat(consignes.interrogationsEnVigueur).isOne();
        }

        @Test
        @DisplayName("3.5 : les consignes « à deux » se lisent par l'attribut de leur catégorie, retirées exclues, "
                + "et leur texte se tait à qui ne peut pas les lire")
        void portDesConsignesExigeantDeuxIntervenants() {
            ConsignesExigeantDeuxIntervenantsDeLaFiche port = new ConsignesExigeantDeuxIntervenantsDeLaFiche(consignes,
                    referentiels.consultation());
            GererLesConsignesDeSecurite.VueConsigne retiree = securite.consigner(en(Role.ROLE_TS_INTERVENANT), louise,
                    aDeux(AUJOURDHUI, null));
            securite.retirer(en(Role.ROLE_TS_PILOTAGE), louise, UUID.fromString(retiree.identifiant()), "Chien parti");
            securite.consigner(en(Role.ROLE_TS_INTERVENANT), louise, aDeux(AUJOURDHUI.plusDays(3),
                    AUJOURDHUI.plusDays(9)));
            securite.consigner(en(Role.ROLE_TS_INTERVENANT), louise, new GererLesConsignesDeSecurite.CommandeConsigne(
                    valeur(ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, "RISQUE_AU_DOMICILE"), "Escalier glissant",
                    AUJOURDHUI, null));
            securite.consigner(en(Role.ROLE_TS_INTERVENANT), robert, new GererLesConsignesDeSecurite.CommandeConsigne(
                    valeur(ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, "RISQUE_AU_DOMICILE"), "Escalier", AUJOURDHUI,
                    null));

            var lues = port.de(en(Role.ROLE_TS_PILOTAGE), List.of(louise, robert));
            assertThat(lues).as("Robert n'a aucune consigne à deux").containsOnlyKeys(louise);
            assertThat(lues.get(louise)).singleElement().satisfies(consigne -> {
                assertThat(consigne.enClair()).isEqualTo("Intervention à deux : Chien non attaché : visite à deux");
                assertThat(consigne.debut()).isEqualTo(AUJOURDHUI.plusDays(3));
                assertThat(consigne.fin()).contains(AUJOURDHUI.plusDays(9));
            });
            assertThat(port.de(en(Role.ROLE_TS_PARC), List.of(louise)).get(louise))
                    .as("contrôle de sécurité : la consigne vaut, son texte se tait")
                    .extracting(ca.vinaitsolution.telesoin.domain.usager.ConsigneExigeantDeuxIntervenants::enClair)
                    .containsExactly("Intervention à deux");
            assertThat(port.de(en(Role.ROLE_TS_PILOTAGE), List.of())).isEmpty();
        }

        @Test
        @DisplayName("3.5 : aucune catégorie n'exige deux intervenants : rien n'est lu des consignes")
        void aucuneCategorieADeux() {
            securite.consigner(en(Role.ROLE_TS_INTERVENANT), louise, aDeux(AUJOURDHUI, null));
            UUID aDeux = valeur(ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, "INTERVENTION_A_DEUX");
            referentiels.modifierAttribut(ICI, ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, aDeux,
                    ReferentielsDeLaFiche.ATTRIBUT_EXIGE_DEUX_INTERVENANTS, "false");
            assertThat(new ConsignesExigeantDeuxIntervenantsDeLaFiche(consignes, referentiels.consultation())
                    .de(en(Role.ROLE_TS_PILOTAGE), List.of(louise))).isEmpty();
        }

        @Test
        @DisplayName("se retire avec un motif, reste lisible, et ne se retire pas deux fois")
        void retrait() {
            GererLesConsignesDeSecurite.VueConsigne donnee = securite.consigner(en(Role.ROLE_TS_INTERVENANT), louise,
                    aDeux(AUJOURDHUI, null));
            UUID identifiant = UUID.fromString(donnee.identifiant());

            securite.retirer(en(Role.ROLE_TS_PILOTAGE), louise, identifiant, "Chien donné à la SPCA");

            assertThat(securite.enVigueur(en(Role.ROLE_TS_INTERVENANT), louise)).isEmpty();
            assertThat(securite.toutes(en(Role.ROLE_TS_INTERVENANT), louise)).singleElement().satisfies(retiree -> {
                assertThat(retiree.retiree()).isTrue();
                assertThat(retiree.retireePar()).isEqualTo("inf.tremblay");
                assertThat(retiree.retireeA()).isEqualTo(MAINTENANT);
                assertThat(retiree.motifDeRetrait()).isEqualTo("Chien donné à la SPCA");
            });
            assertThatThrownBy(() -> securite.retirer(en(Role.ROLE_TS_PILOTAGE), louise, identifiant, "encore"))
                    .hasMessageContaining("déjà retirée");
            assertThatThrownBy(() -> securite.retirer(en(Role.ROLE_TS_PILOTAGE), robert, identifiant, "motif"))
                    .as("la consigne d'un autre usager est introuvable").isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("la catégorie doit être active; l'usager doit exister")
        void validations() {
            UUID categorie = valeur(ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, "RISQUE_AU_DOMICILE");
            referentiels.desactiver(ICI, ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, categorie);

            assertThatThrownBy(() -> securite.consigner(en(Role.ROLE_TS_INTERVENANT), louise,
                    new GererLesConsignesDeSecurite.CommandeConsigne(categorie, "Escalier", AUJOURDHUI, null)))
                    .hasMessageContaining("désactivée");
            assertThatThrownBy(() -> securite.consigner(en(Role.ROLE_TS_INTERVENANT),
                    new IdentifiantUsager(UUID.randomUUID()), aDeux(AUJOURDHUI, null)))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("l'inscription lit les consignes sans en donner; le parc n'en lit aucune")
        void permissions() {
            assertThatThrownBy(() -> securite.consigner(en(Role.ROLE_TS_INSCRIPTION), louise, aDeux(AUJOURDHUI, null)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> securite.enVigueur(en(Role.ROLE_TS_PARC), louise)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> securite.toutes(avec("usager.consignes.gerer"), louise))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(securite.consigner(avec("usager.consignes.gerer"), louise, aDeux(AUJOURDHUI, null)).auteur())
                    .isEqualTo("role.perso");
        }
    }
}
