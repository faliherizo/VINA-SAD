package ca.vinaitsolution.telesoin.domain;

import static ca.vinaitsolution.telesoin.domain.tache.CycleDEssaiDesTaches.CYCLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.evaluation.PeriodeExtraction;
import ca.vinaitsolution.telesoin.domain.evaluation.Pseudonyme;
import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.sante.ResumeSante;
import ca.vinaitsolution.telesoin.domain.suivi.EtatPersisteEpisode;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Les derniers chemins que la suite ne parcourait pas.
 *
 * <p>Ce sont pour l'essentiel des <em>secondes moitiés</em> de garde : le code vérifiait
 * {@code x == null || x.isBlank()} et seule la première branche était éprouvée. C'est presque
 * toujours la seconde qui survient en production — un formulaire envoie une chaîne vide là où le
 * code attendait une absence — et une garde à moitié testée est une garde dont on ignore si elle
 * tient.
 */
@DisplayName("Derniers chemins non éprouvés")
class DerniersCheminsNonEprouvesTest {
    /** Valeur du référentiel des types d'intervention : la note n'en retient que l'identifiant. */
    private static final ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur TYPE_D_INTERVENTION =
            new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(
                    java.util.UUID.fromString("0000000a-0000-4000-8000-000000000001"));


    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");

    @Nested
    @DisplayName("Parc")
    class Parc {

        @Test
        @DisplayName("seul le stock est disponible, seul le retrait est terminal")
        void disponibiliteEtTerminaison() {
            /*
             * Ces deux prédicats commandent la réserve annoncée à la section 12 : compter un
             * appareil en désinfection comme disponible ferait promettre un déploiement que le
             * magasin ne peut pas honorer.
             */
            for (EtatAppareil etat : EtatAppareil.values()) {
                assertThat(etat.estDisponible())
                        .as("disponible ? %s", etat)
                        .isEqualTo(etat == EtatAppareil.EN_STOCK);
                assertThat(etat.estTerminal())
                        .as("terminal ? %s", etat)
                        .isEqualTo(etat == EtatAppareil.RETIRE);
            }
        }

        @Test
        @DisplayName("seule la passerelle ne produit aucune mesure")
        void passerelleSansMesure() {
            for (FamilleAppareil famille : FamilleAppareil.values()) {
                assertThat(famille.estUnRelais())
                        .as("passerelle ? %s", famille)
                        .isEqualTo(famille.parametresProduits().isEmpty());
            }
        }
    }

    @Nested
    @DisplayName("Tâches")
    class Taches {

        private Tache.Ouverture ouverture(String creePar, String libelle) {
            return new Tache.Ouverture(USAGER, CIUSSS, libelle, T0.plusSeconds(86400),
                    "inf.tremblay", new IdentifiantEquipe(UUID.randomUUID()),
                    OrigineTache.MANUELLE, null, creePar);
        }

