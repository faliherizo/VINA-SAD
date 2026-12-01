package ca.vinaitsolution.telesoin.application.sante;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai;
import ca.vinaitsolution.telesoin.application.doubles.MedicationEnSadDEssai;
import ca.vinaitsolution.telesoin.application.sante.ConsignerUnSuiviDeLaMedication.AllergieAVerser;
import ca.vinaitsolution.telesoin.application.sante.ConsignerUnSuiviDeLaMedication.CommandeSuivi;
import ca.vinaitsolution.telesoin.application.sante.ConsignerUnSuiviDeLaMedication.SuiteAOuvrir;
import ca.vinaitsolution.telesoin.application.sante.ConsignerUneAdministration.CommandeAdministration;
import ca.vinaitsolution.telesoin.application.sante.ConsignerUneAdministration.Correction;
import ca.vinaitsolution.telesoin.domain.exercice.ChampDExerciceNonAutorise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.HistoriqueDesAdministrations.Etat;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Médication en SAD (addenda 1, Q40; critères 4.1 et 3.2; ADR-0176) : administrations consignées sous la règle de
 * l'acte délégué par voie, suivi infirmier sous la règle du volet, suites versées au volet allergique et aux tâches,
 * addenda; lecture du personnel soignant.
 */
@DisplayName("Médication en SAD — cas d'utilisation (US-561)")
class MedicationEnSadApplicationTest {

    private static final Instant MAINTENANT = ConsignationDEssai.MAINTENANT;
    private static final Instant HUIT_HEURES = MAINTENANT.minus(Duration.ofHours(4));
    private static final String DOSE = "1 comprimé de 50 mg";

    private MedicationEnSadDEssai essai;
    private UUID metoprolol;

    @BeforeEach
    void preparer() {
        essai = new MedicationEnSadDEssai();
        metoprolol = essai.metoprolol();
    }

    private VueDuSuiviDeLaMedication administrer(ContexteAutorisation qui, CommandeAdministration commande) {
        return essai.administrer.consigner(qui, essai.rita(), commande);
    }

    private CommandeAdministration prevue() {
        return new CommandeAdministration(metoprolol, IssueDAdministration.PREVUE, HUIT_HEURES, null, DOSE, null, null,
                null, null);
    }

    private CommandeAdministration donnee(UUID realise) {
        return new CommandeAdministration(metoprolol, IssueDAdministration.DONNEE, null, HUIT_HEURES, DOSE, null, null,
                realise, null);
    }

    private CommandeAdministration nonDonnee(UUID realise, Correction correction) {
        return new CommandeAdministration(metoprolol, IssueDAdministration.NON_DONNEE, null, null, null,
                essai.voie("ORALE"), "Refus : nausées", realise, correction);
    }

    private static UUID identifiant(VueDuSuiviDeLaMedication.VueAdministration vue) {
        return UUID.fromString(vue.identifiant());
    }

    private CommandeSuivi suivi(String adhesion, String reaction, String intervention, AllergieAVerser allergie,
                                SuiteAOuvrir suite) {
        return new CommandeSuivi(metoprolol, HUIT_HEURES, essai.adhesion(adhesion), null, reaction, intervention,
                allergie, suite, null);
    }

    private AllergieAVerser allergie(String substance, String criticite) {
        return new AllergieAVerser(substance, essai.banc.referentiels.categorie(ConsignationDEssai.ICI, "MEDICAMENT"),
                essai.banc.referentiels.criticite(ConsignationDEssai.ICI, criticite));
    }

    @Nested
    @DisplayName("Administrations consignées")
    class Administrations {

        @Test
        @DisplayName("une prise prévue, puis donnée qui la documente : la voie de la ligne par défaut, l'intervenant imputé")
        void prevueEtDonnee() {
            VueDuSuiviDeLaMedication vue = administrer(essai.infirmiere(), prevue());
            UUID prevue = identifiant(vue.administrations().getFirst());
            assertThat(vue.administrations().getFirst().etat()).isEqualTo(Etat.A_FAIRE);

            vue = administrer(essai.infirmiere(), donnee(prevue));

            assertThat(vue.administrations()).extracting(VueDuSuiviDeLaMedication.VueAdministration::issue,
                            VueDuSuiviDeLaMedication.VueAdministration::etat)
                    .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple(IssueDAdministration.PREVUE,
                                    Etat.REALISEE),
                            org.assertj.core.groups.Tuple.tuple(IssueDAdministration.DONNEE, Etat.CONSIGNEE));
            VueDuSuiviDeLaMedication.VueAdministration donnee = vue.administrations().stream()
                    .filter(administration -> administration.issue() == IssueDAdministration.DONNEE).findFirst()
                    .orElseThrow();
            assertThat(donnee.realise()).isEqualTo(prevue.toString());
            assertThat(donnee.voie().code()).isEqualTo("ORALE");
            assertThat(donnee.denomination()).isEqualTo("Metoprolol 50 mg");
            assertThat(donnee.consigneePar()).isEqualTo("inf.essai");
            assertThat(donnee.consigneeA()).isEqualTo(MAINTENANT);
            assertThat(vue.administrations().stream().filter(administration -> administration.issue()
                    == IssueDAdministration.PREVUE).findFirst().orElseThrow().realiseePar())
                    .isEqualTo(donnee.identifiant());
        }

