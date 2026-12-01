package ca.vinaitsolution.telesoin.application.bdd.tournee;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FormulairesEnrichisEnMemoire;
import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.questionnaire.CatalogueDesSourcesDuDossier;
import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SaisirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationsDeSaisie;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDeLaFicheUsager;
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
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValeurDuDossierEmportee;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DossierDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeSaisie;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.PreremplissageDeTournee;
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
import java.util.stream.Collectors;

/**
 * Étapes du formulaire prérempli d'une donnée du dossier, rempli hors ligne (US-538, ADR-0143) : la décision du domaine,
 * les valeurs emportées au paquet par la lecture journalisée du module des questionnaires, puis le rejeu jusqu'au vrai
 * cas d'utilisation des formulaires, qui relit la valeur courante et la compare.
 */
public class EtapesDuPreremplissageHorsLigne {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant TELECHARGEMENT = Instant.parse("2027-03-01T12:00:00Z");
    private static final Instant SAISIE = TELECHARGEMENT.plusSeconds(3600);
    private static final Instant REJEU = SAISIE.plusSeconds(3600);
    private static final IdentifiantUsager JEANNE = new IdentifiantUsager(new UUID(5, 38));
    private static final UUID CHEZ_JEANNE = new UUID(5, 39);
    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf.bdd", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final String IDENTITE = "IDENTITE";

    private final DepotsEnMemoire.Questionnaires depot = new DepotsEnMemoire.Questionnaires();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final Map<UUID, OperationRecue> journal = new HashMap<>();
    private final List<String> reconciliations = new ArrayList<>();
    private Instant maintenant = TELECHARGEMENT;
    private SynchroniserLesSaisies synchroniser;
    private TelechargerLaTournee telecharger;
    private VuePaquet paquet;
    private List<VueResultat> resultats = List.of();

