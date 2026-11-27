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
import ca.vinaitsolution.telesoin.application.tournee.TelechargerLaTournee;
import ca.vinaitsolution.telesoin.application.tournee.UniteDeTravail;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VuePaquet;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueResultat;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DossierDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeSaisie;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import ca.vinaitsolution.telesoin.domain.tournee.VisiteDeTournee;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Étapes des formulaires à calculs remplis hors ligne (US-532, ADR-0140) : la décision du domaine, la version du
 * langage portée par le paquet, puis le rejeu par la synchronisation jusqu'au vrai cas d'utilisation des formulaires,
 * qui recalcule, revalide et compare.
 */
public class EtapesDuFormulaireACalculsHorsLigne {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final Instant SAISIE = MAINTENANT.minusSeconds(3600);
    private static final CalendrierDesEtablissements MONTREAL =
            etablissement -> Clock.fixed(MAINTENANT, ZoneId.of("America/Montreal"));
    private static final IdentifiantUsager JEANNE = new IdentifiantUsager(new UUID(5, 32));
    private static final UUID CHEZ_JEANNE = new UUID(5, 33);
    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf.bdd", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));

    private final DepotsEnMemoire.Questionnaires depot = new DepotsEnMemoire.Questionnaires();
    private final Map<UUID, OperationRecue> journal = new HashMap<>();
    private final List<String> reconciliations = new ArrayList<>();
    private SynchroniserLesSaisies synchroniser;
    private TelechargerLaTournee telecharger;
    private VuePaquet paquet;
    private List<VueResultat> resultats = List.of();

