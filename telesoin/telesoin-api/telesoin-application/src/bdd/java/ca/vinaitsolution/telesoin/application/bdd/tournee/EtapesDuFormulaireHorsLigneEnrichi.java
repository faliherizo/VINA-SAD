package ca.vinaitsolution.telesoin.application.bdd.tournee;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationsDeSaisie;
import ca.vinaitsolution.telesoin.application.tournee.CommandeDeSaisie;
import ca.vinaitsolution.telesoin.application.tournee.FormulairesDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeFormulaire;
import ca.vinaitsolution.telesoin.application.tournee.SynchroniserLesSaisies;
import ca.vinaitsolution.telesoin.application.tournee.UniteDeTravail;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueResultat;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Étapes des dates et choix multiples remplis hors ligne (US-504, ADR-0129) : la décision du domaine, puis le rejeu
 * par la synchronisation jusqu'au vrai cas d'utilisation des formulaires, qui revalide tout.
 */
public class EtapesDuFormulaireHorsLigneEnrichi {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final Instant SAISIE = MAINTENANT.minusSeconds(3600);
    private static final CalendrierDesEtablissements CALENDRIER =
            etablissement -> Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final IdentifiantUsager JEANNE = new IdentifiantUsager(new UUID(5, 4));
    private static final UUID CHEZ_JEANNE = new UUID(5, 5);
    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf.bdd", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));

    private final DepotsEnMemoire.Questionnaires depot = new DepotsEnMemoire.Questionnaires();
    private final Map<UUID, OperationRecue> journal = new HashMap<>();
    private final List<String> reconciliations = new ArrayList<>();
    private SynchroniserLesSaisies synchroniser;
    private List<VueResultat> resultats = List.of();

    @Etantdonné("le formulaire {string} à date et choix multiple et le formulaire {string} à valeur calculée")
    public void formulaires(String visite, String imc) {
        Instant enVigueur = MAINTENANT.minusSeconds(86_400);
        depot.versions.add(new VersionQuestionnaire(visite, 1, "Visite à domicile", List.of(
                new Question("CHUTE_LE", "Date de la dernière chute", null, TypeQuestion.DATE, List.of(), true),
                new Question("AIDES", "Aides à la marche", null, TypeQuestion.CHOIX_MULTIPLE,
                        List.of(new Choix("CANNE", "Canne"), new Choix("MARCHETTE", "Marchette")), true)),
                List.of(), enVigueur, Destination.INTERVENANT));
        depot.versions.add(new VersionQuestionnaire(imc, 1, "IMC", List.of(
                new Question("POIDS", "Poids", null, TypeQuestion.NUMERIQUE, List.of(), true),
                new Question("IMC", "IMC", null, TypeQuestion.CALCUL, List.of(), false, null,
                        new ProprietesDuChamp(null, null, Expression.analyser("POIDS / 2"), null))),
                List.of(), enVigueur, Destination.INTERVENANT));
        synchroniser = new SynchroniserLesSaisies(new SynchroniserLesSaisies.Rejeu(occurrences(),
                (contexte, occurrence, saisie) -> {
                }, (contexte, usager, saisie) -> {
                }, formulairesBranchesSur(remplir()), (contexte, occurrence, libelle, client) -> {
                    reconciliations.add(libelle);
                    return client;
                }), journal(), new SynchroniserLesSaisies.Moyens(directe(), CALENDRIER, UUID::randomUUID));
    }

    private RemplirUnFormulaire remplir() {
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        usagers.enregistrer(Usager.reconstituer(JEANNE, ICI,
                new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie", "Jeanne",
                        LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT, "adm.bdd", MAINTENANT));
        return new RemplirUnFormulaire(new RemplirUnFormulaire.Sources(depot, usagers, SituationsDeSaisie.INCONNUE,
                CALENDRIER), new RemplirUnFormulaire.Consignation(ReglesDeConsignation.AUCUNE,
                new ConsignationEnMemoire.Corrections()), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    /** Le même branchement que l'adaptateur de production (`AdaptateursDesFormulairesDeTerrain`). */
    private static FormulairesDeTerrain formulairesBranchesSur(RemplirUnFormulaire remplir) {
        return new FormulairesDeTerrain() {
            @Override
            public List<ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee> applicables(
                    ContexteAutorisation contexte, IdentifiantUsager usager) {
                return List.of();
            }

            @Override
            public void remplir(ContexteAutorisation contexte, IdentifiantUsager usager, SaisieDeFormulaire saisie,
                                Instant rempliA) {
                remplir.remplir(contexte, new RemplirUnFormulaire.Commande(usager, saisie.code(), saisie.reponses(),
                        new RemplirUnFormulaire.HorsLigne(saisie.numeroVersion(), rempliA)));
            }
        };
    }

    private static OccurrencesDeTerrain occurrences() {
        return new OccurrencesDeTerrain() {
            @Override
            public Optional<IdentifiantUsager> usagerDe(ContexteAutorisation contexte, UUID occurrence) {
                return Optional.of(JEANNE);
            }

            @Override
            public int versionDuService(ContexteAutorisation contexte, UUID occurrence) {
                return 0;
            }
        };
    }

    private static UniteDeTravail directe() {
        return new UniteDeTravail() {
            @Override
            public <T> T executer(Supplier<T> travail) {
                return travail.get();
            }
        };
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

    private VersionQuestionnaire version(String code) {
        return depot.versions.stream().filter(version -> version.code().equals(code)).findFirst().orElseThrow();
    }

    @Alors("le formulaire {string} se remplit hors ligne")
    public void horsLigne(String code) {
        assertThat(version(code).seRemplitHorsLigne()).isTrue();
    }

    @Alors("le formulaire {string} se remplit en ligne seulement")
    public void enLigne(String code) {
        assertThat(version(code).seRemplitHorsLigne()).isFalse();
    }

    @Quand("l'intervenante synchronise {string} rempli hors ligne avec la date {string} et les aides {string}")
    public void synchronise(String code, String date, String aides) {
        CommandeDeSaisie saisie = new CommandeDeSaisie(new OperationDeTerrain(UUID.randomUUID(),
                NatureDOperation.FORMULAIRE, CHEZ_JEANNE, 0, SAISIE), null, null,
                new SaisieDeFormulaire(code, 1, Map.of("CHUTE_LE", date, "AIDES", aides)));
        resultats = synchroniser.synchroniser(INTERVENANTE, List.of(saisie)).resultats();
    }

    @Alors("la saisie du formulaire est {string}")
    public void issue(String issue) {
        assertThat(resultats.getLast().issue().name()).isEqualTo(issue);
    }

    @Alors("la fiche porte la date {string} et les aides {string}")
    public void fiche(String date, String aides) {
        assertThat(depot.reponses).singleElement().satisfies(fiche -> {
            assertThat(fiche.repondueA()).isEqualTo(SAISIE);
            assertThat(fiche.reponses()).containsEntry("CHUTE_LE", date).containsEntry("AIDES", aides);
        });
    }

    @Alors("aucune fiche n'est versée")
    public void aucuneFiche() {
        assertThat(depot.reponses).isEmpty();
    }

    @Alors("une réconciliation du formulaire est ouverte")
    public void reconciliation() {
        assertThat(reconciliations).singleElement().asString().contains("(formulaire)");
    }
}