    @Etantdonné("le formulaire d'identité dont le nom et le téléphone se préremplissent de la fiche de Jeanne")
    public void formulaire() {
        inscrireJeanne("Lavoie");
        depot.versions.add(new VersionQuestionnaire(IDENTITE, 1, "Identité", List.of(
                new Question("NOM", "Nom", null, TypeQuestion.TEXTE, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, null, null, SourcesDeLaFicheUsager.NOM)),
                new Question("TEL", "Téléphone", null, TypeQuestion.TEXTE, List.of(), false, null,
                        ProprietesDuChamp.depuis(null, null, null, SourcesDeLaFicheUsager.TELEPHONE)),
                new Question("NOTE", "Note", null, TypeQuestion.TEXTE, List.of(), false)),
                List.of(), TELECHARGEMENT.minusSeconds(86_400), Destination.INTERVENANT));
        CatalogueDesSourcesDuDossier dossier = new CatalogueDesSourcesDuDossier(
                List.of(new SourcesDeLaFicheUsager(usagers)));
        CalendrierDesEtablissements montreal = etablissement -> Clock.fixed(maintenant, ZoneId.of("America/Montreal"));
        Clock horloge = new HorlogeDuScenario();
        SaisirUnFormulaire saisir = new SaisirUnFormulaire(new SaisirUnFormulaire.Ports(depot,
                new FormulairesEnrichisEnMemoire.Saisies(), usagers, dossier, SituationsDeSaisie.INCONNUE, montreal),
                UUID::randomUUID, horloge);
        RemplirUnFormulaire remplir = new RemplirUnFormulaire(new RemplirUnFormulaire.Sources(depot, usagers,
                SituationsDeSaisie.INCONNUE, montreal, dossier), new RemplirUnFormulaire.Consignation(
                ReglesDeConsignation.AUCUNE, new ConsignationEnMemoire.Corrections()), horloge);
        FormulairesDeTerrain branches = branchesSur(saisir, remplir);
        synchroniser = new SynchroniserLesSaisies(new SynchroniserLesSaisies.Rejeu(occurrences(),
                (contexte, occurrence, saisie) -> {
                }, (contexte, usager, saisie) -> UUID.randomUUID().toString(), branches, (contexte, occurrence, libelle, client) -> {
                    reconciliations.add(libelle);
                    return client;
                }), journal(), new SynchroniserLesSaisies.Moyens(directe(), montreal, UUID::randomUUID));
        telecharger = new TelechargerLaTournee(new TelechargerLaTournee.Lectures(
                (contexte, du, au) -> List.of(new VisiteDeTournee(CHEZ_JEANNE, LocalDate.of(2027, 3, 1),
                        new VisiteDeTournee.Horaire("09:00", "10:00"),
                        new VisiteDeTournee.Prestation("Domicile", "Soins", "Domicile"), Optional.of(JEANNE), false)),
                (contexte, visites) -> Map.of(JEANNE, new DossierDeTournee(JEANNE, "Jeanne", Optional.empty(),
                        List.of(), List.of(), List.of())),
                occurrences(), contexte -> new ListesDeSaisie(List.of(), List.of(), List.of()),
                (contexte, jour) -> Optional.empty(), branches), montreal, etablissement -> ReglesDeLaTournee.parDefaut());
    }

    private void inscrireJeanne(String nom) {
        usagers.enregistrer(Usager.reconstituer(JEANNE, ICI,
                new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"), nom, "Jeanne",
                        LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, TELECHARGEMENT.minusSeconds(86_400), "adm.bdd", maintenant));
    }

    /** Le même branchement que l'adaptateur de production (`AdaptateursDesFormulairesDeTerrain`). */
    private FormulairesDeTerrain branchesSur(SaisirUnFormulaire saisir, RemplirUnFormulaire remplir) {
        return new FormulairesDeTerrain() {
            @Override
            public List<FormulaireDeTournee> applicables(ContexteAutorisation contexte, IdentifiantUsager usager) {
                return saisir.applicables(contexte, usager, null).stream().map(version -> new FormulaireDeTournee(
                        version.code(), version.numeroVersion(), version.titre(), version.seRemplitHorsLigne(),
                        List.of())).toList();
            }

            @Override
            public List<PreremplissageDeTournee> preremplissages(ContexteAutorisation contexte,
                                                                 IdentifiantUsager usager,
                                                                 List<FormulaireDeTournee> emportes, Instant lueA) {
                Map<String, Integer> versions = emportes.stream().collect(Collectors.toMap(
                        FormulaireDeTournee::code, FormulaireDeTournee::numeroVersion));
                List<PreremplissageDeTournee> valeurs = new ArrayList<>();
                saisir.preremplirLaTournee(contexte, usager, versions, lueA).forEach((formulaire, lues) ->
                        lues.forEach((question, origine) -> valeurs.add(valeur(formulaire, question, origine, lueA))));
                return valeurs;
            }

            @Override
            public void remplir(ContexteAutorisation contexte, IdentifiantUsager usager, SaisieDeFormulaire saisie,
                                Instant rempliA) {
                Map<String, ValeurDuDossierEmportee> dossier = new LinkedHashMap<>();
                saisie.preremplissages().forEach((question, emportee) -> dossier.put(question,
                        new ValeurDuDossierEmportee(emportee.valeur(), emportee.lueA())));
                remplir.remplir(contexte, new RemplirUnFormulaire.Commande(usager, saisie.code(), saisie.reponses(),
                        new RemplirUnFormulaire.HorsLigne(saisie.numeroVersion(), rempliA, dossier)));
            }
        };
    }

    private static PreremplissageDeTournee valeur(String formulaire, String question, OrigineDuPreremplissage origine,
                                                  Instant lueA) {
        return new PreremplissageDeTournee(formulaire, question, origine.libelle(), origine.valeurLue(), lueA);
    }

    /** Horloge qui suit l'instant du scénario : téléchargement, puis rejeu. */
    private final class HorlogeDuScenario extends Clock {
        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return maintenant;
        }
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

    @Alors("le formulaire d'identité se remplit hors ligne sans exiger de langage")
    public void horsLigne() {
        VersionQuestionnaire identite = depot.versions.getFirst();
        assertThat(identite.seRemplitHorsLigne()).isTrue();
        assertThat(identite.versionDuLangageExigee()).isZero();
    }

    @Quand("un appareil télécharge la tournée de Jeanne")
    public void telecharge() {
        paquet = telecharger.telecharger(INTERVENANTE, 1);
    }

    @Alors("le dossier de Jeanne emporte la seule valeur {string} pour la question {string} du formulaire d'identité")
    public void seuleValeur(String valeur, String question) {
        assertThat(paquet.dossiers()).singleElement().satisfies(dossier -> {
            assertThat(dossier.formulaires()).containsExactly(IDENTITE);
            assertThat(dossier.preremplissages()).singleElement().satisfies(emportee -> {
                assertThat(emportee.formulaire()).isEqualTo(IDENTITE);
                assertThat(emportee.question()).isEqualTo(question);
                assertThat(emportee.valeur()).isEqualTo(valeur);
                assertThat(emportee.libelle()).isEqualTo("Nom (fiche de l'usager)");
            });
        });
    }

    @Alors("cette valeur est datée de l'instant du téléchargement")
    public void datee() {
        assertThat(paquet.dossiers().getFirst().preremplissages().getFirst().lueA())
                .isEqualTo(paquet.telechargeA()).isEqualTo(TELECHARGEMENT);
    }

    @Etantdonné("la fiche de Jeanne a été renommée {string} depuis le téléchargement")
    public void renommee(String nom) {
        maintenant = SAISIE;
        inscrireJeanne(nom);
    }

    @Quand("l'intervenante synchronise le nom {string} repris de la valeur emportée {string}")
    public void synchronise(String reponse, String emportee) {
        maintenant = REJEU;
        CommandeDeSaisie saisie = new CommandeDeSaisie(new OperationDeTerrain(UUID.randomUUID(),
                NatureDOperation.FORMULAIRE, CHEZ_JEANNE, 0, SAISIE), null, null,
                new SaisieDeFormulaire(IDENTITE, 1, Map.of("NOM", reponse),
                        Map.of("NOM", new SaisieDeFormulaire.ValeurEmportee(emportee, TELECHARGEMENT))));
        resultats = synchroniser.synchroniser(INTERVENANTE, List.of(saisie)).resultats();
    }

    @Alors("la saisie d'identité est {string}")
    public void issue(String issue) {
        assertThat(resultats.getLast().issue().name()).as(resultats.getLast().motif()).isEqualTo(issue);
    }

    @Alors("la fiche d'identité porte le nom {string}")
    public void fiche(String nom) {
        assertThat(depot.reponses).singleElement().satisfies(fiche -> assertThat(fiche.reponses())
                .containsEntry("NOM", nom));
    }

    @Alors("le motif du conflit cite la valeur courante {string}")
    public void motif(String courante) {
        assertThat(resultats.getLast().motif()).contains("« " + courante + " »").contains("au 2027-03-01");
    }

    @Alors("aucune fiche d'identité n'est versée")
    public void aucuneFiche() {
        assertThat(depot.reponses).isEmpty();
    }

    @Alors("une réconciliation de la saisie d'identité est ouverte")
    public void reconciliation() {
        assertThat(reconciliations).singleElement().asString().contains("(formulaire)");
    }
}