    @Etantdonné("le formulaire de plaies à section répétée, calcul, condition et validation croisée, et un formulaire "
            + "prérempli du dossier")
    public void formulaires() {
        Instant enVigueur = MAINTENANT.minusSeconds(86_400);
        depot.versions.add(new VersionQuestionnaire("PLAIES", 1, "Plaies", List.of(
                new Question("SURFACE", "Surface (cm²)", null, TypeQuestion.NUMERIQUE, List.of(), true, null,
                        ProprietesDuChamp.depuis("LIGNES", null, null, null)),
                new Question("PROFONDE", "Profonde?", null, TypeQuestion.OUI_NON, List.of(), false, null,
                        ProprietesDuChamp.depuis("LIGNES", null, null, null)),
                new Question("DETAIL", "Détail du soin", null, TypeQuestion.TEXTE, List.of(), true, null,
                        ProprietesDuChamp.depuis("LIGNES", "PROFONDE", null, null)),
                new Question("TOTAL", "Surface totale", null, TypeQuestion.CALCUL, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, null, "somme(SURFACE)", null))),
                List.of(), enVigueur, Destination.INTERVENANT, List.of(Section.repetable("LIGNES", "Plaies", 4)),
                List.of(ValidationCroisee.depuis("BORNE", "TOTAL <= 30", "La surface totale ne dépasse pas 30 cm².",
                        "TOTAL")), Applicabilite.UNIVERSELLE));
        depot.versions.add(new VersionQuestionnaire("NOM", 1, "Identité", List.of(
                new Question("NOM", "Nom", null, TypeQuestion.TEXTE, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, null, null, "USAGER.NOM"))),
                List.of(), enVigueur, Destination.INTERVENANT));
        depot.versions.add(new VersionQuestionnaire("AGE", 1, "Âge", List.of(
                new Question("NAISSANCE", "Naissance", null, TypeQuestion.DATE, List.of(), true),
                new Question("AGE", "Âge", null, TypeQuestion.CALCUL, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, null, "annees(NAISSANCE, aujourdhui())", null))),
                List.of(), enVigueur, Destination.INTERVENANT));
        FormulairesDeTerrain branches = branchesSur(remplir());
        synchroniser = new SynchroniserLesSaisies(new SynchroniserLesSaisies.Rejeu(occurrences(),
                (contexte, occurrence, saisie) -> {
                }, (contexte, usager, saisie) -> {
                }, branches, (contexte, occurrence, libelle, client) -> {
                    reconciliations.add(libelle);
                    return client;
                }), journal(), new SynchroniserLesSaisies.Moyens(directe(), MONTREAL, UUID::randomUUID));
        telecharger = new TelechargerLaTournee(new TelechargerLaTournee.Lectures(
                (contexte, du, au) -> List.of(new VisiteDeTournee(CHEZ_JEANNE, LocalDate.of(2027, 3, 1),
                        new VisiteDeTournee.Horaire("09:00", "10:00"),
                        new VisiteDeTournee.Prestation("Domicile", "Soins", "Domicile"), Optional.of(JEANNE), false)),
                (contexte, usagers) -> Map.of(JEANNE, new DossierDeTournee(JEANNE, "Jeanne", Optional.empty(),
                        List.of(), List.of(), List.of())),
                occurrences(), contexte -> new ListesDeSaisie(List.of(), List.of(), List.of()),
                (contexte, jour) -> Optional.empty(), branches), MONTREAL, etablissement -> ReglesDeLaTournee.parDefaut());
    }

    private RemplirUnFormulaire remplir() {
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        usagers.enregistrer(Usager.reconstituer(JEANNE, ICI,
                new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie", "Jeanne",
                        LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT, "adm.bdd", MAINTENANT));
        return new RemplirUnFormulaire(new RemplirUnFormulaire.Sources(depot, usagers, SituationsDeSaisie.INCONNUE,
                MONTREAL), new RemplirUnFormulaire.Consignation(ReglesDeConsignation.AUCUNE,
                new ConsignationEnMemoire.Corrections()), Clock.fixed(MAINTENANT, ZoneId.of("UTC")));
    }

    /** Le même branchement que l'adaptateur de production (`AdaptateursDesFormulairesDeTerrain`). */
    private FormulairesDeTerrain branchesSur(RemplirUnFormulaire remplir) {
        return new FormulairesDeTerrain() {
            @Override
            public List<FormulaireDeTournee> applicables(ContexteAutorisation contexte, IdentifiantUsager usager) {
                return List.of(emporte(version("PLAIES")));
            }

            @Override
            public void remplir(ContexteAutorisation contexte, IdentifiantUsager usager, SaisieDeFormulaire saisie,
                                Instant rempliA) {
                remplir.remplir(contexte, new RemplirUnFormulaire.Commande(usager, saisie.code(), saisie.reponses(),
                        new RemplirUnFormulaire.HorsLigne(saisie.numeroVersion(), rempliA)));
            }
        };
    }

    private static FormulaireDeTournee emporte(VersionQuestionnaire version) {
        return new FormulaireDeTournee(version.code(), version.numeroVersion(), version.titre(),
                version.seRemplitHorsLigne(), version.versionDuLangageExigee(),
                version.questions().stream().map(question -> new FormulaireDeTournee.QuestionDeTournee(question.code(),
                        question.libelle(), null, question.type().name(), question.obligatoire(), List.of(), null,
                        question.proprietes().section(), null, null)).toList(),
                version.sections().stream().map(section -> new FormulaireDeTournee.SectionDeTournee(section.code(),
                        section.libelle(), section.repetable(), section.maximum())).toList(),
                version.validations().stream().map(validation -> new FormulaireDeTournee.ValidationDeTournee(
                        validation.code(), validation.expression().source(), validation.message(),
                        validation.codeQuestion())).toList());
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

    @Alors("le formulaire {string} se remplit hors ligne et exige le langage {int}")
    public void horsLigne(String code, int langage) {
        assertThat(version(code).seRemplitHorsLigne()).isTrue();
        assertThat(version(code).versionDuLangageExigee()).isEqualTo(langage);
    }

    @Alors("le formulaire {string} reste à remplir en ligne")
    public void enLigne(String code) {
        assertThat(version(code).seRemplitHorsLigne()).isFalse();
    }

    @Quand("un appareil qui évalue le langage {int} télécharge la tournée de Jeanne")
    public void telechargeAvecLangage(int langage) {
        paquet = telecharger.telecharger(INTERVENANTE, langage);
    }

    @Quand("un appareil qui n'annonce aucun langage télécharge la tournée de Jeanne")
    public void telechargeSansLangage() {
        paquet = telecharger.telecharger(INTERVENANTE);
    }

    private FormulaireDeTournee emporteDansLePaquet(String code) {
        assertThat(paquet.fuseau()).isEqualTo("America/Montreal");
        return paquet.formulaires().stream().filter(formulaire -> formulaire.code().equals(code)).findFirst()
                .orElseThrow();
    }

    @Alors("le formulaire {string} est remplissable avec {int} questions, {int} section et {int} validation")
    public void remplissable(String code, int questions, int sections, int validations) {
        FormulaireDeTournee formulaire = emporteDansLePaquet(code);
        assertThat(formulaire.remplissable()).isTrue();
        assertThat(formulaire.questions()).hasSize(questions);
        assertThat(formulaire.sections()).hasSize(sections);
        assertThat(formulaire.validations()).hasSize(validations);
    }

    @Alors("le formulaire {string} est nommé, non remplissable, et exige le langage {int}")
    public void nonRemplissable(String code, int langage) {
        FormulaireDeTournee formulaire = emporteDansLePaquet(code);
        assertThat(formulaire.remplissable()).isFalse();
        assertThat(formulaire.langage()).isEqualTo(langage);
        assertThat(formulaire.questions()).isEmpty();
    }

    @Quand("l'intervenante synchronise les plaies {string} et {string}, profonde à la première ligne, avec le total "
            + "annoncé {string}")
    public void synchronisePlaies(String premiere, String seconde, String total) {
        Map<String, String> reponses = new LinkedHashMap<>();
        reponses.put("SURFACE[1]", premiere);
        reponses.put("PROFONDE[1]", "OUI");
        reponses.put("DETAIL[1]", "Mèche iodée");
        reponses.put("SURFACE[2]", seconde);
        reponses.put("TOTAL", total);
        synchroniser("PLAIES", reponses, SAISIE);
    }

    @Quand("l'intervenante synchronise l'âge {string} calculé pour une naissance le {string}, saisi à {string}")
    public void synchroniseLAge(String age, String naissance, String saisieA) {
        synchroniser("AGE", Map.of("NAISSANCE", naissance, "AGE", age), Instant.parse(saisieA));
    }

    private void synchroniser(String code, Map<String, String> reponses, Instant saisieA) {
        CommandeDeSaisie saisie = new CommandeDeSaisie(new OperationDeTerrain(UUID.randomUUID(),
                NatureDOperation.FORMULAIRE, CHEZ_JEANNE, 0, saisieA), null, null,
                new SaisieDeFormulaire(code, 1, reponses));
        resultats = synchroniser.synchroniser(INTERVENANTE, List.of(saisie)).resultats();
    }

    @Alors("la saisie des plaies est {string}")
    public void issue(String issue) {
        assertThat(resultats.getLast().issue().name()).as(resultats.getLast().motif()).isEqualTo(issue);
    }

    @Alors("la fiche des plaies porte le total {string} et la surface {string} en deuxième ligne")
    public void fiche(String total, String seconde) {
        assertThat(depot.reponses).singleElement().satisfies(fiche -> assertThat(fiche.reponses())
                .containsEntry("TOTAL", total).containsEntry("SURFACE[2]", seconde)
                .doesNotContainKey("DETAIL[2]"));
    }

    @Alors("la fiche de l'âge porte {string}")
    public void ficheDeLAge(String age) {
        assertThat(depot.reponses).singleElement().satisfies(fiche -> assertThat(fiche.reponses())
                .containsEntry("AGE", age));
    }

    @Alors("aucune fiche des plaies n'est versée")
    public void aucuneFiche() {
        assertThat(depot.reponses).isEmpty();
    }

    @Alors("une réconciliation des plaies est ouverte")
    public void reconciliation() {
        assertThat(reconciliations).hasSize(1);
    }
}
