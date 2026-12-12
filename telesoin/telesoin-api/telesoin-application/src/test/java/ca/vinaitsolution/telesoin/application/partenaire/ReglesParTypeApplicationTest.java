package ca.vinaitsolution.telesoin.application.partenaire;

import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.ICI;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.JULIE;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.MAINTENANT;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.administration;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.duPartenaire;
import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.pilote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.CommandePlage;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.CommandeRegles;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.VueReglesDesTypes;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.VueType;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VuePortail;
import ca.vinaitsolution.telesoin.domain.demande.OrientationDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.DossierPourLesPiecesDeposees.Categorie;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.PlageDAcces;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.RenseignementDuDossier;
import ca.vinaitsolution.telesoin.domain.partenaire.SecondFacteurExige;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critère 8.3 (ADR-0141) : chaque règle d'un type de prestataire est appliquée par le portail, et chacune ferme à un
 * partenaire de ce type ce qu'elle ne lui ouvre pas; l'administration publie les règles, versionnées et motivées.
 */
@DisplayName("Règles par type de prestataire, appliquées au portail (critère 8.3, ADR-0141)")
class ReglesParTypeApplicationTest {

    private static final String TOTP = "APPLICATION_D_AUTHENTIFICATION";

    private static final EnumSet<FonctionDuPortail> TOUTES = EnumSet.allOf(FonctionDuPortail.class);

    private MondeDesPartenaires monde;
    private UUID eesad;

    @BeforeEach
    void preparer() {
        monde = new MondeDesPartenaires();
        eesad = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
        monde.rattacher(eesad, JULIE);
    }

    private OrientationDeDemande orienterLouise() {
        return monde.orienter(monde.demande(monde.louise, MAINTENANT.plus(Duration.ofDays(3))), eesad);
    }

    private Mandat mandatDeLouise() {
        monde.portail.repondre(duPartenaire(JULIE), orienterLouise().identifiant().toString(), "ACCEPTEE", null);
        return monde.mandats.duPartenaire(pilote(), eesad).getFirst();
    }

    private static ReglesDuTypeDePartenaire avec(Set<FonctionDuPortail> fonctions, Set<RenseignementDuDossier> vus,
                                                 List<PlageDAcces> plages) {
        return new ReglesDuTypeDePartenaire(fonctions, vus, Set.of(), Set.of(), Optional.empty(),
                SecondFacteurExige.parDefaut(), plages, Optional.empty(), true);
    }

    private static List<PlageDAcces> touteHeure() {
        return MondeDesPartenaires.reglesOuvertes(Set.of()).plages();
    }

    @Nested
    @DisplayName("fonctions du portail")
    class Fonctions {