        @Test
        @DisplayName("la création d'une tâche est imputable, et son libellé obligatoire")
        void exigeAuteurEtLibelle() {
            assertThatThrownBy(() -> Tache.ouvrir(ouverture(null, "Rappeler"), CYCLE, T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
            assertThatThrownBy(() -> Tache.ouvrir(ouverture("  ", "Rappeler"), CYCLE, T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Tache.ouvrir(ouverture("inf.tremblay", null), CYCLE, T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("libellé");
            assertThatThrownBy(() -> Tache.ouvrir(ouverture("inf.tremblay", "  "), CYCLE, T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une tâche fraîchement ouverte accepte d'être renommée")
        void tacheOuverteModifiable() {
            // La garde d'état interroge un état qui n'est pas encore posé pendant l'ouverture :
            // ce cas doit passer, sinon aucune tâche ne pourrait recevoir son libellé.
            Tache tache = Tache.ouvrir(ouverture("inf.tremblay", "Rappeler"), CYCLE, T0);

            tache.renommer("Rappeler dans la journée");

            assertThat(tache.libelle()).isEqualTo("Rappeler dans la journée");
        }
    }

    @Nested
    @DisplayName("Notes d'intervention et journal")
    class NotesEtJournal {

        private NoteIntervention note(String auteur, Instant realiseeA, Instant consigneeA) {
            return new NoteIntervention(UUID.randomUUID(), USAGER, CIUSSS,
                    TYPE_D_INTERVENTION, "Appel de suivi", Duration.ofMinutes(10),
                    null, null, null, auteur, realiseeA, consigneeA);
        }

        @Test
        @DisplayName("une note porte son auteur et ses deux horodatages")
        void noteExigeAuteurEtHorodatages() {
            /*
             * L'écart entre l'heure de réalisation et celle de consignation est ce qui permet de
             * distinguer une note écrite sur le moment d'une note reconstituée le lendemain — une
             * distinction qui compte en revue de dossier.
             */
            assertThatThrownBy(() -> note(null, T0, T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> note("  ", T0, T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> note("inf.tremblay", null, T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> note("inf.tremblay", T0, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une entrée de journal porte son auteur, nul comme vide")
        void journalExigeSonAuteur() {
            for (String auteur : new String[] {null, "   "}) {
                assertThatThrownBy(() -> new EntreeJournal(UUID.randomUUID(), CIUSSS, auteur,
                        Set.of(Role.ROLE_TS_INTERVENANT), ActeJournalise.CONSULTER_COHORTE,
                        USAGER, T0, 12L, true))
                        .as("auteur « %s »", auteur)
                        .isInstanceOf(RegleMetierViolee.class);
            }
        }
    }

    @Nested
    @DisplayName("Évaluation")
    class Evaluation {

        @Test
        @DisplayName("un pseudonyme ne peut pas être vide")
        void pseudonymeNonVide() {
            assertThatThrownBy(() -> new Pseudonyme(null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Pseudonyme("   "))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la durée d'une période d'extraction se compte en jours entiers")
        void dureeEnJours() {
            PeriodeExtraction periode =
                    new PeriodeExtraction(T0, T0.plus(Duration.ofDays(30)));

            assertThat(periode.joursCouverts()).isEqualTo(30);
        }
    }

    @Nested
    @DisplayName("Suivi et alerte")
    class SuiviEtAlerte {

        private OuvertureEpisode ouverture() {
            return new OuvertureEpisode(USAGER, CIUSSS, "MPOC-STD", 1,
                    new IdentifiantEquipe(UUID.randomUUID()));
        }

        @Test
        @DisplayName("un épisode exige sa date d'activation")
        void episodeExigeSonActivation() {
            assertThatThrownBy(() -> EpisodeSuivi.activer(ouverture(), null, "inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("activation");
        }

        @Test
        @DisplayName("reconstitué sans histoire, l'épisode garde celle de son activation")
        void episodeSansHistoire() {
            /*
             * Un épisode sans aucune transition serait un épisode sans origine : la revue de
             * dossier ne saurait plus dire quand ni par qui le suivi a commencé.
             */
            EpisodeSuivi recharge = EpisodeSuivi.reconstituer(UUID.randomUUID(), ouverture(),
                    new EtatPersisteEpisode(EtatSuivi.ACTIF, T0, null, null));

            assertThat(recharge.transitions()).isNotEmpty();
            assertThat(recharge.ouverture().protocoleDuSuivi()).map(ProtocoleDuSuivi::code).contains("MPOC-STD");
        }

        @Test
        @DisplayName("une alerte exige son horodatage de génération et un intervenant identifié")
        void alerteExigeHorodatageEtIntervenant() {
            SignalementAlerte signalement = new SignalementAlerte(USAGER, CIUSSS, "SPO2-BAS",
                    "Saturation basse", NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("88"), null, 1, UUID.randomUUID(), null);

            assertThatThrownBy(() -> Alerte.generer(signalement, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("génération");

            Alerte alerte = Alerte.generer(signalement, T0);
            assertThatThrownBy(() -> alerte.prendreEnCharge(null, T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> alerte.prendreEnCharge("  ", T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Numéro d'assurance maladie et interprétation")
    class NamEtInterpretation {

        @Test
        @DisplayName("un NAM dont la date encodée est impossible est refusé")
        void dateEncodeeImpossible() {
            /*
             * Le mois et le jour sont inscrits dans le numéro lui-même. Un mois 00 ou un jour 32
             * désigne une saisie fautive que la clé de contrôle ne suffit pas toujours à écarter,
             * et le rapprochement avec le dossier clinique échouerait sans qu'on sache pourquoi.
             */
            assertThatThrownBy(() -> new NumeroAssuranceMaladie("LAVJ00010111"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new NumeroAssuranceMaladie("LAVJ50990111"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un NAM se présente sous sa forme groupée")
        void formeGroupee() {
            NumeroAssuranceMaladie nam = new NumeroAssuranceMaladie("LAVJ50010111");

            assertThat(nam.toString()).isEqualTo(nam.formate()).isEqualTo("LAVJ-5001-0111");
        }

        @Test
        @DisplayName("un dossier de santé vide s'expose comme tel, sans blanc")
        void dossierVide() {
            /*
             * « Allergies : » suivi de rien se lit comme une information manquante — ce qui, en
             * matière d'allergie, conduit à vérifier ailleurs. « Aucune consignée » dit ce que le
             * dossier sait, et l'ambiguïté disparaît.
             */
            DonneesAInterpreter donnees = new DonneesAInterpreter(USAGER, CIUSSS, "MPOC",
                    T0.minus(Duration.ofDays(7)), T0, null, null,
                    List.of(new DonneesAInterpreter.PointObserve("Poids", new BigDecimal("74"),
                            "kg", T0, null, false)),
                    List.of(), List.of(), null,
                    new ResumeSante(List.of(), List.of(), List.of(), "Aucune allergie connue"));

            String expose = donnees.exposeSansIdentifiantDirect();

            assertThat(expose).contains("Problèmes de santé actifs : aucun consigné");
            assertThat(expose).contains("Allergies et intolérances : Aucune allergie connue");
            assertThat(expose).contains("Médication active : aucune consignée");
        }

        @Test
        @DisplayName("un dossier renseigné énumère ce qu'il contient")
        void dossierRenseigne() {
            DonneesAInterpreter donnees = new DonneesAInterpreter(USAGER, CIUSSS, "MPOC",
                    T0.minus(Duration.ofDays(7)), T0, null, null,
                    List.of(new DonneesAInterpreter.PointObserve("Poids", new BigDecimal("74"),
                            "kg", T0, null, false)),
                    List.of(), List.of(), null,
                    new ResumeSante(List.of("MPOC sévère"), List.of("Pénicilline"),
                            List.of("Salbutamol"), "Allergies connues"));

            String expose = donnees.exposeSansIdentifiantDirect();

            assertThat(expose).contains("MPOC sévère").contains("Pénicilline")
                    .contains("Salbutamol");
        }
    }
}