        @Test
        @DisplayName("une prise non donnée dit pourquoi; une prise documentée ne l'est qu'une fois")
        void priseNonDonnee() {
            UUID prevue = identifiant(administrer(essai.infirmiere(), prevue()).administrations().getFirst());
            VueDuSuiviDeLaMedication vue = administrer(essai.infirmiere(), nonDonnee(prevue, null));
            assertThat(vue.administrations()).anySatisfy(administration -> {
                assertThat(administration.issue()).isEqualTo(IssueDAdministration.NON_DONNEE);
                assertThat(administration.motif()).isEqualTo("Refus : nausées");
            });
            assertThatThrownBy(() -> administrer(essai.infirmiere(), donnee(prevue)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Cette prise n'est plus à faire : elle est déjà documentée, ou corrigée.");
        }

        @Test
        @DisplayName("un addendum corrige une prise sans l'effacer, une seule fois, en gardant sa nature")
        void correction() {
            UUID donnee = identifiant(administrer(essai.infirmiere(), donnee(null)).administrations().getFirst());
            VueDuSuiviDeLaMedication vue = administrer(essai.infirmiere(), nonDonnee(null,
                    new Correction(donnee, "Consignée donnée par erreur")));

            assertThat(vue.administrations()).hasSize(2).anySatisfy(administration -> {
                assertThat(administration.identifiant()).isEqualTo(donnee.toString());
                assertThat(administration.etat()).isEqualTo(Etat.CORRIGEE);
                assertThat(administration.corrigeePar()).isNotNull();
            }).anySatisfy(administration -> {
                assertThat(administration.corrige()).isEqualTo(donnee.toString());
                assertThat(administration.motifDeCorrection()).isEqualTo("Consignée donnée par erreur");
            });
            assertThatThrownBy(() -> administrer(essai.infirmiere(), nonDonnee(null, new Correction(donnee, "Encore"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Cette administration est déjà corrigée : corrigez l'addendum le plus récent.");
            UUID prevue = identifiant(administrer(essai.infirmiere(), prevue()).administrations().stream()
                    .filter(administration -> administration.issue() == IssueDAdministration.PREVUE).findFirst()
                    .orElseThrow());
            assertThatThrownBy(() -> administrer(essai.infirmiere(), nonDonnee(null, new Correction(prevue, "Erreur"))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("garde sa nature");
        }

        @Test
        @DisplayName("un médicament arrêté ne s'administre plus, mais une administration passée se corrige encore")
        void medicamentArrete() {
            UUID donnee = identifiant(administrer(essai.infirmiere(), donnee(null)).administrations().getFirst());
            essai.banc.arreterLeMedicament(essai.infirmiere(), metoprolol);

            assertThatThrownBy(() -> administrer(essai.infirmiere(), prevue())).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Ce médicament est arrêté au profil : il ne s'administre plus.");
            assertThat(administrer(essai.infirmiere(), nonDonnee(null, new Correction(donnee, "Erreur")))
                    .administrations()).hasSize(2);
        }

        @Test
        @DisplayName("refuse une commande absente, un médicament non choisi ou hors du profil de l'usager")
        void saisies() {
            assertThatThrownBy(() -> administrer(essai.infirmiere(), null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Inscrivez l'administration : le médicament, l'issue, la dose, la voie et l'heure.");
            assertThatThrownBy(() -> administrer(essai.infirmiere(), new CommandeAdministration(null,
                    IssueDAdministration.PREVUE, HUIT_HEURES, null, DOSE, null, null, null, null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("Choisissez le médicament du profil.");
            assertThatThrownBy(() -> administrer(essai.infirmiere(), new CommandeAdministration(UUID.randomUUID(),
                    IssueDAdministration.PREVUE, HUIT_HEURES, null, DOSE, null, null, null, null)))
                    .isInstanceOf(RessourceIntrouvable.class)
                    .hasMessage("Ce médicament n'est pas au profil de cet usager.");
            assertThatThrownBy(() -> administrer(essai.infirmiere(), new CommandeAdministration(metoprolol, null,
                    HUIT_HEURES, null, DOSE, null, null, null, null))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("par quelle voie");
        }

        @Test
        @DisplayName("seul l'intervenant soignant consigne; le pilotage lit sans consigner")
        void permission() {
            assertThatThrownBy(() -> administrer(essai.banc.pilotage, prevue())).isInstanceOf(AccesRefuse.class);
            assertThat(essai.consulter.lire(essai.banc.pilotage, essai.rita()).medicaments()).hasSize(1);
        }
    }

    @Nested
    @DisplayName("L'acte délégué relève du champ d'exercice, par voie")
    class ActeDelegue {

        @Test
        @DisplayName("sans règle, la permission seule décide, comme pour le profil")
        void sansRegle() {
            assertThat(administrer(essai.travailleuseSociale(), donnee(null)).administrations()).hasSize(1);
        }

        @Test
        @DisplayName("la voie orale réservée aux infirmières : refus typé hors du champ, la prévision reste permise")
        void voieReservee() {
            essai.reserverLaVoie("ORALE", "INFIRMIERE");

            assertThatThrownBy(() -> administrer(essai.travailleuseSociale(), donnee(null)))
                    .isInstanceOf(ChampDExerciceNonAutorise.class)
                    .hasMessageContaining("ne vous permet pas de administrer un médicament par cette voie");
            assertThatThrownBy(() -> administrer(essai.travailleuseSociale(), nonDonnee(null, null)))
                    .isInstanceOf(ChampDExerciceNonAutorise.class);
            assertThat(administrer(essai.travailleuseSociale(), prevue()).administrations()).hasSize(1);
            assertThat(administrer(essai.infirmiere(), donnee(null)).administrations()).hasSize(2);
        }

        @Test
        @DisplayName("la règle vise la voie de l'acte : une voie non réservée reste ouverte")
        void autreVoie() {
            essai.reserverLaVoie("ORALE", "INFIRMIERE");
            CommandeAdministration inhalee = new CommandeAdministration(metoprolol, IssueDAdministration.DONNEE, null,
                    HUIT_HEURES, "2 inhalations", essai.voie("INHALEE"), null, null, null);

            VueDuSuiviDeLaMedication vue = administrer(essai.travailleuseSociale(), inhalee);

            assertThat(vue.administrations().getFirst().voie().code()).isEqualTo("INHALEE");
        }
    }

    @Nested
    @DisplayName("Suivi infirmier de la médication")
    class Suivi {

        @Test
        @DisplayName("une adhésion conforme se consigne seule; un écart exige l'intervention")
        void ecart() {
            VueDuSuiviDeLaMedication vue = essai.suivre.consigner(essai.infirmiere(), essai.rita(),
                    suivi("PRISE_CONFORME", null, null, null, null));
            assertThat(vue.observations()).singleElement().satisfies(observation -> {
                assertThat(observation.ecart()).isFalse();
                assertThat(observation.adhesion().code()).isEqualTo("PRISE_CONFORME");
                assertThat(observation.denomination()).isEqualTo("Metoprolol 50 mg");
            });
            assertThatThrownBy(() -> essai.suivre.consigner(essai.infirmiere(), essai.rita(),
                    suivi("REFUS", null, null, null, null))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("appellent une intervention");
            assertThat(essai.suivre.consigner(essai.infirmiere(), essai.rita(),
                    suivi("REFUS", null, "Appel au médecin traitant", null, null)).observations())
                    .anySatisfy(observation -> assertThat(observation.ecart()).isTrue());
        }

        @Test
        @DisplayName("une réaction versée crée l'allergie au volet, et la suite ouvre une tâche d'origine médication")
        void suites() {
            VueDuSuiviDeLaMedication vue = essai.suivre.consigner(essai.infirmiere(), essai.rita(),
                    suivi("PRISE_CONFORME", "Urticaire au tronc", "Antihistaminique, médecin avisé",
                            allergie("Metoprolol", "MODEREE"), new SuiteAOuvrir("Réévaluer la peau demain",
                                    MAINTENANT.plus(Duration.ofDays(1)))));

            VueDuSuiviDeLaMedication.VueObservation observation = vue.observations().getFirst();
            List<AllergieOuIntolerance> allergies = essai.banc.allergies.duDossier(essai.infirmiere(), essai.rita());
            assertThat(allergies).singleElement().satisfies(allergie -> {
                assertThat(allergie.identifiant().toString()).isEqualTo(observation.allergie());
                assertThat(allergie.reaction()).contains("Urticaire au tronc");
            });
            Tache tache = essai.taches.contenu.getFirst();
            assertThat(tache.identifiant().toString()).isEqualTo(observation.tache());
            assertThat(tache.origine()).isEqualTo(OrigineTache.MEDICATION);
            assertThat(tache.faitDeclencheur()).contains(UUID.fromString(observation.identifiant()));
            assertThat(tache.libelle()).isEqualTo("Réévaluer la peau demain");
            assertThat(essai.transaction.ouvertes).isEqualTo(1);
        }

        @Test
        @DisplayName("une allergie déjà connue est reprise telle quelle : ni doublée, ni écrasée")
        void allergieConnue() {
            UUID connue = UUID.fromString(essai.banc.tenirLesAllergies.consigner(essai.infirmiere(),
                    new TenirLesAllergies.Consignation(essai.rita(), "Metoprolol",
                            essai.banc.referentiels.categorie(ConsignationDEssai.ICI, "MEDICAMENT"),
                            essai.banc.referentiels.criticite(ConsignationDEssai.ICI, "LEGERE"), "Prurit"))
                    .allergies().getFirst().identifiant());

            VueDuSuiviDeLaMedication vue = essai.suivre.consigner(essai.infirmiere(), essai.rita(),
                    suivi("PRISE_CONFORME", "Urticaire", "Médecin avisé", allergie("  metoprolol ", "SEVERE"), null));

            assertThat(vue.observations().getFirst().allergie()).isEqualTo(connue.toString());
            assertThat(essai.banc.allergies.duDossier(essai.infirmiere(), essai.rita())).singleElement()
                    .satisfies(allergie -> {
                        assertThat(allergie.reaction()).contains("Prurit");
                        assertThat(allergie.criticite().valeur()).isEqualTo(
                                essai.banc.referentiels.criticite(ConsignationDEssai.ICI, "LEGERE"));
                    });
        }

        @Test
        @DisplayName("sans réaction décrite, rien n'est versé ni consigné")
        void sansReaction() {
            assertThatThrownBy(() -> essai.suivre.consigner(essai.infirmiere(), essai.rita(),
                    suivi("REFUS", null, "Rappel", allergie("Metoprolol", "LEGERE"), null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Seule une réaction observée se verse au volet allergique : décrivez-la.");
            assertThat(essai.banc.allergies.duDossier(essai.infirmiere(), essai.rita())).isEmpty();
            assertThat(essai.observations.contenu).isEmpty();
        }

        @Test
        @DisplayName("un suivi sur la médication entière; un addendum le corrige une seule fois")
        void correction() {
            VueDuSuiviDeLaMedication vue = essai.suivre.consigner(essai.infirmiere(), essai.rita(),
                    new CommandeSuivi(null, HUIT_HEURES, essai.adhesion("NON_EVALUEE"), null, null, null, null, null,
                            null));
            UUID premier = UUID.fromString(vue.observations().getFirst().identifiant());
            assertThat(vue.observations().getFirst().medicament()).isNull();
            CommandeSuivi addendum = new CommandeSuivi(metoprolol, HUIT_HEURES, essai.adhesion("NON_PRISE"), null,
                    null, "Pilulier préparé avec la fille", null, null,
                    new ConsignerUnSuiviDeLaMedication.Correction(premier, "Adhésion évaluée au retour"));

            vue = essai.suivre.consigner(essai.infirmiere(), essai.rita(), addendum);

            assertThat(vue.observations()).hasSize(2).anySatisfy(observation -> {
                assertThat(observation.identifiant()).isEqualTo(premier.toString());
                assertThat(observation.corrigeePar()).isNotNull();
            }).anySatisfy(observation -> {
                assertThat(observation.corrige()).isEqualTo(premier.toString());
                assertThat(observation.motifDeCorrection()).isEqualTo("Adhésion évaluée au retour");
            });
            assertThatThrownBy(() -> essai.suivre.consigner(essai.infirmiere(), essai.rita(), addendum))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Ce suivi est déjà corrigé : corrigez l'addendum le plus récent.");
        }

        @Test
        @DisplayName("le suivi réservé aux infirmières : refus typé hors du champ; commande absente refusée")
        void regleDuVolet() {
            essai.reserverLeSuivi("INFIRMIERE");
            assertThatThrownBy(() -> essai.suivre.consigner(essai.travailleuseSociale(), essai.rita(),
                    suivi("PRISE_CONFORME", null, null, null, null))).isInstanceOf(ChampDExerciceNonAutorise.class)
                    .hasMessageContaining("assurer le suivi infirmier de la médication");
            assertThatThrownBy(() -> essai.suivre.consigner(essai.infirmiere(), essai.rita(), null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("Inscrivez le suivi : l'heure de l'observation et l'adhésion à la prise.");
        }
    }

    @Nested
    @DisplayName("Lecture")
    class Lecture {

        @Test
        @DisplayName("rend le profil, les voies et adhésions actives, administrations et suivi")
        void vue() {
            administrer(essai.infirmiere(), prevue());
            essai.suivre.consigner(essai.infirmiere(), essai.rita(), suivi("PRISE_CONFORME", null, null, null, null));

            VueDuSuiviDeLaMedication vue = essai.consulter.lire(essai.infirmiere(), essai.rita());

            assertThat(vue.usager()).isEqualTo(essai.rita().toString());
            assertThat(vue.medicaments()).singleElement().satisfies(medicament -> {
                assertThat(medicament.actif()).isTrue();
                assertThat(medicament.voie().code()).isEqualTo("ORALE");
                assertThat(medicament.posologie()).isEqualTo("1 comprimé par jour");
            });
            assertThat(vue.voies()).extracting(voie -> voie.code()).contains("ORALE", "INHALEE");
            assertThat(vue.adhesions()).extracting(VueDuSuiviDeLaMedication.VueAdhesion::code,
                            VueDuSuiviDeLaMedication.VueAdhesion::estUnEcart)
                    .contains(org.assertj.core.groups.Tuple.tuple("REFUS", true),
                            org.assertj.core.groups.Tuple.tuple("PRISE_CONFORME", false));
            assertThat(vue.administrations()).hasSize(1);
            assertThat(vue.observations()).hasSize(1);
        }

        @Test
        @DisplayName("refuse le proche et l'usager lui-même : une lecture du personnel soignant")
        void personnelSeulement() {
            ContexteAutorisation proche = new ContexteAutorisation("proche", ConsignationDEssai.ICI, Set.of(),
                    EnumSet.of(Role.ROLE_TS_PROCHE));
            assertThatThrownBy(() -> essai.consulter.lire(proche, essai.rita())).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("la chronologie date administrations et suivi sous « Médication », corrigés marqués")
        void chronologie() {
            UUID donnee = identifiant(administrer(essai.infirmiere(), donnee(null)).administrations().getFirst());
            administrer(essai.infirmiere(), nonDonnee(null, new Correction(donnee, "Erreur")));
            essai.suivre.consigner(essai.infirmiere(), essai.rita(), suivi("REFUS", "Nausées", "Rappel", null, null));
            essai.suivre.consigner(essai.infirmiere(), essai.rita(), new CommandeSuivi(null, HUIT_HEURES,
                    essai.adhesion("NON_EVALUEE"), null, null, null, null, null, null));

            List<ConsulterLaChronologie.Entree> recentes = essai.chronologie().recentes(essai.infirmiere(),
                    essai.rita());
            List<ConsulterLaChronologie.Entree> toutes = essai.chronologie().toutes(essai.infirmiere(),
                    essai.rita());

            assertThat(toutes).isEqualTo(recentes).hasSize(4)
                    .allMatch(entree -> entree.nature() == ConsulterLaChronologie.Nature.MEDICATION);
            assertThat(recentes).extracting(ConsulterLaChronologie.Entree::titre).contains(
                    "Administration donnée — Metoprolol 50 mg", "Administration non donnée — Metoprolol 50 mg",
                    "Suivi de la médication — Metoprolol 50 mg", "Suivi de la médication — médication");
            assertThat(recentes).anySatisfy(entree -> assertThat(entree.detail())
                    .isEqualTo("1 comprimé de 50 mg (corrigé par addendum)"));
            assertThat(recentes).anySatisfy(entree -> assertThat(entree.detail())
                    .isEqualTo("Refus de la personne — Nausées — Rappel"));
        }
    }
}