        @Test
        @DisplayName("un type sans règles a le portail fermé, ne reçoit pas d'orientation et ne confirme rien")
        void typeNonRegle() {
            UUID ferme = monde.partenaireAvecEntente("Fermé", "FERME");

            assertThatThrownBy(() -> monde.rattacher(ferme, "ferme.paul")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("nombre maximal de comptes de son type (0)");
            assertThat(monde.ports.destinataire(pilote(), ferme)).hasValueSatisfying(destinataire ->
                    assertThat(destinataire.recoitDesOrientations()).isFalse());
            assertThat(monde.repertoire.consulter(pilote(), ferme.toString()).partenaire().recoitDesOrientations())
                    .isFalse();
        }

        @Test
        @DisplayName("une fonction fermée au type est refusée; le portail ne montre que les fonctions ouvertes")
        void fonctionFermee() {
            Mandat mandat = mandatDeLouise();
            monde.regler("EESAD", avec(EnumSet.of(FonctionDuPortail.ORIENTATIONS), Set.of(), touteHeure()));

            VuePortail portail = monde.portail.consulter(duPartenaire(JULIE));
            assertThat(portail.fonctions()).containsExactly("ORIENTATIONS");
            assertThat(portail.naturesDeSignalement()).isEmpty();
            assertThat(portail.mandats()).singleElement().satisfies(vu -> {
                assertThat(vu.messages()).isEmpty();
                assertThat(vu.signalements()).isEmpty();
            });
            String id = mandat.identifiant().toString();
            assertThatThrownBy(() -> monde.portail.ecrire(duPartenaire(JULIE), id, "Bonjour"))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("MESSAGES");
            assertThatThrownBy(() -> monde.portail.signaler(duPartenaire(JULIE), id, UUID.randomUUID(), "Écart"))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("SIGNALEMENTS");
            assertThat(monde.ports.mandatsDeLaPersonne(duPartenaire(JULIE))).as("confirmation fermée").isEmpty();
        }

        @Test
        @DisplayName("sans la fonction « orientations », le partenaire n'en reçoit ni n'en lit aucune")
        void orientationsFermees() {
            OrientationDeDemande orientation = orienterLouise();
            monde.regler("EESAD", avec(EnumSet.of(FonctionDuPortail.MESSAGES), Set.of(), touteHeure()));

            assertThat(monde.portail.consulter(duPartenaire(JULIE)).orientations()).isEmpty();
            assertThatThrownBy(() -> monde.portail.repondre(duPartenaire(JULIE), orientation.identifiant().toString(),
                    "ACCEPTEE", null)).isInstanceOf(AccesRefuse.class).hasMessageContaining("ORIENTATIONS");
            assertThatThrownBy(() -> monde.portail.commenter(duPartenaire(JULIE), orientation.identifiant().toString(),
                    "Question")).isInstanceOf(AccesRefuse.class);
            assertThat(monde.ports.destinataire(pilote(), eesad).orElseThrow().recoitDesOrientations()).isFalse();
        }

        @Test
        @DisplayName("sans la fonction « disponibilités », rien ne se déclare ni ne se lit au portail")
        void disponibilitesFermees() {
            monde.regler("EESAD", avec(EnumSet.of(FonctionDuPortail.MESSAGES), Set.of(), touteHeure()));
            DisponibilitesDesPartenaires disponibilites = new DisponibilitesDesPartenaires(monde.sources,
                    new ca.vinaitsolution.telesoin.domain.partenaire.DepotDisponibilitesDesPartenaires() {
                        @Override
                        public void ajouter(ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire un) {
                            throw new AssertionError("rien ne doit s'écrire");
                        }

                        @Override
                        public List<ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire> depuis(
                                ContexteAutorisation contexte, UUID partenaire, java.time.LocalDate jour) {
                            return List.of();
                        }
                    });

            assertThatThrownBy(() -> disponibilites.mesDisponibilites(duPartenaire(JULIE)))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("DISPONIBILITES");
            assertThatThrownBy(() -> disponibilites.declarer(duPartenaire(JULIE),
                    new DisponibilitesDesPartenaires.CommandeDisponibilite(MondeDesPartenaires.AUJOURDHUI,
                            MondeDesPartenaires.AUJOURDHUI, 1, null))).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("minimum nécessaire")
    class MinimumNecessaire {

        @Test
        @DisplayName("le nom, l'objet, le motif et l'échéance ne paraissent que si le type les ouvre")
        void renseignementsFermes() {
            orienterLouise();
            monde.regler("EESAD", avec(TOUTES, Set.of(), touteHeure()));

            assertThat(monde.portail.consulter(duPartenaire(JULIE)).orientations()).singleElement().satisfies(vue -> {
                assertThat(vue.nomUsager()).isEqualTo(RedactionDesPartenaires.NOM_NON_OUVERT).doesNotContain("Tremblay");
                assertThat(vue.objet()).isNull();
                assertThat(vue.motif()).isNull();
                assertThat(vue.echeance()).isNull();
                assertThat(vue.service().libelle()).as("le service reste lisible").isEqualTo("Aide à domicile");
            });
            monde.regler("EESAD", avec(TOUTES, EnumSet.of(RenseignementDuDossier.NOM_DE_L_USAGER,
                    RenseignementDuDossier.ECHEANCE), touteHeure()));
            assertThat(monde.portail.consulter(duPartenaire(JULIE)).orientations()).singleElement().satisfies(vue -> {
                assertThat(vue.nomUsager()).contains("Tremblay");
                assertThat(vue.echeance()).isNotNull();
                assertThat(vue.objet()).isNull();
                assertThat(vue.motif()).isNull();
            });
        }

        @Test
        @DisplayName("un mandat ne montre au portail que ce que le type ouvre")
        void mandatRetenu() {
            mandatDeLouise();
            monde.regler("EESAD", avec(TOUTES, EnumSet.of(RenseignementDuDossier.OBJET_DE_LA_DEMANDE),
                    touteHeure()));

            assertThat(monde.portail.consulter(duPartenaire(JULIE)).mandats()).singleElement().satisfies(vue -> {
                assertThat(vue.nomUsager()).isEqualTo(RedactionDesPartenaires.NOM_NON_OUVERT);
                assertThat(vue.objet()).isEqualTo("Aide au bain deux fois par semaine");
                assertThat(vue.echeance()).isNull();
            });
            assertThat(monde.suivi.mandats(MondeDesPartenaires.intervenante())).singleElement().satisfies(vue ->
                    assertThat(vue.nomUsager()).as("l'établissement voit tout").contains("Tremblay"));
        }
    }

    @Nested
    @DisplayName("conditions d'accès")
    class Conditions {

        @Test
        @DisplayName("US-624 : sans second facteur actif, le portail est fermé quel que soit le type; actif, il l'ouvre")
        void secondFacteur() {
            monde.regler("EESAD", avec(TOUTES, Set.of(), touteHeure()));
            monde.comptesSansSecondFacteur.add(JULIE);

            assertThatThrownBy(() -> monde.portail.consulter(duPartenaire(JULIE))).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("Tout compte de partenaire exige un second facteur");
            assertThat(monde.ports.mandatsDeLaPersonne(duPartenaire(JULIE))).isEmpty();
            monde.comptesSansSecondFacteur.remove(JULIE);
            assertThat(monde.portail.consulter(duPartenaire(JULIE)).partenaire().libelle()).isEqualTo("EÉSAD de la Côte");
        }

        @Test
        @DisplayName("hors des plages d'accès du type, le portail est fermé (mercredi 15 h, plage du week-end)")
        void plages() {
            mandatDeLouise();
            monde.regler("EESAD", avec(TOUTES, Set.of(), List.of(new PlageDAcces(
                    EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY), LocalTime.of(8, 0), LocalTime.of(17, 0)))));

            assertThatThrownBy(() -> monde.portail.consulter(duPartenaire(JULIE))).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("à cette heure");
            assertThat(monde.ports.mandatsDeLaPersonne(duPartenaire(JULIE))).isEmpty();
        }

        @Test
        @DisplayName("au-delà de la durée maximale du type, le mandat ne se lit ni ne s'écrit plus au portail")
        void dureeDuMandat() {
            Mandat mandat = mandatDeLouise();
            monde.regler("EESAD", MondeDesPartenaires.avecDuree(MondeDesPartenaires.reglesOuvertes(TOUTES), 5));
            assertThat(monde.ports.mandatsDeLaPersonne(duPartenaire(JULIE))).hasSize(1);

            monde.avancer(Duration.ofDays(5));

            assertThat(monde.portail.consulter(duPartenaire(JULIE)).mandats()).singleElement().satisfies(vue -> {
                assertThat(vue.nomUsager()).isEqualTo(RedactionDesPartenaires.MANDAT_HORS_DUREE);
                assertThat(vue.partageAdmis()).isFalse();
                assertThat(vue.objet()).isNull();
                assertThat(vue.messages()).isEmpty();
            });
            assertThatThrownBy(() -> monde.portail.ecrire(duPartenaire(JULIE), mandat.identifiant().toString(), "Bonjour"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("(5 jours)");
            assertThat(monde.ports.mandatsDeLaPersonne(duPartenaire(JULIE))).as("confirmation fermée").isEmpty();
        }

        @Test
        @DisplayName("le nombre maximal de comptes du type refuse le compte de trop")
        void comptesMaximum() {
            monde.regler("EESAD", new ReglesDuTypeDePartenaire(TOUTES, Set.of(), Set.of(), Set.of(), Optional.empty(),
                    null, touteHeure(), Optional.of(1), true));

            assertThatThrownBy(() -> monde.rattacher(eesad, "eesad.marc")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("(1)");
            monde.repertoire.retirer(administration(), eesad.toString(), monde.repertoire.consulter(pilote(),
                    eesad.toString()).comptes().getFirst().identifiant(), "Départ");
            monde.rattacher(eesad, "eesad.marc");
            assertThat(monde.repertoire.consulter(pilote(), eesad.toString()).comptes()).hasSize(2);
        }
    }

    @Nested
    @DisplayName("administration des règles")
    class Administration {

        private final UUID documents = MondeDesPartenaires.CATEGORIE_DEPOSABLE.valeur();
        private AdministrerLesReglesDesTypes administrer;

        @BeforeEach
        void preparer() {
            administrer = new AdministrerLesReglesDesTypes(monde.sources,
                    contexte -> List.of(new Categorie(documents.toString(), "Document clinique")));
        }

        private ContexteAutorisation admin() {
            return new ContexteAutorisation("admin", ICI, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION),
                    Set.of(AdministrerLesReglesDesTypes.ADMINISTRER));
        }

        private String type(String code) {
            return monde.valeur(ReferentielsDesPartenaires.TYPE, code).toString();
        }

        private CommandeRegles commande(String motif) {
            return new CommandeRegles(List.of("MESSAGES", "ORIENTATIONS"), List.of("NOM_DE_L_USAGER"),
                    List.of(documents), List.of(documents), 90, TOTP,
                    List.of(new CommandePlage(List.of("MONDAY", "FRIDAY"), "08:00", "17:30")), 3, false, motif);
        }

        @Test
        @DisplayName("l'administration lit chaque type et ses règles; un type jamais réglé a les règles fermées")
        void consulter() {
            VueReglesDesTypes vue = administrer.consulter(admin());

            assertThat(vue.fonctions()).hasSize(FonctionDuPortail.values().length);
            assertThat(vue.renseignements()).hasSize(RenseignementDuDossier.values().length);
            assertThat(vue.categoriesDePieces()).extracting(c -> c.libelle()).containsExactly("Document clinique");
            assertThat(vue.types()).extracting(t -> t.type().libelle()).contains("Type sans portail");
            VueType ferme = vue.types().stream().filter(t -> t.type().libelle().equals("Type sans portail"))
                    .findFirst().orElseThrow();
            assertThat(ferme.regle()).isFalse();
            assertThat(ferme.version()).isNull();
            assertThat(ferme.regles().fonctions()).isEmpty();
            assertThat(ferme.regles().comptesMaximum()).isZero();
            assertThat(ferme.regles().secondFacteur()).isEqualTo("APPLICATION_D_AUTHENTIFICATION");
            VueType eesadVu = vue.types().stream().filter(t -> t.type().identifiant().equals(type("EESAD")))
                    .findFirst().orElseThrow();
            assertThat(eesadVu.regle()).isTrue();
            assertThat(eesadVu.version().numero()).isEqualTo(1);
            assertThat(eesadVu.regles().piecesVisibles()).extracting(c -> c.libelle())
                    .containsExactly("Catégorie retirée");
        }

        @Test
        @DisplayName("publier crée la version suivante, signée et motivée; la même règle n'en crée pas")
        void publier() {
            VueReglesDesTypes vue = administrer.publier(admin(), type("FERME"), commande("Entente RI 2027"));

            VueType publie = vue.types().stream().filter(t -> t.type().identifiant().equals(type("FERME")))
                    .findFirst().orElseThrow();
            assertThat(publie.version().numero()).isEqualTo(1);
            assertThat(publie.version().par()).isEqualTo("admin");
            assertThat(publie.version().motif()).isEqualTo("Entente RI 2027");
            assertThat(publie.regles().fonctions()).containsExactly("ORIENTATIONS", "MESSAGES");
            assertThat(publie.regles().piecesVisibles()).extracting(c -> c.libelle()).containsExactly("Document clinique");
            assertThat(publie.regles().plages()).singleElement().satisfies(plage -> {
                assertThat(plage.jours()).containsExactly("MONDAY", "FRIDAY");
                assertThat(plage.debut()).isEqualTo("08:00");
                assertThat(plage.fin()).isEqualTo("17:30");
            });
            assertThat(publie.regles().dureeMaximaleDuMandat()).isEqualTo(90);
            assertThat(publie.regles().comptesMaximum()).isEqualTo(3);
            assertThat(publie.regles().approbationDesServicesDeclares()).isFalse();
            assertThatThrownBy(() -> administrer.publier(admin(), type("FERME"), commande("Encore")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("aucune version");

            administrer.publier(admin(), type("FERME"), new CommandeRegles(List.of(), null, null, null, null, TOTP,
                    null, null, true, "Retour aux règles fermées"));
            assertThat(administrer.versions(admin(), type("FERME"))).extracting(v -> v.numero()).containsExactly(2, 1);
            assertThat(administrer.versions(admin(), type("FERME")).getFirst().regles().comptesMaximum()).isNull();
        }

        @Test
        @DisplayName("refuse sans permission, un type inconnu, une saisie incomplète, une valeur ou une heure inconnue")
        void refus() {
            String ferme = type("FERME");
            assertThatThrownBy(() -> administrer.consulter(pilote())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> administrer.publier(duPartenaire(JULIE), ferme, commande("x")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> administrer.versions(administration(), ferme)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> administrer.publier(admin(), UUID.randomUUID().toString(), commande("x")))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> administrer.publier(admin(), "pas-un-uuid", commande("x")))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> administrer.publier(admin(), ferme, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Saisissez les règles");
            assertThatThrownBy(() -> administrer.publier(admin(), ferme, new CommandeRegles(null, null, null, null,
                    null, null, null, null, true, "x"))).hasMessageContaining("second facteur");
            assertThatThrownBy(() -> administrer.publier(admin(), ferme, new CommandeRegles(null, null, null, null,
                    null, "AUCUN", null, null, true, "x"))).as("« aucun » n'est pas une valeur")
                    .hasMessageContaining("« AUCUN »");
            assertThatThrownBy(() -> administrer.publier(admin(), ferme, new CommandeRegles(null, null, null, null,
                    null, TOTP, null, null, null, "x"))).hasMessageContaining("approbation");
            assertThatThrownBy(() -> administrer.publier(admin(), ferme, new CommandeRegles(List.of("TOUT"), null,
                    null, null, null, TOTP, null, null, true, "x"))).hasMessageContaining("« TOUT »");
            assertThatThrownBy(() -> administrer.publier(admin(), ferme, new CommandeRegles(null, null,
                    List.of(UUID.randomUUID()), null, null, TOTP, null, null, true, "x")))
                    .hasMessageContaining("catégories de pièces actives");
            assertThatThrownBy(() -> administrer.publier(admin(), ferme, new CommandeRegles(null, null, null, null,
                    null, TOTP, List.of(new CommandePlage(List.of("MONDAY"), "8h", "17:00")), null, true, "x")))
                    .hasMessageContaining("HH:MM");
            assertThatThrownBy(() -> administrer.publier(admin(), ferme, new CommandeRegles(null, null, null, null,
                    null, TOTP, List.of(new CommandePlage(List.of("MONDAY"), null, "17:00")), null, true, "x")))
                    .hasMessageContaining("HH:MM");
            assertThatThrownBy(() -> administrer.publier(admin(), ferme, new CommandeRegles(null, null, null, null,
                    null, TOTP, null, null, true, " "))).hasMessageContaining("pourquoi");
        }

        @Test
        @DisplayName("une version publiée entre-temps fait refuser la publication")
        void concurrence() {
            AdministrerLesReglesDesTypes concurrent = new AdministrerLesReglesDesTypes(new SourcesDesPartenaires(
                    monde.sources.partenaires(), monde.sources.mandats(), monde.sources.ailleurs(),
                    monde.sources.referentiels(), monde.sources.calendrier(), monde.sources.identifiants(),
                    new SourcesDesPartenaires.ReglesParType(new ca.vinaitsolution.telesoin.application.doubles
                            .ReglesDesTypesEnMemoire() {
                        @Override
                        public boolean publier(ca.vinaitsolution.telesoin.domain.partenaire.VersionDesReglesDuType v) {
                            return false;
                        }
                    }, compte -> false)), contexte -> List.of());

            assertThatThrownBy(() -> concurrent.publier(admin(), type("FERME"), new CommandeRegles(null, null, null,
                    null, null, TOTP, null, null, true, "x"))).hasMessageContaining("rechargez");
        }
    }
}
