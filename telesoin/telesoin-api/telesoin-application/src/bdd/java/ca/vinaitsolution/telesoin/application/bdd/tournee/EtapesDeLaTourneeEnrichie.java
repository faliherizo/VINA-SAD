package ca.vinaitsolution.telesoin.application.bdd.tournee;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.tournee.CommandeDeSaisie;
import ca.vinaitsolution.telesoin.application.tournee.FormulairesDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.PreuveDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeConfirmation;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeFormulaire;
import ca.vinaitsolution.telesoin.application.tournee.SynchroniserLesSaisies;
import ca.vinaitsolution.telesoin.application.tournee.TelechargerLaTournee;
import ca.vinaitsolution.telesoin.application.tournee.UniteDeTravail;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VuePaquet;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueResultat;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DossierDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeSaisie;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.PlanDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import ca.vinaitsolution.telesoin.domain.tournee.VisiteDeTournee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Étapes des formulaires, de la preuve et des plans emportés hors ligne (US-476 à US-478, ADR-0118). */
public class EtapesDeLaTourneeEnrichie {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("BDD-TERRAIN");
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final Instant SAISIE = MAINTENANT.minusSeconds(3600);
    private static final CalendrierDesEtablissements CALENDRIER =
            etablissement -> Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"));
    private static final IdentifiantUsager JEANNE = new IdentifiantUsager(new UUID(9, 1));
    private static final UUID CHEZ_JEANNE = new UUID(9, 2);

    private final Map<UUID, Integer> versions = new HashMap<>();
    private final Map<UUID, OperationRecue> journal = new HashMap<>();
    private final List<SaisieDeConfirmation> confirmations = new ArrayList<>();
    private final List<String> formulairesRecus = new ArrayList<>();
    private final List<String> taches = new ArrayList<>();
    private TelechargerLaTournee telecharger;
    private SynchroniserLesSaisies synchroniser;
    private VuePaquet paquet;
    private List<VueResultat> resultats = List.of();

