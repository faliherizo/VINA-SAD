package ca.vinaitsolution.telesoin.application.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VuePaquet;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueResultat;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DossierDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.IssueDeLOperation;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeSaisie;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.PreremplissageDeTournee;
import ca.vinaitsolution.telesoin.domain.route.ReglesDeLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import ca.vinaitsolution.telesoin.domain.tournee.TrajetDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.VisiteDeTournee;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lot F — critères 6.4, 6.8 et 6.9 du Devis (ADR-0050) : le paquet de tournée et la synchronisation par lot,
 * sur des ports en mémoire. Les modules voisins sont des doublures : ce qui est essayé ici, c'est la décision
 * de la tournée — quoi emporter, quoi rejouer, quand ouvrir une tâche, quoi garder.
 */
@DisplayName("Tournée hors ligne : paquet et synchronisation (critères 6.4, 6.8, 6.9)")
class TourneeApplicationTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ICI");
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2027, 3, 1);
    private static final IdentifiantUsager JEANNE = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager PAUL = new IdentifiantUsager(UUID.randomUUID());
    private static final UUID VISITE = UUID.randomUUID();
    private static final UUID ANNULEE = UUID.randomUUID();
    private static final UUID REUNION = UUID.randomUUID();
    private static final CalendrierDesEtablissements CALENDRIER =
            etablissement -> Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"));

    private final Map<UUID, Integer> versions = new HashMap<>();
    private final Map<UUID, Optional<IdentifiantUsager>> usagers = new HashMap<>();
    private final List<String> rejoues = new ArrayList<>();
    private final JournalEnMemoire journal = new JournalEnMemoire();
    private RuntimeException refusDeLaConfirmation;
    private RuntimeException refusDeLaNote;
    private RuntimeException refusDeLaTache;
    private List<LocalDate> joursLus;

    private SynchroniserLesSaisies synchroniser;
    private TelechargerLaTournee telecharger;

    private static ContexteAutorisation intervenante(String... permissions) {
        return new ContexteAutorisation("inf.terrain", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT),
                Set.of(permissions));
    }

    private static ContexteAutorisation autorisee() {
        return intervenante(TelechargerLaTournee.CONSULTER, SynchroniserLesSaisies.SYNCHRONISER);
    }

    private final OccurrencesDeTerrain occurrences = new OccurrencesDeTerrain() {
        @Override
        public Optional<IdentifiantUsager> usagerDe(ContexteAutorisation contexte, UUID occurrence) {
            Optional<IdentifiantUsager> usager = usagers.get(occurrence);
            if (usager == null) {
                throw new RessourceIntrouvable("Aucune visite de ce numéro dans votre tournée.");
            }
            return usager;
        }

        @Override
        public int versionDuService(ContexteAutorisation contexte, UUID occurrence) {
            return versions.getOrDefault(occurrence, 0);
        }
    };

    /** Journal des opérations en mémoire, par intervenant et identifiant client. */
    private static final class JournalEnMemoire implements DepotOperationsDeTerrain {

        private final Map<String, OperationRecue> lignes = new HashMap<>();

        @Override
        public Optional<OperationRecue> recue(OperationRecue.Emetteur emetteur, UUID identifiantClient) {
            return Optional.ofNullable(lignes.get(emetteur.intervenant() + identifiantClient));
        }

        @Override
        public void consigner(OperationRecue recue) {
            lignes.put(recue.emetteur().intervenant() + recue.operation().identifiantClient(), recue);
        }
    }

    @BeforeEach
    void preparer() {
        usagers.put(VISITE, Optional.of(JEANNE));
        usagers.put(REUNION, Optional.empty());
        UniteDeTravail directe = new UniteDeTravail() {
            @Override
            public <T> T executer(Supplier<T> travail) {
                return travail.get();
            }
        };
        synchroniser = new SynchroniserLesSaisies(new SynchroniserLesSaisies.Rejeu(occurrences,
                (contexte, occurrence, saisie) -> {
                    if (refusDeLaConfirmation != null) {
                        throw refusDeLaConfirmation;
                    }
                    rejoues.add("confirmation " + occurrence);
                    versions.merge(occurrence, 1, Integer::sum);
                },
                (contexte, usager, saisie) -> {
                    if (refusDeLaNote != null) {
                        throw refusDeLaNote;
                    }
                    rejoues.add("note " + usager);
                    return UUID.randomUUID().toString();
                },
                (contexte, occurrence, libelle, identifiantClient) -> {
                    if (refusDeLaTache != null) {
                        throw refusDeLaTache;
                    }
                    rejoues.add("tâche " + libelle);
                    return identifiantClient;
                }), journal, new SynchroniserLesSaisies.Moyens(directe, CALENDRIER, UUID::randomUUID));
        telecharger = new TelechargerLaTournee(new TelechargerLaTournee.Lectures(
                (contexte, du, au) -> {
                    joursLus = List.of(du, au);
                    return List.of(visite(VISITE, Optional.of(JEANNE), false),
                            visite(ANNULEE, Optional.of(PAUL), true), visite(REUNION, Optional.empty(), false));
                },
                (contexte, demandes) -> Map.of(JEANNE, new DossierDeTournee(JEANNE, "Jeanne T.",
                        Optional.of("12, rue des Pins, Gaspé"), List.of("Animal : chien en liberté"),
                        List.of("Maintien à domicile — Bain assisté (deux fois par semaine)"))),
                occurrences,
                contexte -> new ListesDeSaisie(List.of(new ListesDeSaisie.Choix("r", "Réalisé", "REALISE", false)),
                        List.of(), List.of()), (contexte, jour) -> Optional.empty()),
                CALENDRIER, etablissement -> new ReglesDeLaTournee(1, Duration.ofHours(12)));
    }

    private static VisiteDeTournee visite(UUID occurrence, Optional<IdentifiantUsager> usager, boolean annulee) {
        return new VisiteDeTournee(occurrence, AUJOURD_HUI, new VisiteDeTournee.Horaire("09:00", "10:00"),
                new VisiteDeTournee.Prestation("Domicile", "Soins d'hygiène", "Domicile"), usager, annulee);
    }

    private static CommandeDeSaisie confirmation(UUID client, UUID occurrence, int version) {
        return new CommandeDeSaisie(new OperationDeTerrain(client, NatureDOperation.CONFIRMATION_DE_SERVICE,
                occurrence, version, MAINTENANT.minusSeconds(1800)),
                new SaisieDeConfirmation(UUID.randomUUID(), LocalDateTime.of(2027, 3, 1, 9, 0),
                        LocalDateTime.of(2027, 3, 1, 10, 0), 60, null, null), null);
    }

    private static CommandeDeSaisie note(UUID client, UUID occurrence) {
        return new CommandeDeSaisie(new OperationDeTerrain(client, NatureDOperation.NOTE_D_INTERVENTION, occurrence,
                0, MAINTENANT.minusSeconds(1800)), null,
                new SaisieDeNote(UUID.randomUUID(), "Bain donné, peau intacte.", 45, MAINTENANT.minusSeconds(3600)));
    }

    private VueResultat seul(CommandeDeSaisie saisie) {
        return synchroniser.synchroniser(autorisee(), List.of(saisie)).resultats().getFirst();
    }

    @Nested
    @DisplayName("Le paquet de tournée")
    class Paquet {

        @Test
        @DisplayName("emporte les visites des jours réglés et, des usagers visités, seulement ce qu'exige la visite")
        void emporte() {
            versions.put(VISITE, 1);

            VuePaquet paquet = telecharger.telecharger(autorisee());

            assertThat(joursLus).containsExactly(AUJOURD_HUI, AUJOURD_HUI.plusDays(1));
            assertThat(paquet.intervenant()).isEqualTo("inf.terrain");
            assertThat(paquet.telechargeA()).isEqualTo(MAINTENANT);
            assertThat(paquet.expireA()).isEqualTo(MAINTENANT.plus(Duration.ofHours(12)));
            assertThat(paquet.visites()).extracting(VuesDeLaTournee.VueVisite::occurrence)
                    .containsExactly(VISITE.toString(), ANNULEE.toString(), REUNION.toString());
            assertThat(paquet.visites().getFirst().versionDuService()).isEqualTo(1);
            assertThat(paquet.visites().getFirst().usager()).isEqualTo(JEANNE.toString());
            assertThat(paquet.visites().get(1).annulee()).isTrue();
            assertThat(paquet.visites().get(2).usager()).isNull();
            assertThat(paquet.dossiers()).singleElement().satisfies(dossier -> {
                assertThat(dossier.nom()).isEqualTo("Jeanne T.");
                assertThat(dossier.adresse()).contains("Gaspé");
                assertThat(dossier.consignes()).containsExactly("Animal : chien en liberté");
                assertThat(dossier.plans()).hasSize(1);
            });
            assertThat(paquet.listes().statuts()).hasSize(1);
            assertThat(paquet.trajet()).as("aucune route ce jour-là : pas de carte").isNull();
            assertThat(paquet.traceExecutee()).as("ADR-0207 : rien n'est relevé tant que l'organisme n'a rien décidé")
                    .isEqualTo(new VuesDeLaTournee.VueRecueilDeLaTrace(false, 50));
        }

        @Test
        @DisplayName("critère 6.6 : le paquet annonce le recueil du tracé allumé par l'établissement, et sa grille")
        void traceAnnoncee() {
            TelechargerLaTournee allumee = new TelechargerLaTournee(new TelechargerLaTournee.Lectures(
                    (contexte, du, au) -> List.of(), (contexte, demandes) -> Map.of(), occurrences,
                    contexte -> new ListesDeSaisie(null, null, null), (contexte, jour) -> Optional.empty()),
                    CALENDRIER, etablissement -> ReglesDeLaTournee.parDefaut(),
                    etablissement -> new ReglesDeLaTraceExecutee(true, 7, 100));

            assertThat(allumee.telecharger(autorisee()).traceExecutee())
                    .isEqualTo(new VuesDeLaTournee.VueRecueilDeLaTrace(true, 100));
        }

        private TelechargerLaTournee avecTrajet(List<VisiteDeTournee> visites, TrajetDeTournee trajet,
                                                List<LocalDate> joursDuTrajet) {
            return new TelechargerLaTournee(new TelechargerLaTournee.Lectures((contexte, du, au) -> visites,
                    (contexte, demandes) -> Map.of(), occurrences, contexte -> new ListesDeSaisie(null, null, null),
                    (contexte, jour) -> {
                        joursDuTrajet.add(jour);
                        return Optional.of(trajet);
                    }), CALENDRIER, etablissement -> new ReglesDeLaTournee(1, Duration.ofHours(12)));
        }

        private static TrajetDeTournee.Arret arret(UUID occurrence, double latitude) {
            return new TrajetDeTournee.Arret(occurrence, new TrajetDeTournee.Position(latitude, -68.5));
        }

        @Test
        @DisplayName("critère 6.4 : la route d'aujourd'hui part avec le paquet — départ, visites numérotées, tracé")
        void trajet() {
            List<LocalDate> jours = new ArrayList<>();
            TrajetDeTournee route = new TrajetDeTournee(new TrajetDeTournee.Position(48.4489, -68.523),
                    List.of(arret(REUNION, 48.44), arret(VISITE, 48.43)), Optional.of("_p~iF~ps|U"));

            VuePaquet paquet = avecTrajet(List.of(visite(VISITE, Optional.of(JEANNE), false),
                    visite(REUNION, Optional.empty(), false)), route, jours).telecharger(autorisee());

            assertThat(jours).containsExactly(AUJOURD_HUI);
            assertThat(paquet.trajet().jour()).isEqualTo(AUJOURD_HUI);
            assertThat(paquet.trajet().departLatitude()).isEqualTo(48.4489);
            assertThat(paquet.trajet().departLongitude()).isEqualTo(-68.523);
            assertThat(paquet.trajet().arrets()).containsExactly(
                    new VuesDeLaTournee.VueArret(REUNION.toString(), 1, 48.44, -68.5),
                    new VuesDeLaTournee.VueArret(VISITE.toString(), 2, 48.43, -68.5));
            assertThat(paquet.trajet().trace()).isEqualTo("_p~iF~ps|U");
        }

        @Test
        @DisplayName("minimisation : une visite annulée ou d'un autre jour quitte la carte, et le tracé qui y menait aussi")
        void trajetMinimise() {
            UUID demain = UUID.randomUUID();
            TrajetDeTournee route = new TrajetDeTournee(new TrajetDeTournee.Position(48.4489, -68.523),
                    List.of(arret(VISITE, 48.43), arret(ANNULEE, 48.42), arret(demain, 48.41)),
                    Optional.of("_p~iF~ps|U"));
            VisiteDeTournee duLendemain = new VisiteDeTournee(demain, AUJOURD_HUI.plusDays(1),
                    new VisiteDeTournee.Horaire("09:00", "10:00"),
                    new VisiteDeTournee.Prestation("Domicile", "Soins", "Domicile"), Optional.empty(), false);

            VuePaquet paquet = avecTrajet(List.of(visite(VISITE, Optional.of(JEANNE), false),
                    visite(ANNULEE, Optional.of(PAUL), true), duLendemain), route, new ArrayList<>())
                    .telecharger(autorisee());

            assertThat(paquet.trajet().arrets()).extracting(VuesDeLaTournee.VueArret::occurrence, VuesDeLaTournee.VueArret::rang)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple(VISITE.toString(), 1));
            assertThat(paquet.trajet().trace()).isNull();
            assertThat(avecTrajet(List.of(visite(ANNULEE, Optional.of(PAUL), true)), route, new ArrayList<>())
                    .telecharger(autorisee()).trajet()).as("aucune visite emportée : pas de carte").isNull();
        }

        @Test
        @DisplayName("une journée sans visite n'interroge aucun dossier")
        void sansVisite() {
            TelechargerLaTournee vide = new TelechargerLaTournee(new TelechargerLaTournee.Lectures(
                    (contexte, du, au) -> List.of(), (contexte, demandes) -> {
                        throw new AssertionError("aucun dossier à lire");
                    }, occurrences, contexte -> new ListesDeSaisie(null, null, null), (contexte, jour) -> {
                        throw new AssertionError("aucune visite : aucun trajet à lire");
                    }),
                    CALENDRIER, etablissement -> ReglesDeLaTournee.parDefaut());

            VuePaquet paquet = vide.telecharger(autorisee());

            assertThat(paquet.visites()).isEmpty();
            assertThat(paquet.dossiers()).isEmpty();
            assertThat(paquet.au()).isEqualTo(paquet.du());
        }

        @Test
        @DisplayName("ADR-0143 : les valeurs du dossier partent pour les seuls formulaires que l'appareil remplira, "
                + "lues à l'instant de la composition")
        void preremplissages() {
            List<List<String>> demandes = new ArrayList<>();
            FormulaireDeTournee identite = new FormulaireDeTournee("IDENTITE", 1, "Identité", true, 0, List.of(),
                    List.of(), List.of());
            FormulaireDeTournee plaies = new FormulaireDeTournee("PLAIES", 1, "Plaies", true, 1, List.of(), List.of(),
                    List.of());
            FormulairesDeTerrain formulaires = new FormulairesDeTerrain() {
                @Override
                public List<FormulaireDeTournee> applicables(ContexteAutorisation contexte, IdentifiantUsager usager) {
                    return List.of(identite, plaies);
                }

                @Override
                public List<PreremplissageDeTournee> preremplissages(ContexteAutorisation contexte,
                                                                     IdentifiantUsager usager,
                                                                     List<FormulaireDeTournee> emportes, Instant lueA) {
                    demandes.add(emportes.stream().map(FormulaireDeTournee::code).toList());
                    return List.of(new PreremplissageDeTournee("IDENTITE", "NOM", "Nom (fiche de l'usager)",
                            "Jeanne Lavoie", lueA));
                }

                @Override
                public void remplir(ContexteAutorisation contexte, IdentifiantUsager usager,
                                    SaisieDeFormulaire saisie, Instant rempliA) {
                    throw new AssertionError("aucun rejeu ici");
                }
            };
            TelechargerLaTournee avecFormulaires = new TelechargerLaTournee(new TelechargerLaTournee.Lectures(
                    (contexte, du, au) -> List.of(visite(VISITE, Optional.of(JEANNE), false)),
                    (contexte, usagers) -> Map.of(JEANNE, new DossierDeTournee(JEANNE, "Jeanne T.", Optional.empty(),
                            List.of(), List.of())),
                    occurrences, contexte -> new ListesDeSaisie(null, null, null), (contexte, jour) -> Optional.empty(),
                    formulaires), CALENDRIER, etablissement -> ReglesDeLaTournee.parDefaut());

            VuePaquet ancien = avecFormulaires.telecharger(autorisee());
            VuePaquet recent = avecFormulaires.telecharger(autorisee(), 1);

            assertThat(demandes).as("un formulaire nommé sans ses questions n'emporte rien du dossier")
                    .containsExactly(List.of("IDENTITE"), List.of("IDENTITE", "PLAIES"));
            assertThat(recent.dossiers().getFirst().preremplissages()).singleElement().satisfies(valeur -> {
                assertThat(valeur.valeur()).isEqualTo("Jeanne Lavoie");
                assertThat(valeur.lueA()).isEqualTo(recent.telechargeA());
            });
            assertThat(ancien.dossiers().getFirst().formulaires()).containsExactly("IDENTITE", "PLAIES");
        }

        @Test
        @DisplayName("ADR-0143 : sans formulaire remplissable, le dossier n'est pas relu pour préremplir")
        void sansRemplissable() {
            TelechargerLaTournee sansRemplissable = new TelechargerLaTournee(new TelechargerLaTournee.Lectures(
                    (contexte, du, au) -> List.of(visite(VISITE, Optional.of(JEANNE), false)),
                    (contexte, usagers) -> Map.of(JEANNE, new DossierDeTournee(JEANNE, "Jeanne T.", Optional.empty(),
                            List.of(), List.of())),
                    occurrences, contexte -> new ListesDeSaisie(null, null, null), (contexte, jour) -> Optional.empty(),
                    new FormulairesDeTerrain() {
                        @Override
                        public List<FormulaireDeTournee> applicables(ContexteAutorisation contexte,
                                                                     IdentifiantUsager usager) {
                            return List.of(new FormulaireDeTournee("PLAIES", 1, "Plaies", true, 1, List.of(),
                                    List.of(), List.of()));
                        }

                        @Override
                        public List<PreremplissageDeTournee> preremplissages(ContexteAutorisation contexte,
                                                                             IdentifiantUsager usager,
                                                                             List<FormulaireDeTournee> emportes,
                                                                             Instant lueA) {
                            throw new AssertionError("aucun formulaire remplissable : rien à lire");
                        }

                        @Override
                        public void remplir(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            SaisieDeFormulaire saisie, Instant rempliA) {
                            throw new AssertionError("aucun rejeu ici");
                        }
                    }), CALENDRIER, etablissement -> ReglesDeLaTournee.parDefaut());

            assertThat(sansRemplissable.telecharger(autorisee()).dossiers().getFirst().preremplissages()).isEmpty();
        }

        @Test
        @DisplayName("exige la permission de consulter sa tournée")
        void permission() {
            assertThatThrownBy(() -> telecharger.telecharger(intervenante())).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("les règles se lisent dans les paramètres du module « terrain », par défaut sinon")
        void regles() {
            TreeMap<String, String> valeurs = new TreeMap<>();
            CleDeModule module = new CleDeModule(ReglesDeLaTourneeDeLEtablissement.MODULE);

            assertThat(ReglesDeLaTourneeDeLEtablissement.lire(new ConfigurationDeModule(module, valeurs)))
                    .isEqualTo(ReglesDeLaTournee.parDefaut());
            valeurs.put(ReglesDeLaTourneeDeLEtablissement.JOURS_SUIVANTS, "2");
            valeurs.put(ReglesDeLaTourneeDeLEtablissement.CONSERVATION, "8");
            assertThat(ReglesDeLaTourneeDeLEtablissement.lire(new ConfigurationDeModule(module, valeurs)))
                    .isEqualTo(new ReglesDeLaTournee(2, Duration.ofHours(8)));
        }

        @Test
        @DisplayName("ADR-0207 : le tracé de la route exécutée se règle au module « terrain »; éteint par défaut")
        void reglesDuTrace() {
            TreeMap<String, String> valeurs = new TreeMap<>();
            CleDeModule module = new CleDeModule(ReglesDeLaTourneeDeLEtablissement.MODULE);

            assertThat(ReglesDeLaTourneeDeLEtablissement.lireLaTrace(new ConfigurationDeModule(module, valeurs)))
                    .isEqualTo(ReglesDeLaTraceExecutee.eteinte());
            valeurs.put(ReglesDeLaTourneeDeLEtablissement.TRACE_EXECUTEE, "true");
            valeurs.put(ReglesDeLaTourneeDeLEtablissement.TRACE_CONSERVATION, "14");
            valeurs.put(ReglesDeLaTourneeDeLEtablissement.TRACE_PAS, "200");
            assertThat(ReglesDeLaTourneeDeLEtablissement.lireLaTrace(new ConfigurationDeModule(module, valeurs)))
                    .isEqualTo(new ReglesDeLaTraceExecutee(true, 14, 200));
        }
    }

    @Nested
    @DisplayName("La synchronisation")
    class Synchronisation {

        @Test
        @DisplayName("rejoue une confirmation à jour et une note, et les inscrit appliquées")
        void appliquee() {
            UUID premier = UUID.randomUUID();
            UUID second = UUID.randomUUID();

            List<VueResultat> resultats = synchroniser.synchroniser(autorisee(),
                    List.of(confirmation(premier, VISITE, 0), note(second, VISITE))).resultats();

            assertThat(resultats).extracting(VueResultat::issue)
                    .containsExactly(IssueDeLOperation.APPLIQUEE, IssueDeLOperation.APPLIQUEE);
            assertThat(resultats).extracting(VueResultat::dejaRecue).containsExactly(false, false);
            assertThat(resultats.getFirst().identifiantClient()).isEqualTo(premier.toString());
            assertThat(rejoues).containsExactly("confirmation " + VISITE, "note " + JEANNE);
            assertThat(journal.lignes).hasSize(2);
            assertThat(journal.lignes.values()).allSatisfy(recue -> {
                assertThat(recue.usager()).contains(JEANNE);
                assertThat(recue.issue().contenu()).as("une saisie appliquée n'est pas recopiée").isEmpty();
            });
        }

        @Test
        @DisplayName("est idempotente : un lot renvoyé ne rejoue rien et rend l'issue de la première réception")
        void idempotente() {
            UUID client = UUID.randomUUID();
            seul(confirmation(client, VISITE, 0));

            VueResultat renvoi = seul(confirmation(client, VISITE, 0));

            assertThat(renvoi.dejaRecue()).isTrue();
            assertThat(renvoi.issue()).isEqualTo(IssueDeLOperation.APPLIQUEE);
            assertThat(rejoues).hasSize(1);
            assertThat(versions).containsEntry(VISITE, 1);
        }

        @Test
        @DisplayName("un identifiant réemployé pour une autre saisie refuse le lot entier, avant tout rejeu")
        void identifiantReemploye() {
            UUID client = UUID.randomUUID();
            seul(note(client, VISITE));
            UUID neuf = UUID.randomUUID();

            assertThatThrownBy(() -> synchroniser.synchroniser(autorisee(),
                    List.of(note(neuf, VISITE), confirmation(client, VISITE, 0))))
                    .isInstanceOf(IdentifiantClientDejaEmploye.class).hasMessageContaining(client.toString());
            assertThat(rejoues).hasSize(1);
        }

        @Test
        @DisplayName("une confirmation devancée n'écrase rien : conflit conservé, tâche de réconciliation ouverte")
        void conflitDeVersion() {
            versions.put(VISITE, 1);
            UUID client = UUID.randomUUID();

            VueResultat resultat = seul(confirmation(client, VISITE, 0));

            assertThat(resultat.issue()).isEqualTo(IssueDeLOperation.EN_CONFLIT);
            assertThat(resultat.motif()).contains("version 0 attendue, 1 trouvée");
            assertThat(resultat.tache()).isEqualTo(client.toString());
            assertThat(rejoues).singleElement().asString().startsWith("tâche Saisie hors ligne à réconcilier "
                    + "(confirmation de service)");
            assertThat(versions).containsEntry(VISITE, 1);
            assertThat(journal.lignes.values()).singleElement()
                    .satisfies(recue -> assertThat(recue.issue().contenu()).hasValueSatisfying(
                            contenu -> assertThat(contenu).startsWith("Confirmation : statut")));
        }

        @Test
        @DisplayName("une règle métier qui refuse la saisie au retour du réseau en fait un conflit, sans la perdre")
        void conflitDeRegle() {
            refusDeLaNote = new RegleMetierViolee("Cet usager n'a aucun suivi ouvert.");

            VueResultat resultat = seul(note(UUID.randomUUID(), VISITE));

            assertThat(resultat.issue()).isEqualTo(IssueDeLOperation.EN_CONFLIT);
            assertThat(resultat.motif()).isEqualTo("Cet usager n'a aucun suivi ouvert.");
            assertThat(rejoues).singleElement().asString().contains("(note d'intervention)");
            assertThat(journal.lignes.values()).singleElement().satisfies(recue -> assertThat(recue.issue()
                    .contenu()).hasValueSatisfying(contenu -> assertThat(contenu).contains("Bain donné")));
        }

        @Test
        @DisplayName("le conflit reste inscrit même si la tâche de réconciliation ne peut pas s'ouvrir")
        void conflitSansTache() {
            refusDeLaConfirmation = new RegleMetierViolee("Ce service est déjà confirmé.");
            refusDeLaTache = new AccesRefuse("Permission requise absente : prise-en-charge.taches.gerer");

            VueResultat resultat = seul(confirmation(UUID.randomUUID(), VISITE, 0));

            assertThat(resultat.issue()).isEqualTo(IssueDeLOperation.EN_CONFLIT);
            assertThat(resultat.tache()).isNull();
            assertThat(journal.lignes.values()).singleElement()
                    .satisfies(recue -> assertThat(recue.issue().contenu()).isPresent());
        }

        @Test
        @DisplayName("une saisie sans droit, hors de la tournée ou sans usager est refusée, et rien n'en est gardé")
        void refusees() {
            refusDeLaConfirmation = new AccesRefuse("Seul un intervenant assigné à l'occurrence confirme.");

            List<VueResultat> resultats = synchroniser.synchroniser(autorisee(), List.of(
                    confirmation(UUID.randomUUID(), VISITE, 0), note(UUID.randomUUID(), UUID.randomUUID()),
                    note(UUID.randomUUID(), REUNION))).resultats();

            assertThat(resultats).extracting(VueResultat::issue).containsOnly(IssueDeLOperation.REFUSEE);
            assertThat(resultats).extracting(VueResultat::motif).containsExactly(
                    "Seul un intervenant assigné à l'occurrence confirme.",
                    "Aucune visite de ce numéro dans votre tournée.",
                    "Cette occurrence ne vise aucun usager : rien ne s'y saisit hors ligne.");
            assertThat(journal.lignes.values()).allSatisfy(recue -> {
                assertThat(recue.issue().contenu()).isEmpty();
                assertThat(recue.issue().tache()).isEmpty();
            });
        }

        @Test
        @DisplayName("exige sa permission, un lot décrit et des saisies qui ne sont pas datées dans l'avenir")
        void refusDuLot() {
            CommandeDeSaisie future = new CommandeDeSaisie(new OperationDeTerrain(UUID.randomUUID(),
                    NatureDOperation.NOTE_D_INTERVENTION, VISITE, 0, MAINTENANT.plus(Duration.ofHours(1))), null,
                    new SaisieDeNote(UUID.randomUUID(), "Note", 10, MAINTENANT));
            List<CommandeDeSaisie> avecUnTrou = new ArrayList<>();
            avecUnTrou.add(null);

            assertThatThrownBy(() -> synchroniser.synchroniser(intervenante(), List.of(note(UUID.randomUUID(),
                    VISITE)))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> synchroniser.synchroniser(autorisee(), null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> synchroniser.synchroniser(autorisee(), avecUnTrou))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> synchroniser.synchroniser(autorisee(), List.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("au moins une");
            assertThatThrownBy(() -> synchroniser.synchroniser(autorisee(), List.of(future)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("avenir");
            assertThat(journal.lignes).isEmpty();
        }
    }

    @Nested
    @DisplayName("Une saisie décrite")
    class Commande {

        @Test
        @DisplayName("porte la confirmation pour une confirmation, la note pour une note, et rien d'autre")
        void contenuSelonLaNature() {
            OperationDeTerrain operation = new OperationDeTerrain(UUID.randomUUID(),
                    NatureDOperation.CONFIRMATION_DE_SERVICE, VISITE, 0, MAINTENANT);
            SaisieDeConfirmation saisie = new SaisieDeConfirmation(UUID.randomUUID(), null, null, null,
                    UUID.randomUUID(), "Absent");
            SaisieDeNote texte = new SaisieDeNote(UUID.randomUUID(), "Note", 10, MAINTENANT);

            assertThat(new CommandeDeSaisie(operation, saisie, null).enClair()).contains("« Absent »");
            assertThat(new SaisieDeConfirmation(null, null, null, null, null, null).enClair()).endsWith("«  »");
            assertThatThrownBy(() -> new CommandeDeSaisie(null, saisie, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CommandeDeSaisie(operation, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new CommandeDeSaisie(operation, saisie, texte))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le libellé de la tâche est borné à cinq cents caractères")
        void libelleBorne() {
            String motif = "x".repeat(600);

            String libelle = SynchroniserLesSaisies.libelle(note(UUID.randomUUID(), VISITE), motif);

            assertThat(libelle).hasSize(SynchroniserLesSaisies.LIBELLE_MAXIMAL).endsWith("…");
        }

        @Test
        @DisplayName("un identifiant client réemployé se dit par son propre refus")
        void refusNomme() {
            assertThat(new IdentifiantClientDejaEmploye("déjà servi")).hasMessage("déjà servi");
        }
    }
}
