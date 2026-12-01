package ca.vinaitsolution.telesoin.application.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.tournee.ServicesDeLaReconciliation.EtatDuService;
import ca.vinaitsolution.telesoin.application.tournee.ServicesDeLaReconciliation.ServiceConstate;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaReconciliation.VueChamp;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaReconciliation.VueReconciliation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tournee.ConflitDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DecisionDeReconciliation;
import ca.vinaitsolution.telesoin.domain.tournee.DepotConflitsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.EtatChangeDepuisLaLecture;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OccurrencesDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Emetteur;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Issue;
import java.time.Clock;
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
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critère 6.9 du Devis (ADR-0084) : la réconciliation d'une saisie de terrain en conflit, sur des ports en
 * mémoire. Ce qui est essayé ici : les deux côtés montrés, l'application sous la version lue, l'écart motivé, la
 * décision consignée une fois, la tâche achevée, et rien d'appliqué quand une étape échoue.
 */
@DisplayName("Réconciliation des saisies de terrain (critère 6.9)")
class ReconciliationApplicationTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ICI");
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final IdentifiantUsager JEANNE = new IdentifiantUsager(UUID.randomUUID());
    private static final UUID REALISE = UUID.randomUUID();
    private static final UUID TYPE = UUID.randomUUID();
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT, TORONTO);

    private final Map<UUID, ConflitDeTerrain> conflits = new HashMap<>();
    private final List<DecisionDeReconciliation> decisions = new ArrayList<>();
    private final List<String> rejoues = new ArrayList<>();
    private final List<String> achevees = new ArrayList<>();
    private int version;
    private boolean tacheAchevable;
    private RuntimeException refusDuService;
    private Optional<ServiceConstate> constate;
    private ReconcilierLesSaisies reconcilier;

    private static ContexteAutorisation pilote(String... permissions) {
        return new ContexteAutorisation("pil.terrain", ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE))
                .avecPermissions(Set.of(permissions));
    }

    private static ContexteAutorisation equipe() {
        return pilote(ReconcilierLesSaisies.RECONCILIER);
    }

    private final class Conflits implements DepotConflitsDeTerrain {
        @Override
        public Optional<ConflitDeTerrain> deLaTache(IdentifiantEtablissement etablissement, UUID tache) {
            return Optional.ofNullable(conflits.get(tache))
                    .filter(conflit -> conflit.recue().emetteur().etablissement().equals(etablissement))
                    .map(conflit -> new ConflitDeTerrain(conflit.recue(), decisions.stream()
                            .filter(prise -> prise.reception().equals(conflit.recue().identifiant())).findFirst()));
        }

        @Override
        public void decider(DecisionDeReconciliation decision) {
            decisions.add(decision);
        }
    }

    private final class Occurrences implements OccurrencesDeTerrain {
        @Override
        public Optional<IdentifiantUsager> usagerDe(ContexteAutorisation contexte, UUID occurrence) {
            return Optional.of(JEANNE);
        }

        @Override
        public int versionDuService(ContexteAutorisation contexte, UUID occurrence) {
            return version;
        }
    }

    private final class Services implements ServicesDeLaReconciliation {
        @Override
        public EtatDuService etat(ContexteAutorisation contexte, UUID occurrence) {
            if (refusDuService != null) {
                throw refusDuService;
            }
            return new EtatDuService(LocalDate.of(2027, 3, 1), LocalDateTime.of(2027, 3, 1, 9, 0),
                    LocalDateTime.of(2027, 3, 1, 10, 0), "Soins infirmiers", constate,
                    Map.of(REALISE, "Réalisé", TYPE, "Soins"));
        }

        @Override
        public void verser(ContexteAutorisation contexte, UUID occurrence, SaisieDeConfirmation saisie,
                           String provenance) {
            rejoues.add("confirmation " + saisie.statut() + " — " + provenance);
            version++;
        }
    }

    /** Exécute le travail comme un tout : ce qu'il a consigné s'efface s'il échoue. */
    private final class Transaction implements UniteDeTravail {
        @Override
        public <T> T executer(Supplier<T> travail) {
            int avant = decisions.size();
            int rejouesAvant = rejoues.size();
            try {
                return travail.get();
            } catch (RuntimeException echec) {
                decisions.subList(avant, decisions.size()).clear();
                rejoues.subList(rejouesAvant, rejoues.size()).clear();
                throw echec;
            }
        }
    }

    @BeforeEach
    void preparer() {
        version = 1;
        tacheAchevable = true;
        constate = Optional.of(new ServiceConstate(1, "En vigueur", "Non réalisé", null, null, null, "Absent", null,
                "adm.saisie"));
        reconcilier = new ReconcilierLesSaisies(new ReconcilierLesSaisies.Ports(new Conflits(), new Occurrences(),
                new Services(), (contexte, usager, note) -> {
                    rejoues.add("note " + note.resume() + " pour " + usager);
                    return UUID.randomUUID().toString();
                },
                (contexte, tache, fait, constat) -> {
                    achevees.add(tache + " " + fait + " " + constat);
                    return tacheAchevable;
                }), new ReconcilierLesSaisies.Moyens(new Transaction(), CALENDRIER));
    }

    private UUID conflit(CommandeDeSaisie saisie, boolean rejouable) {
        UUID tache = UUID.randomUUID();
        conflits.put(tache, new ConflitDeTerrain(new OperationRecue(UUID.randomUUID(), new Emetteur(ICI, "inf.terrain"),
                saisie.operation(), Optional.of(JEANNE), Issue.enConflit("Version changée (version 0 attendue, 1 "
                        + "trouvée).", Optional.of(tache), saisie.enClair(),
                rejouable ? SaisieRejouable.encoder(saisie) : null), MAINTENANT.minusSeconds(3_600)), Optional.empty()));
        return tache;
    }

    private static CommandeDeSaisie confirmation() {
        return new CommandeDeSaisie(new OperationDeTerrain(UUID.randomUUID(), NatureDOperation.CONFIRMATION_DE_SERVICE,
                UUID.randomUUID(), 0, Instant.parse("2027-03-01T14:55:30Z")), new SaisieDeConfirmation(REALISE,
                LocalDateTime.of(2027, 3, 1, 9, 0), LocalDateTime.of(2027, 3, 1, 9, 50), 50, null, " "), null);
    }

    private static CommandeDeSaisie note() {
        return new CommandeDeSaisie(new OperationDeTerrain(UUID.randomUUID(), NatureDOperation.NOTE_D_INTERVENTION,
                UUID.randomUUID(), 0, Instant.parse("2027-03-01T14:55:00Z")), null, new SaisieDeNote(TYPE,
                "Bain donné.", 45, Instant.parse("2027-03-01T14:50:00Z")));
    }

    private static List<String> libelles(List<VueChamp> champs) {
        return champs.stream().map(champ -> champ.libelle() + " : " + champ.valeur()).toList();
    }

    @Nested
    @DisplayName("Lire le conflit")
    class Lire {

        @Test
        @DisplayName("la saisie hors ligne et l'état au serveur, côte à côte, en mots")
        void coteACote() {
            String tache = conflit(confirmation(), true).toString();

            VueReconciliation vue = reconcilier.consulter(equipe(), tache);

            assertThat(vue.tache()).isEqualTo(tache);
            assertThat(vue.usager()).isEqualTo(JEANNE.valeur().toString());
            assertThat(vue.intervenant()).isEqualTo("inf.terrain");
            assertThat(vue.libelleNature()).isEqualTo("Confirmation de service");
            assertThat(vue.motifDuConflit()).contains("version 0 attendue");
            assertThat(libelles(vue.saisie())).containsExactly("Statut : Réalisé", "Début : 2027-03-01 09:00",
                    "Fin : 2027-03-01 09:50", "Durée (min) : 50");
            assertThat(libelles(vue.serveur())).containsExactly("Jour : 2027-03-01",
                    "Prévu : 2027-03-01 09:00 – 2027-03-01 10:00", "Service : Soins infirmiers",
                    "Version : 1 (En vigueur)", "Statut : Non réalisé", "Motif de non-réalisation : Absent",
                    "Confirmé par : adm.saisie");
            assertThat(vue.versionAttendue()).isZero();
            assertThat(vue.versionActuelle()).isOne();
            assertThat(vue.rejouable()).isTrue();
            assertThat(vue.decision()).isNull();
            assertThat(vue.tacheAchevee()).isNull();
            assertThat(vue.saisieA()).isEqualTo(Instant.parse("2027-03-01T14:55:30Z"));
            assertThat(vue.recueA()).isEqualTo(MAINTENANT.minusSeconds(3_600));
            assertThat(vue.occurrence()).isNotBlank();
            assertThat(vue.nature()).isEqualTo("CONFIRMATION_DE_SERVICE");
        }

        @Test
        @DisplayName("une note se lit au fuseau de l'établissement; un service non confirmé le dit")
        void noteEtServiceNonConfirme() {
            constate = Optional.empty();
            String tache = conflit(note(), true).toString();

            VueReconciliation vue = reconcilier.consulter(equipe(), tache);

            assertThat(vue.libelleNature()).isEqualTo("Note d'intervention");
            assertThat(libelles(vue.saisie())).containsExactly("Type de note : Soins",
                    "Réalisée le : 2027-03-01 09:50", "Durée (min) : 45", "Résumé : Bain donné.");
            assertThat(libelles(vue.serveur())).endsWith("Service rendu : Pas encore confirmé");
        }

        @Test
        @DisplayName("un formulaire en conflit se lit par son code, sa version et ses réponses, questions en ordre")
        void formulaire() {
            CommandeDeSaisie fiche = new CommandeDeSaisie(new OperationDeTerrain(UUID.randomUUID(),
                    NatureDOperation.FORMULAIRE, UUID.randomUUID(), 0, Instant.parse("2027-03-01T14:56:00Z")), null,
                    null, new SaisieDeFormulaire("CHUTES", 2, Map.of("Q2", "Barres posées", "Q1", "OUI", "Q3", " ")));

            VueReconciliation vue = reconcilier.consulter(equipe(), conflit(fiche, true).toString());

            assertThat(vue.libelleNature()).isEqualTo("Formulaire");
            assertThat(libelles(vue.saisie())).containsExactly("Formulaire : CHUTES (version 2)", "Q1 : OUI",
                    "Q2 : Barres posées");
        }

        @Test
        @DisplayName("la preuve recueillie hors ligne accompagne la confirmation en conflit (ADR-0118)")
        void preuve() {
            CommandeDeSaisie signee = new CommandeDeSaisie(confirmation().operation(), new SaisieDeConfirmation(
                    REALISE, null, null, null, null, null, new PreuveDeTerrain(new PreuveDeTerrain.Signature("Jeanne",
                    "USAGER", null), null)), null);

            VueReconciliation vue = reconcilier.consulter(equipe(), conflit(signee, true).toString());

            assertThat(libelles(vue.saisie())).containsExactly("Statut : Réalisé",
                    "Preuve recueillie hors ligne : " + signee.confirmation().preuve().enClair());
            assertThat(signee.confirmation().preuve().enClair()).contains("Jeanne", "nom tapé");
        }

        @Test
        @DisplayName("une saisie reçue avant la forme rejouable se montre en clair et ne peut qu'être écartée")
        void enClairSeulement() {
            String tache = conflit(confirmation(), false).toString();

            VueReconciliation vue = reconcilier.consulter(equipe(), tache);

            assertThat(vue.rejouable()).isFalse();
            assertThat(libelles(vue.saisie())).singleElement().asString().startsWith("Saisie : Confirmation : statut");
            assertThatThrownBy(() -> reconcilier.appliquer(equipe(), tache, 1)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("reprenez-la à la main");
            assertThat(decisions).isEmpty();
        }

        @Test
        @DisplayName("une forme illisible se montre en clair; un libellé inconnu se dit par son identifiant")
        void illisibleEtLibelleInconnu() {
            CommandeDeSaisie inconnue = new CommandeDeSaisie(confirmation().operation(), new SaisieDeConfirmation(
                    UUID.randomUUID(), null, null, null, UUID.randomUUID(), null), null);
            String lisible = conflit(inconnue, true).toString();
            UUID illisible = UUID.randomUUID();
            OperationRecue recue = conflits.get(UUID.fromString(lisible)).recue();
            conflits.put(illisible, new ConflitDeTerrain(new OperationRecue(UUID.randomUUID(), recue.emetteur(),
                    recue.operation(), recue.usager(), Issue.enConflit("Règle", Optional.of(illisible), "En clair",
                    "statut=pas-un-uuid"), MAINTENANT), Optional.empty()));

            assertThat(reconcilier.consulter(equipe(), lisible).saisie()).extracting(VueChamp::valeur)
                    .containsExactly(inconnue.confirmation().statut().toString(),
                            inconnue.confirmation().motif().toString());
            assertThat(libelles(reconcilier.consulter(equipe(), illisible.toString()).saisie()))
                    .containsExactly("Saisie : En clair");
        }

        @Test
        @DisplayName("un état sans service constaté ni libellés reste lisible")
        void etatVide() {
            EtatDuService etat = new EtatDuService(LocalDate.of(2027, 3, 1), null, null, null, null, null);

            assertThat(etat.constate()).isEmpty();
            assertThat(etat.libelles()).isEmpty();
        }

        @Test
        @DisplayName("exige la permission de réconcilier, une tâche née d'un conflit, et les droits sur la visite")
        void refus() {
            String tache = conflit(confirmation(), true).toString();

            assertThatThrownBy(() -> reconcilier.consulter(pilote(), tache)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> reconcilier.consulter(equipe(), "pas-un-uuid"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> reconcilier.consulter(equipe(), UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> reconcilier.consulter(new ContexteAutorisation("x",
                    new IdentifiantEtablissement("AILLEURS"), Set.of(), Set.of()).avecPermissions(
                    Set.of(ReconcilierLesSaisies.RECONCILIER)), tache)).isInstanceOf(RessourceIntrouvable.class);
            refusDuService = new AccesRefuse("Hors de vos équipes");
            assertThatThrownBy(() -> reconcilier.consulter(equipe(), tache)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Appliquer")
    class Appliquer {

        @Test
        @DisplayName("une confirmation est versée sous la version lue, consignée, et la tâche est achevée")
        void confirmation() {
            UUID tache = conflit(ReconciliationApplicationTest.confirmation(), true);

            VueReconciliation vue = reconcilier.appliquer(equipe(), tache.toString(), 1);

            assertThat(rejoues).singleElement().asString().startsWith("confirmation " + REALISE)
                    .contains("Saisie hors ligne de inf.terrain du 2027-03-01T09:55");
            assertThat(decisions).singleElement().satisfies(decision -> {
                assertThat(decision.sens()).isEqualTo(DecisionDeReconciliation.Sens.APPLIQUEE);
                assertThat(decision.versionDuService()).contains(1);
                assertThat(decision.decidePar()).isEqualTo("pil.terrain");
                assertThat(decision.decideeA()).isEqualTo(MAINTENANT);
            });
            assertThat(achevees).singleElement().asString().startsWith(tache.toString())
                    .endsWith("Saisie hors ligne de inf.terrain appliquée au dossier.");
            assertThat(vue.decision().sens()).isEqualTo("APPLIQUEE");
            assertThat(vue.decision().versionDuService()).isOne();
            assertThat(vue.decision().motif()).isNull();
            assertThat(vue.decision().par()).isEqualTo("pil.terrain");
            assertThat(vue.decision().le()).isEqualTo(MAINTENANT);
            assertThat(vue.tacheAchevee()).isTrue();
            assertThat(vue.versionActuelle()).as("la confirmation versée ajoute une version").isEqualTo(2);
        }

        @Test
        @DisplayName("ADR-0143 : un formulaire est rejoué sans comparaison au dossier — l'équipe a vu l'écart")
        void formulaireSansComparaison() {
            List<SaisieDeFormulaire> versees = new ArrayList<>();
            ReconcilierLesSaisies avecFormulaires = new ReconcilierLesSaisies(new ReconcilierLesSaisies.Ports(
                    new Conflits(), new Occurrences(), new Services(), (contexte, usager, note) -> UUID.randomUUID().toString(), new FormulairesDeTerrain() {
                        @Override
                        public List<ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee> applicables(
                                ContexteAutorisation contexte, IdentifiantUsager usager) {
                            return List.of();
                        }

                        @Override
                        public void remplir(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            SaisieDeFormulaire saisie, Instant rempliA) {
                            versees.add(saisie);
                        }
                    }, (contexte, tache, fait, constat) -> true), new ReconcilierLesSaisies.Moyens(new Transaction(),
                    CALENDRIER));
            SaisieDeFormulaire reprise = new SaisieDeFormulaire("IDENTITE", 1, Map.of("NOM", "Jeanne Lavoie"),
                    Map.of("NOM", new SaisieDeFormulaire.ValeurEmportee("Jeanne Lavoie",
                            Instant.parse("2027-03-01T12:00:00Z"))));
            UUID tache = conflit(new CommandeDeSaisie(new OperationDeTerrain(UUID.randomUUID(),
                    NatureDOperation.FORMULAIRE, UUID.randomUUID(), 0, Instant.parse("2027-03-01T14:56:00Z")), null,
                    null, reprise), true);

            avecFormulaires.appliquer(equipe(), tache.toString(), 1);

            assertThat(versees).containsExactly(reprise.sansPreremplissages());
        }

        @Test
        @DisplayName("une note est consignée au dossier de l'usager, quelle que soit la version")
        void note() {
            UUID tache = conflit(ReconciliationApplicationTest.note(), true);
            tacheAchevable = false;

            VueReconciliation vue = reconcilier.appliquer(equipe(), tache.toString(), 0);

            assertThat(rejoues).containsExactly("note Bain donné. pour " + JEANNE);
            assertThat(vue.tacheAchevee()).isFalse();
        }

        @Test
        @DisplayName("si le service a changé depuis la lecture, rien n'est appliqué ni consigné")
        void etatChange() {
            UUID tache = conflit(ReconciliationApplicationTest.confirmation(), true);
            version = 2;

            assertThatThrownBy(() -> reconcilier.appliquer(equipe(), tache.toString(), 1))
                    .isInstanceOf(EtatChangeDepuisLaLecture.class);
            assertThat(rejoues).isEmpty();
            assertThat(decisions).isEmpty();
            assertThat(achevees).isEmpty();
        }

        @Test
        @DisplayName("si le module refuse la saisie, ou si la décision est devancée, rien n'est gardé")
        void refusDuModule() {
            UUID tache = conflit(ReconciliationApplicationTest.confirmation(), true);
            reconcilier = new ReconcilierLesSaisies(new ReconcilierLesSaisies.Ports(new Conflits(), new Occurrences(),
                    new Services(), (contexte, usager, note) -> {
                        rejoues.add("note");
                        return UUID.randomUUID().toString();
                    }, (contexte, id, fait, constat) -> {
                        throw new RegleMetierViolee("Cette saisie vient d'être réconciliée par quelqu'un d'autre.");
                    }), new ReconcilierLesSaisies.Moyens(new Transaction(), CALENDRIER));

            assertThatThrownBy(() -> reconcilier.appliquer(equipe(), tache.toString(), 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(rejoues).isEmpty();
            assertThat(decisions).isEmpty();
        }

        @Test
        @DisplayName("exige la version lue, et une seule décision")
        void versionEtUneFois() {
            UUID tache = conflit(ReconciliationApplicationTest.note(), true);

            assertThatThrownBy(() -> reconcilier.appliquer(equipe(), tache.toString(), null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("version");
            reconcilier.appliquer(equipe(), tache.toString(), 1);
            assertThatThrownBy(() -> reconcilier.appliquer(equipe(), tache.toString(), 1))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà");
            assertThatThrownBy(() -> reconcilier.ecarter(equipe(), tache.toString(), "Doublon"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(decisions).hasSize(1);
        }
    }

    @Nested
    @DisplayName("Écarter")
    class Ecarter {

        @Test
        @DisplayName("la saisie est écartée avec son motif, rien n'est rejoué, et la tâche est achevée")
        void motive() {
            UUID tache = conflit(confirmation(), false);

            VueReconciliation vue = reconcilier.ecarter(equipe(), tache.toString(), " Visite annulée ");

            assertThat(rejoues).isEmpty();
            assertThat(vue.decision().sens()).isEqualTo("ECARTEE");
            assertThat(vue.decision().motif()).isEqualTo("Visite annulée");
            assertThat(vue.decision().versionDuService()).isNull();
            assertThat(achevees).singleElement().asString().endsWith("Saisie hors ligne écartée : Visite annulée");
            assertThat(vue.tacheAchevee()).isTrue();
        }

        @Test
        @DisplayName("sans motif, rien n'est consigné")
        void sansMotif() {
            UUID tache = conflit(confirmation(), true);

            assertThatThrownBy(() -> reconcilier.ecarter(equipe(), tache.toString(), " "))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("exige un motif");
            assertThat(decisions).isEmpty();
            assertThat(achevees).isEmpty();
        }
    }
}