    private static ContexteAutorisation intervenante() {
        return new ContexteAutorisation("inf.bdd", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT),
                Set.of("terrain.tournee.consulter", "terrain.saisies.synchroniser"));
    }

    @Etantdonné("une visite chez Jeanne, qui a un formulaire simple, un formulaire à calculs et un plan en vigueur")
    public void visite() {
        OccurrencesDeTerrain occurrences = new OccurrencesDeTerrain() {
            @Override
            public Optional<IdentifiantUsager> usagerDe(ContexteAutorisation contexte, UUID occurrence) {
                return Optional.of(JEANNE);
            }

            @Override
            public int versionDuService(ContexteAutorisation contexte, UUID occurrence) {
                return versions.getOrDefault(occurrence, 0);
            }

            @Override
            public List<String> mecanismes(ContexteAutorisation contexte, UUID occurrence) {
                return List.of("PAR_L_INTERVENANT", "SIGNATURE_DE_L_USAGER");
            }
        };
        FormulairesDeTerrain formulaires = new FormulairesDeTerrain() {
            @Override
            public List<FormulaireDeTournee> applicables(ContexteAutorisation contexte, IdentifiantUsager usager) {
                List<FormulaireDeTournee.QuestionDeTournee> questions = List.of(
                        new FormulaireDeTournee.QuestionDeTournee("Q1", "Chute?", null, "OUI_NON", true, null, null),
                        new FormulaireDeTournee.QuestionDeTournee("Q2", "Combien?", null, "NUMERIQUE", false, null,
                                new FormulaireDeTournee.ConditionDeTournee("Q1", List.of("OUI"))));
                return List.of(new FormulaireDeTournee("CHUTES", 2, "Risque de chute", true, questions),
                        new FormulaireDeTournee("BRADEN", 1, "Échelle de Braden", false, questions));
            }

            @Override
            public void remplir(ContexteAutorisation contexte, IdentifiantUsager usager, SaisieDeFormulaire saisie,
                                Instant rempliA) {
                if (saisie.numeroVersion() != 2) {
                    throw new RegleMetierViolee("« Risque de chute » a été republié depuis.");
                }
                formulairesRecus.add(saisie.code() + "/" + saisie.numeroVersion() + "/" + rempliA);
            }
        };
        PlanDeTournee plan = new PlanDeTournee("PTI", "Plan SAD", 1, LocalDate.of(2027, 1, 1), List.of(
                new PlanDeTournee.Element("Chutes", "Marcher", "Aide technique", LocalDate.of(2027, 4, 1), null)));
        telecharger = new TelechargerLaTournee(new TelechargerLaTournee.Lectures(
                (contexte, du, au) -> List.of(new VisiteDeTournee(CHEZ_JEANNE, LocalDate.of(2027, 3, 1),
                        new VisiteDeTournee.Horaire("09:00", "10:00"),
                        new VisiteDeTournee.Prestation("Domicile", "Soins", "Domicile"), Optional.of(JEANNE), false)),
                (contexte, usagers) -> Map.of(JEANNE, new DossierDeTournee(JEANNE, "Jeanne", Optional.empty(),
                        List.of(), List.of("Plan SAD"), List.of(plan))),
                occurrences, contexte -> new ListesDeSaisie(List.of(), List.of(), List.of()),
                (contexte, jour) -> Optional.empty(), formulaires),
                CALENDRIER, etablissement -> ReglesDeLaTournee.parDefaut());
        UniteDeTravail directe = new UniteDeTravail() {
            @Override
            public <T> T executer(Supplier<T> travail) {
                return travail.get();
            }
        };
        synchroniser = new SynchroniserLesSaisies(new SynchroniserLesSaisies.Rejeu(occurrences,
                (contexte, occurrence, saisie) -> {
                    confirmations.add(saisie);
                    versions.merge(occurrence, 1, Integer::sum);
                }, (contexte, usager, saisie) -> UUID.randomUUID().toString(), formulaires, (contexte, occurrence, libelle, client) -> {
                    taches.add(libelle);
                    return client;
                }), journal(), new SynchroniserLesSaisies.Moyens(directe, CALENDRIER, UUID::randomUUID));
    }

    private DepotOperationsDeTerrain journal() {
        return new DepotOperationsDeTerrain() {
            @Override
            public Optional<OperationRecue> recue(OperationRecue.Emetteur emetteur, UUID identifiantClient) {
                return Optional.ofNullable(journal.get(identifiantClient));
            }

            @Override
            public void consigner(OperationRecue recue) {
                journal.put(recue.operation().identifiantClient(), recue);
            }
        };
    }

    private void synchroniser(CommandeDeSaisie... saisies) {
        resultats = synchroniser.synchroniser(intervenante(), List.of(saisies)).resultats();
    }

    private static CommandeDeSaisie confirmation(UUID client, PreuveDeTerrain preuve) {
        return new CommandeDeSaisie(new OperationDeTerrain(client, NatureDOperation.CONFIRMATION_DE_SERVICE,
                CHEZ_JEANNE, 0, SAISIE), new SaisieDeConfirmation(new UUID(3, 3), LocalDateTime.of(2027, 3, 1, 9, 0),
                LocalDateTime.of(2027, 3, 1, 9, 50), 50, null, null, preuve), null);
    }

    @Quand("l'intervenante télécharge sa tournée enrichie")
    public void telecharge() {
        paquet = telecharger.telecharger(intervenante());
    }

    @Alors("le paquet décrit le formulaire {string} avec {int} questions et {string} sans question")
    public void formulaires(String simple, int questions, String enLigne) {
        assertThat(paquet.formulaires()).extracting(FormulaireDeTournee::code).containsExactly(simple, enLigne);
        assertThat(paquet.formulaires().get(0).questions()).hasSize(questions);
        assertThat(paquet.formulaires().get(1).questions()).isEmpty();
        assertThat(paquet.dossiers().getFirst().formulaires()).containsExactly(simple, enLigne);
    }

    @Alors("le dossier de Jeanne porte le plan {string} avec {int} élément échu le {string}")
    public void plan(String titre, int elements, String echeance) {
        PlanDeTournee plan = paquet.dossiers().getFirst().plansALire().getFirst();
        assertThat(plan.titre()).isEqualTo(titre);
        assertThat(plan.elements()).hasSize(elements);
        assertThat(plan.elements().getFirst().echeance()).isEqualTo(LocalDate.parse(echeance));
    }

    @Alors("la visite offre les mécanismes {string}")
    public void mecanismes(String attendus) {
        assertThat(paquet.visites().getFirst().mecanismes()).containsExactlyElementsOf(
                Arrays.asList(attendus.split(", ")));
    }

    @Quand("l'intervenante synchronise le formulaire {string} version {int} rempli hors ligne")
    public void formulaire(String code, int version) {
        synchroniser(new CommandeDeSaisie(new OperationDeTerrain(UUID.randomUUID(), NatureDOperation.FORMULAIRE,
                CHEZ_JEANNE, 0, SAISIE), null, null, new SaisieDeFormulaire(code, version, Map.of("Q1", "NON"))));
    }

    @Alors("la saisie est {string}")
    public void issue(String issue) {
        assertThat(resultats.getLast().issue().name()).isEqualTo(issue);
    }

    @Alors("le module des formulaires a reçu {string} version {int} daté de la saisie")
    public void formulaireRecu(String code, int version) {
        assertThat(formulairesRecus).containsExactly(code + "/" + version + "/" + SAISIE);
    }

    @Alors("une tâche de réconciliation est ouverte")
    public void tache() {
        assertThat(taches).singleElement().asString().contains("(formulaire)");
    }

    @Quand("l'intervenante synchronise deux fois la confirmation signée par {string}")
    public void signeeDeuxFois(String signataire) {
        UUID client = UUID.randomUUID();
        PreuveDeTerrain preuve = new PreuveDeTerrain(new PreuveDeTerrain.Signature(signataire, "USAGER", null), null);
        synchroniser(confirmation(client, preuve));
        synchroniser(confirmation(client, preuve));
    }

    @Alors("la confirmation a été rejouée {int} fois avec la signature de {string}")
    public void rejouee(int fois, String signataire) {
        assertThat(confirmations).hasSize(fois)
                .allSatisfy(saisie -> assertThat(saisie.preuve().signature().signataire()).isEqualTo(signataire));
    }

    @Alors("la seconde réception est dite déjà reçue")
    public void dejaRecue() {
        assertThat(resultats.getLast().dejaRecue()).isTrue();
    }

    @Etantdonné("la visite chez Jeanne confirmée par un collègue depuis le téléchargement")
    public void devancee() {
        versions.put(CHEZ_JEANNE, 1);
    }

    @Quand("l'intervenante synchronise la confirmation géolocalisée à {double}, {double}")
    public void geolocalisee(double latitude, double longitude) {
        synchroniser(confirmation(UUID.randomUUID(), new PreuveDeTerrain(null,
                new PreuveDeTerrain.Position(latitude, longitude, 12.0, null))));
    }

    @Alors("la saisie conservée dit {string} sans {string} ni {string}")
    public void conservee(String attendu, String latitude, String longitude) {
        OperationRecue recue = journal.values().iterator().next();
        String contenu = recue.issue().contenu().orElseThrow() + recue.issue().rejouable().orElseThrow();
        assertThat(contenu).contains(attendu).doesNotContain(latitude, longitude);
    }
}
