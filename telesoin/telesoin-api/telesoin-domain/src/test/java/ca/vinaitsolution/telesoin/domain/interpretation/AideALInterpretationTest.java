package ca.vinaitsolution.telesoin.domain.interpretation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Aide à l'interprétation — les garde-fous, plus que le contenu.
 *
 * <p>Ce qui est éprouvé ici n'est pas la qualité d'une lecture : aucun essai ne peut l'établir. Ce
 * sont les formes que le domaine <strong>refuse</strong>, quel que soit le rédacteur — une piste
 * sans rien à vérifier, une observation sans appui, une préoccupation sans conduite à tenir, une
 * synthèse produite sur un dossier vide, une lecture présentée comme actuelle trois jours plus tard.
 * Un modèle de langage produit spontanément chacune de ces formes ; c'est ici qu'elles s'arrêtent.
 */
@DisplayName("Aide à l'interprétation clinique")
class AideALInterpretationTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final Instant DEBUT = MAINTENANT.minus(Duration.ofDays(14));

    private static DonneesAInterpreter donneesGarnies() {
        return new DonneesAInterpreter(USAGER, CAPITALE, "MPOC-STANDARD", DEBUT, MAINTENANT, null,
                new DonneesAInterpreter.ProfilSommaire(78, "féminin"),
                List.of(new DonneesAInterpreter.PointObserve("Saturation en oxygène",
                        new BigDecimal("88"), "%", MAINTENANT.minus(Duration.ofHours(3)),
                        "plancher 90 %", true)),
                List.of(new DonneesAInterpreter.ReponseObservee("MPOC-HEBDO", "Suivi hebdomadaire",
                        MAINTENANT.minus(Duration.ofHours(2)),
                        List.of(new DonneesAInterpreter.LigneDeReponse("Essoufflement au repos ?",
                                "oui")))),
                List.of(new DonneesAInterpreter.AlerteObservee("URGENTE", "Saturation sous le plancher",
                        MAINTENANT.minus(Duration.ofHours(3)), "OUVERTE")),
                new DonneesAInterpreter.AdherenceObservee(14, 12, 1, 1), null);
    }

    private static DonneesAInterpreter donneesVides() {
        return new DonneesAInterpreter(USAGER, CAPITALE, "MPOC-STANDARD", DEBUT, MAINTENANT, null,
                new DonneesAInterpreter.ProfilSommaire(78, "féminin"),
                List.of(), List.of(), List.of(), null, null);
    }

    private static Observation observation() {
        return new Observation("Saturation en oxygène",
                "trois relevés sous le plancher du protocole en quarante-huit heures",
                "88 %, 89 % et 88 % les 13, 14 et 15 novembre ; plancher publié à 90 %");
    }

    private static PisteClinique piste() {
        return new PisteClinique("Exacerbation de MPOC",
                "désaturation répétée concomitante d'un essoufflement au repos déclaré",
                PisteClinique.Certitude.MODEREE,
                List.of("auscultation", "coloration et volume des expectorations",
                        "température corporelle"));
    }

    private static Recommandation recommandation() {
        return new Recommandation("Joindre l'usagère pour évaluation respiratoire",
                Duration.ofHours(4), "désaturation répétée sous le plancher du protocole");
    }

    /** Le même constat, dans les mots de la personne suivie : ni seuil, ni valeur, ni protocole. */
    private static final String POUR_USAGER =
            "Vos mesures des derniers jours ont été relues par votre équipe de soins.";

    private static SyntheseClinique.Redaction redaction(NiveauDePreoccupation niveau) {
        return new SyntheseClinique.Redaction(niveau,
                "Trois désaturations en quarante-huit heures chez une personne suivie pour MPOC, "
                        + "avec essoufflement au repos déclaré au questionnaire du jour.",
                POUR_USAGER,
                List.of(observation()), List.of(piste()),
                niveau.exigeUneConduiteATenir() ? List.of(recommandation()) : List.of(),
                "Modèle claude-opus-5");
    }

    private static SyntheseClinique synthese() {
        return SyntheseClinique.produire(donneesGarnies(),
                redaction(NiveauDePreoccupation.A_EVALUER_SANS_DELAI),
                SyntheseClinique.Declencheur.QUESTIONNAIRE_REPONDU, MAINTENANT);
    }

    @Nested
    @DisplayName("Une observation sans appui")
    class Observations {

        @Test
        @DisplayName("est refusée : elle demanderait d'être crue plutôt que recoupée")
        void appuiObligatoire() {
            assertThatThrownBy(() -> new Observation("Poids", "le poids augmente", "  "))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("appui");
        }

        @Test
        @DisplayName("nomme toujours son sujet et son constat")
        void sujetEtConstatObligatoires() {
            assertThatThrownBy(() -> new Observation(null, "constat", "appui"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Observation("Poids", "", "appui"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("est conservée sans espaces parasites")
        void espacesRetires() {
            Observation observation = new Observation("  Poids  ", "  hausse  ", "  71,2 → 74,0 kg  ");
            assertThat(observation.sujet()).isEqualTo("Poids");
            assertThat(observation.constat()).isEqualTo("hausse");
            assertThat(observation.appui()).isEqualTo("71,2 → 74,0 kg");
        }
    }

    @Nested
    @DisplayName("Une piste clinique")
    class Pistes {

        @Test
        @DisplayName("sans élément à vérifier est refusée : c'est un diagnostic déguisé")
        void elementsAVerifierObligatoires() {
            assertThatThrownBy(() -> new PisteClinique("Insuffisance cardiaque", "raisonnement",
                    PisteClinique.Certitude.ELEVEE, List.of()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("diagnostic déguisé");
            assertThatThrownBy(() -> new PisteClinique("Insuffisance cardiaque", "raisonnement",
                    PisteClinique.Certitude.ELEVEE, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse un élément à vérifier vide, qui n'en serait un qu'en apparence")
        void elementVideRefuse() {
            assertThatThrownBy(() -> new PisteClinique("Piste", "raisonnement",
                    PisteClinique.Certitude.FAIBLE, java.util.Arrays.asList("auscultation", " ")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("expose son raisonnement, sans quoi elle ne peut être contestée")
        void raisonnementObligatoire() {
            assertThatThrownBy(() -> new PisteClinique("Piste", " ",
                    PisteClinique.Certitude.FAIBLE, List.of("à vérifier")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("raisonnement");
        }

        @Test
        @DisplayName("porte un intitulé et un degré de certitude déclaré en mots")
        void intituleEtCertitude() {
            assertThatThrownBy(() -> new PisteClinique(" ", "raisonnement",
                    PisteClinique.Certitude.FAIBLE, List.of("à vérifier")))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PisteClinique("Piste", "raisonnement", null,
                    List.of("à vérifier")))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(PisteClinique.Certitude.ELEVEE.libelle()).isEqualTo("Piste appuyée");
            assertThat(PisteClinique.Certitude.MODEREE.libelle()).isNotBlank();
            assertThat(PisteClinique.Certitude.FAIBLE.libelle()).isNotBlank();
        }

        @Test
        @DisplayName("ne peut pas voir sa liste d'éléments modifiée après coup")
        void listeImmuable() {
            List<String> elements = new java.util.ArrayList<>(List.of("auscultation"));
            PisteClinique piste = new PisteClinique("Piste", "raisonnement",
                    PisteClinique.Certitude.FAIBLE, elements);
            elements.clear();
            assertThat(piste.elementsAVerifier()).containsExactly("auscultation");
        }
    }

    @Nested
    @DisplayName("Une recommandation")
    class Recommandations {

        @Test
        @DisplayName("propose un délai strictement positif : « quand j'aurai le temps » n'en est pas un")
        void delaiPositif() {
            assertThatThrownBy(() -> new Recommandation("Joindre", Duration.ZERO, "motif"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Recommandation("Joindre", Duration.ofHours(-1), "motif"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Recommandation("Joindre", null, "motif"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("au-delà de trente jours ne relève plus d'une suite à donner")
        void delaiPlafonne() {
            assertThatThrownBy(() -> new Recommandation("Joindre", Duration.ofDays(31), "motif"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("trente jours");
            assertThatCode(() -> new Recommandation("Joindre", Duration.ofDays(30), "motif"))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("dit à quelle observation elle répond, et ce qu'il y a à faire")
        void libelleEtJustification() {
            assertThatThrownBy(() -> new Recommandation(" ", Duration.ofHours(4), "motif"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Recommandation("Joindre", Duration.ofHours(4), null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("exprime son délai en heures, jamais en zéro heure")
        void delaiEnHeures() {
            assertThat(recommandation().delaiEnHeures()).isEqualTo(4);
            assertThat(new Recommandation("Joindre", Duration.ofMinutes(20), "motif").delaiEnHeures())
                    .isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("Le degré de préoccupation")
    class Niveaux {

        @Test
        @DisplayName("n'exige une conduite à tenir qu'à partir de « à évaluer »")
        void conduiteATenir() {
            assertThat(NiveauDePreoccupation.RIEN_A_SIGNALER.exigeUneConduiteATenir()).isFalse();
            assertThat(NiveauDePreoccupation.A_SURVEILLER.exigeUneConduiteATenir()).isFalse();
            assertThat(NiveauDePreoccupation.A_EVALUER.exigeUneConduiteATenir()).isTrue();
            assertThat(NiveauDePreoccupation.A_EVALUER_SANS_DELAI.exigeUneConduiteATenir()).isTrue();
        }

        @Test
        @DisplayName("s'ordonne, et porte un libellé de conduite plutôt que de diagnostic")
        void ordreEtLibelles() {
            assertThat(NiveauDePreoccupation.A_EVALUER_SANS_DELAI
                    .estPlusPreoccupantQue(NiveauDePreoccupation.A_EVALUER)).isTrue();
            assertThat(NiveauDePreoccupation.A_SURVEILLER
                    .estPlusPreoccupantQue(NiveauDePreoccupation.A_EVALUER)).isFalse();
            assertThat(NiveauDePreoccupation.RIEN_A_SIGNALER.gravite()).isZero();
            for (NiveauDePreoccupation niveau : NiveauDePreoccupation.values()) {
                assertThat(niveau.libelle()).isNotBlank();
            }
        }
    }

    @Nested
    @DisplayName("La fenêtre soumise au rédacteur")
    class Donnees {

        @Test
        @DisplayName("ne porte aucun identifiant direct de la personne")
        void aucunIdentifiantDirect() {
            String expose = donneesGarnies().exposeSansIdentifiantDirect();
            assertThat(expose)
                    .doesNotContain(USAGER.toString())
                    .doesNotContain("11111111")
                    .doesNotContainIgnoringCase("assurance maladie")
                    .doesNotContainIgnoringCase("nom")
                    .contains("78 ans")
                    .contains("MPOC-STANDARD");
        }

        @Test
        @DisplayName("expose les mesures, les réponses, les alertes et l'adhésion")
        void exposeLesQuatreSources() {
            String expose = donneesGarnies().exposeSansIdentifiantDirect();
            assertThat(expose)
                    .contains("Saturation en oxygène")
                    .contains("HORS SEUIL")
                    .contains("Essoufflement au repos ?")
                    .contains("Saturation sous le plancher")
                    .contains("ADHÉSION");
        }

        @Test
        @DisplayName("dit explicitement « aucune » quand une source est vide, plutôt que de l'omettre")
        void sourcesVidesNommees() {
            DonneesAInterpreter partielles = new DonneesAInterpreter(USAGER, CAPITALE, null, DEBUT,
                    MAINTENANT, null, null, List.of(), List.of(),
                    List.of(new DonneesAInterpreter.AlerteObservee("VIGILANCE", "motif", MAINTENANT,
                            "OUVERTE")), null, null);
            String expose = partielles.exposeSansIdentifiantDirect();
            assertThat(expose)
                    .contains("aucune sur la période")
                    .contains("non précisé")
                    .doesNotContain("ADHÉSION");
        }

        @Test
        @DisplayName("expose le motif de la demande quand il y en a un, et l'omet sinon")
        void motifDeLaDemande() {
            DonneesAInterpreter garnies = donneesGarnies();
            assertThat(garnies.motifDeLaDemande()).isNull();
            assertThat(garnies.exposeSansIdentifiantDirect()).doesNotContain("Motif de la demande");

            DonneesAInterpreter avecMotif = new DonneesAInterpreter(USAGER, CAPITALE,
                    "MPOC-STANDARD", DEBUT, MAINTENANT, "  Tousse depuis trois jours.  ",
                    new DonneesAInterpreter.ProfilSommaire(78, "féminin"), garnies.mesures(),
                    garnies.reponses(), garnies.alertes(), garnies.adherence(), null);
            assertThat(avecMotif.motifDeLaDemande()).isEqualTo("Tousse depuis trois jours.");
            assertThat(avecMotif.exposeSansIdentifiantDirect())
                    .contains("Motif de la demande : Tousse depuis trois jours.");

            DonneesAInterpreter motifVide = new DonneesAInterpreter(USAGER, CAPITALE, "P", DEBUT,
                    MAINTENANT, "   ", null, garnies.mesures(), List.of(), List.of(), null, null);
            assertThat(motifVide.motifDeLaDemande()).isNull();
        }

        @Test
        @DisplayName("est déterministe : deux rendus des mêmes données sont identiques")
        void renduDeterministe() {
            assertThat(donneesGarnies().exposeSansIdentifiantDirect())
                    .isEqualTo(donneesGarnies().exposeSansIdentifiantDirect());
        }

        @Test
        @DisplayName("sait dire qu'il n'y a rien à interpréter")
        void interpretabilite() {
            assertThat(donneesGarnies().estInterpretable()).isTrue();
            assertThat(donneesGarnies().nombreDeSources()).isEqualTo(3);
            assertThat(donneesGarnies().dureeEnJours()).isEqualTo(14);
            assertThat(donneesVides().estInterpretable()).isFalse();
        }

        @Test
        @DisplayName("exige une période bornée et orientée")
        void periodeObligatoire() {
            assertThatThrownBy(() -> new DonneesAInterpreter(USAGER, CAPITALE, "P", MAINTENANT,
                    DEBUT, null, null, List.of(), List.of(), List.of(), null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DonneesAInterpreter(USAGER, CAPITALE, "P", null,
                    MAINTENANT, null, null, List.of(), List.of(), List.of(), null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("exige l'usager et l'établissement")
        void rattachementObligatoire() {
            assertThatThrownBy(() -> new DonneesAInterpreter(null, CAPITALE, "P", DEBUT, MAINTENANT,
                    null, null, List.of(), List.of(), List.of(), null, null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new DonneesAInterpreter(USAGER, null, "P", DEBUT, MAINTENANT,
                    null, null, List.of(), List.of(), List.of(), null, null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("refuse un âge hors de toute plage plausible, et supplée le sexe non déclaré")
        void profilSommaire() {
            assertThatThrownBy(() -> new DonneesAInterpreter.ProfilSommaire(-1, "féminin"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DonneesAInterpreter.ProfilSommaire(131, "féminin"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new DonneesAInterpreter.ProfilSommaire(78, " ").sexe()).isEqualTo("non précisé");
        }

        @Test
        @DisplayName("supporte des listes absentes sans exposer de collection modifiable")
        void listesNormalisees() {
            DonneesAInterpreter donnees = new DonneesAInterpreter(USAGER, CAPITALE, "P", DEBUT,
                    MAINTENANT, null, null, null, null, null, null, null);
            assertThat(donnees.mesures()).isEmpty();
            assertThat(donnees.reponses()).isEmpty();
            assertThat(donnees.alertes()).isEmpty();
            assertThat(new DonneesAInterpreter.ReponseObservee("C", "T", MAINTENANT, null).lignes())
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("Une synthèse produite")
    class Production {

        @Test
        @DisplayName("porte la fenêtre et le nombre de sources lus, non ce que le rédacteur déclare")
        void tracabiliteNonDeclarative() {
            SyntheseClinique synthese = synthese();
            assertThat(synthese.fenetreDebut()).isEqualTo(DEBUT);
            assertThat(synthese.fenetreFin()).isEqualTo(MAINTENANT);
            assertThat(synthese.sourcesLues()).isEqualTo(3);
            assertThat(synthese.usager()).isEqualTo(USAGER);
            assertThat(synthese.etablissement()).isEqualTo(CAPITALE);
            assertThat(synthese.signature()).isEqualTo("Modèle claude-opus-5");
        }

        @Test
        @DisplayName("est impossible sur un dossier vide : elle n'interpréterait pas, elle inventerait")
        void refusSurDossierVide() {
            assertThatThrownBy(() -> SyntheseClinique.produire(donneesVides(),
                    redaction(NiveauDePreoccupation.A_SURVEILLER),
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("rien à interpréter");
        }

        @Test
        @DisplayName("exige des données et une rédaction")
        void argumentsObligatoires() {
            assertThatThrownBy(() -> SyntheseClinique.produire(null,
                    redaction(NiveauDePreoccupation.A_SURVEILLER),
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> SyntheseClinique.produire(donneesGarnies(), null,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("refuse une préoccupation qui n'appuierait sur aucune observation")
        void preoccupationSansObservation() {
            SyntheseClinique.Redaction sansObservation = new SyntheseClinique.Redaction(
                    NiveauDePreoccupation.A_SURVEILLER, "résumé", POUR_USAGER, List.of(), List.of(), List.of(),
                    "règles locales");
            assertThatThrownBy(() -> SyntheseClinique.produire(donneesGarnies(), sansObservation,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sur quoi elle porte");
        }

        @Test
        @DisplayName("refuse « à évaluer » sans aucune suite proposée")
        void preoccupationSansConduite() {
            SyntheseClinique.Redaction sansSuite = new SyntheseClinique.Redaction(
                    NiveauDePreoccupation.A_EVALUER, "résumé", POUR_USAGER, List.of(observation()),
                    List.of(piste()), List.of(), "règles locales");
            assertThatThrownBy(() -> SyntheseClinique.produire(donneesGarnies(), sansSuite,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sans prise");
        }

        @Test
        @DisplayName("accepte « rien à signaler » sans observation ni suite")
        void rienASignaler() {
            SyntheseClinique.Redaction calme = new SyntheseClinique.Redaction(
                    NiveauDePreoccupation.RIEN_A_SIGNALER,
                    "Aucun élément notable sur les quatorze derniers jours.", POUR_USAGER, List.of(), List.of(),
                    List.of(), "règles locales v1");
            assertThatCode(() -> SyntheseClinique.produire(donneesGarnies(), calme,
                    SyntheseClinique.Declencheur.QUESTIONNAIRE_REPONDU, MAINTENANT))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("refuse une lecture qu'on ne saurait pas expliquer à la personne concernée")
        void exigeLeResumePourLUsager() {
            /*
             * L'espace de l'usagère affichait le résumé rédigé pour l'équipe — « hors seuil »,
             * « alerte du protocole », les valeurs et les bornes. Exiger les deux rédactions rend
             * ce défaut impossible plutôt que discret : on ne peut plus produire une lecture sans
             * avoir écrit ce qu'on en dirait à la personne qu'elle concerne.
             */
            SyntheseClinique.Redaction muette = new SyntheseClinique.Redaction(
                    NiveauDePreoccupation.A_SURVEILLER, "résumé pour l'équipe", null,
                    List.of(observation()), List.of(), List.of(), "règles locales");

            assertThatThrownBy(() -> SyntheseClinique.produire(donneesGarnies(), muette,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("mots de la personne concernée");
        }

        @Test
        @DisplayName("refuse un résumé pour l'usager vide de sens")
        void refuseUnResumePourLUsagerBlanc() {
            SyntheseClinique.Redaction blanche = new SyntheseClinique.Redaction(
                    NiveauDePreoccupation.A_SURVEILLER, "résumé pour l'équipe", "   ",
                    List.of(observation()), List.of(), List.of(), "règles locales");

            assertThatThrownBy(() -> SyntheseClinique.produire(donneesGarnies(), blanche,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse un résumé pour l'usager trop long pour être lu chez soi")
        void borneLeResumePourLUsager() {
            SyntheseClinique.Redaction bavarde = new SyntheseClinique.Redaction(
                    NiveauDePreoccupation.A_SURVEILLER, "résumé pour l'équipe",
                    "a".repeat(SyntheseClinique.LONGUEUR_MAXIMALE_DU_RESUME_USAGER + 1),
                    List.of(observation()), List.of(), List.of(), "règles locales");

            assertThatThrownBy(() -> SyntheseClinique.produire(donneesGarnies(), bavarde,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("cesse d'être lu");
        }

        @Test
        @DisplayName("le résumé pour l'usager est débarrassé de ses espaces de bord")
        void netToieLeResumePourLUsager() {
            SyntheseClinique produite = SyntheseClinique.produire(donneesGarnies(),
                    new SyntheseClinique.Redaction(NiveauDePreoccupation.RIEN_A_SIGNALER,
                            "résumé pour l'équipe", "  Tout va bien.  ", List.of(), List.of(),
                            List.of(), "règles locales"),
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT);

            assertThat(produite.resumePourLUsager()).isEqualTo("Tout va bien.");
        }

        @Test
        @DisplayName("refuse un résumé absent, ou trop long pour être lu")
        void resumeBorne() {
            assertThatThrownBy(() -> synthese().statuer(null))
                    .isInstanceOf(NullPointerException.class);
            SyntheseClinique.Redaction tropLong = new SyntheseClinique.Redaction(
                    NiveauDePreoccupation.A_SURVEILLER,
                    "a".repeat(SyntheseClinique.LONGUEUR_MAXIMALE_DU_RESUME + 1),
                    POUR_USAGER, List.of(observation()), List.of(), List.of(), "règles locales");
            assertThatThrownBy(() -> SyntheseClinique.produire(donneesGarnies(), tropLong,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("parcouru");
            SyntheseClinique.Redaction vide = new SyntheseClinique.Redaction(
                    NiveauDePreoccupation.A_SURVEILLER, " ", POUR_USAGER, List.of(observation()), List.of(),
                    List.of(), "règles locales");
            assertThatThrownBy(() -> SyntheseClinique.produire(donneesGarnies(), vide,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une lecture non signée : elle ne pourrait pas être pondérée")
        void signatureObligatoire() {
            SyntheseClinique.Redaction anonyme = new SyntheseClinique.Redaction(
                    NiveauDePreoccupation.A_SURVEILLER, "résumé", POUR_USAGER, List.of(observation()),
                    List.of(), List.of(), " ");
            assertThatThrownBy(() -> SyntheseClinique.produire(donneesGarnies(), anonyme,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("rédacteur");
        }

        @Test
        @DisplayName("refuse d'exister sans identifiant, sans rattachement, sans date ni déclencheur")
        void invariantsDeConstruction() {
            assertThatThrownBy(() -> new SyntheseClinique(null, USAGER, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, DEBUT, MAINTENANT, 1,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "r", POUR_USAGER, List.of(), List.of(), List.of(),
                    "s", null)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new SyntheseClinique(java.util.UUID.randomUUID(), null, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, DEBUT, MAINTENANT, 1,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "r", POUR_USAGER, List.of(), List.of(), List.of(),
                    "s", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SyntheseClinique(java.util.UUID.randomUUID(), USAGER, CAPITALE,
                    null, MAINTENANT, DEBUT, MAINTENANT, 1,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "r", POUR_USAGER, List.of(), List.of(), List.of(),
                    "s", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SyntheseClinique(java.util.UUID.randomUUID(), USAGER, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, null, DEBUT, MAINTENANT, 1,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "r", POUR_USAGER, List.of(), List.of(), List.of(),
                    "s", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SyntheseClinique(java.util.UUID.randomUUID(), USAGER, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, MAINTENANT, DEBUT, 1,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "r", POUR_USAGER, List.of(), List.of(), List.of(),
                    "s", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SyntheseClinique(java.util.UUID.randomUUID(), USAGER, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, DEBUT, MAINTENANT, 0,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "r", POUR_USAGER, List.of(), List.of(), List.of(),
                    "s", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SyntheseClinique(java.util.UUID.randomUUID(), USAGER, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, DEBUT, MAINTENANT, 1,
                    null, "r", POUR_USAGER, List.of(), List.of(), List.of(), "s", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("nomme lisiblement ce qui l'a demandée")
        void declencheurs() {
            for (SyntheseClinique.Declencheur declencheur : SyntheseClinique.Declencheur.values()) {
                assertThat(declencheur.libelle()).isNotBlank();
            }
        }
    }

    @Nested
    @DisplayName("Une synthèse n'a d'effet qu'après revue")
    class Revue {

        @Test
        @DisplayName("n'est pas opposable tant qu'aucune personne soignante ne l'a lue")
        void nonOpposableAvantRevue() {
            SyntheseClinique synthese = synthese();
            assertThat(synthese.estStatuee()).isFalse();
            assertThat(synthese.estOpposable()).isFalse();
            assertThat(synthese.revueEventuelle()).isEmpty();
            assertThat(synthese.etatLisible()).isEqualTo("En attente de revue");
        }

        @Test
        @DisplayName("le devient une fois validée ou corrigée, jamais une fois écartée")
        void opposabiliteSelonLeStatut() {
            Instant plusTard = MAINTENANT.plus(Duration.ofMinutes(20));
            assertThat(synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.VALIDEE, null, plusTard)).estOpposable()).isTrue();
            assertThat(synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.CORRIGEE, "la désaturation suit un effort",
                    plusTard)).estOpposable()).isTrue();
            assertThat(synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.ECARTEE, "capteur mal positionné",
                    plusTard)).estOpposable()).isFalse();
        }

        @Test
        @DisplayName("affiche qui l'a statuée, et comment")
        void etatLisible() {
            Instant plusTard = MAINTENANT.plus(Duration.ofMinutes(20));
            assertThat(synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.VALIDEE, null, plusTard)).etatLisible())
                    .isEqualTo("Validée par inf.tremblay");
            assertThat(synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.CORRIGEE, "motif", plusTard)).etatLisible())
                    .isEqualTo("Corrigée par inf.tremblay");
            assertThat(synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.ECARTEE, "motif", plusTard)).etatLisible())
                    .isEqualTo("Écartée par inf.tremblay");
        }

        @Test
        @DisplayName("ne se restatue pas : relire produit une nouvelle lecture")
        void statuerDeuxFoisRefuse() {
            SyntheseClinique statuee = synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.VALIDEE, null, MAINTENANT));
            assertThatThrownBy(() -> statuee.statuer(new RevueProfessionnelle("dr.gagnon",
                    RevueProfessionnelle.Statut.ECARTEE, "motif", MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà été statuée");
        }

        @Test
        @DisplayName("refuse une revue antérieure à la synthèse qu'elle statue")
        void revueAnterieureRefusee() {
            SyntheseClinique synthese = synthese();
            RevueProfessionnelle avant = new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.VALIDEE, null, MAINTENANT.minusSeconds(1));
            assertThatThrownBy(() -> synthese.statuer(avant))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("corriger ou écarter sans motif est refusé")
        void motifExigePourCorrigerEtEcarter() {
            assertThatThrownBy(() -> new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.CORRIGEE, " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("pourquoi");
            assertThatThrownBy(() -> new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.ECARTEE, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new RevueProfessionnelle("inf.tremblay", RevueProfessionnelle.Statut.VALIDEE,
                    " ", MAINTENANT).commentaire()).isNull();
        }

        @Test
        @DisplayName("est toujours signée et datée")
        void signatureEtDate() {
            assertThatThrownBy(() -> new RevueProfessionnelle(" ",
                    RevueProfessionnelle.Statut.VALIDEE, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RevueProfessionnelle("inf.tremblay", null, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.VALIDEE, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Ce que l'usager voit de sa propre synthèse")
    class ExtraitUsager {

        @Test
        @DisplayName("rien tant qu'aucun soignant ne l'a relue")
        void rienAvantLaRevue() {
            assertThat(synthese().extraitPourLUsager()).isEmpty();
        }

        @Test
        @DisplayName("rien non plus si elle a été écartée")
        void rienSiEcartee() {
            SyntheseClinique ecartee = synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.ECARTEE, "capteur mal positionné", MAINTENANT));
            assertThat(ecartee.extraitPourLUsager()).isEmpty();
        }

        @Test
        @DisplayName("le résumé, les observations et les suites — jamais les pistes cliniques")
        void extraitSansPistes() {
            SyntheseClinique validee = synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.CORRIGEE, "à revoir au prochain appel", MAINTENANT));
            SyntheseClinique.ExtraitPourUsager extrait = validee.extraitPourLUsager().orElseThrow();
            /*
             * Le résumé rendu est celui écrit pour elle, jamais celui écrit pour l'équipe — et les
             * observations n'y figurent pas du tout : elles citent les valeurs et le seuil
             * appliqué, ce que son espace est précisément fait pour ne pas afficher.
             */
            assertThat(extrait.resume()).isEqualTo(validee.resumePourLUsager());
            assertThat(extrait.resume()).isNotEqualTo(validee.resume());
            assertThat(extrait.recommandations()).isEqualTo(validee.recommandations());
            assertThat(extrait.reluPar()).isEqualTo("inf.tremblay");
            assertThat(extrait.commentaireDuRelecteur()).isEqualTo("à revoir au prochain appel");
            assertThat(extrait.identifiant()).isEqualTo(validee.identifiant());
            assertThat(extrait.redigeeA()).isEqualTo(validee.redigeeA());
            assertThat(extrait.niveau()).isEqualTo(validee.niveau());
        }
    }

    @Nested
    @DisplayName("La péremption")
    class Peremption {

        @Test
        @DisplayName("laisse la lecture actuelle pendant sa durée de pertinence")
        void actuelleDansLaFenetre() {
            SyntheseClinique synthese = synthese();
            assertThat(synthese.estPerimee(MAINTENANT)).isFalse();
            assertThat(synthese.estPerimee(MAINTENANT.plus(SyntheseClinique.DUREE_DE_PERTINENCE)))
                    .isFalse();
        }

        @Test
        @DisplayName("cesse de la donner pour actuelle au-delà : d'autres données ont pu survenir")
        void perimeeApres() {
            assertThat(synthese().estPerimee(
                    MAINTENANT.plus(SyntheseClinique.DUREE_DE_PERTINENCE).plusSeconds(1))).isTrue();
        }
    }

    @Nested
    @DisplayName("Retenir une suite proposée")
    class RetenirUneSuite {

        @Test
        @DisplayName("est impossible tant que personne n'a relu : un rédacteur n'assigne pas de travail")
        void impossibleAvantRevue() {
            assertThatThrownBy(() -> synthese().recommandationARetenir(0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("pas été validée");
        }

        @Test
        @DisplayName("est impossible sur une lecture écartée")
        void impossibleSiEcartee() {
            SyntheseClinique ecartee = synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.ECARTEE, "capteur mal positionné", MAINTENANT));
            assertThatThrownBy(() -> ecartee.recommandationARetenir(0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("rend la suite du rang demandé, et refuse les rangs qui n'existent pas")
        void rangs() {
            SyntheseClinique validee = synthese().statuer(new RevueProfessionnelle("inf.tremblay",
                    RevueProfessionnelle.Statut.VALIDEE, null, MAINTENANT));

            assertThat(validee.recommandationARetenir(0)).isEqualTo(recommandation());
            assertThatThrownBy(() -> validee.recommandationARetenir(-1))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("rang");
            assertThatThrownBy(() -> validee.recommandationARetenir(9))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Le consentement à l'aide automatisée")
    class ConsentementALAide {

        @Test
        @DisplayName("est refusé par défaut : le silence n'est pas un consentement")
        void refusParDefaut() {
            ConsentementALAideAutomatisee aucune =
                    ConsentementALAideAutomatisee.aucuneDecision(USAGER, CAPITALE);

            assertThat(aucune.accorde()).isFalse();
            assertThat(aucune.autoriseLeRedacteurDistant()).isFalse();
            assertThat(aucune.autorise(false)).isFalse();
            assertThat(aucune.autorise(true)).isFalse();
            assertThat(aucune.noteEventuelle()).isEmpty();
            assertThat(aucune.recueilliPar()).isEqualTo("aucune décision consignée");
        }

        @Test
        @DisplayName("distingue la relecture locale de la sortie des données hors du parc")
        void deuxRisquesDistincts() {
            ConsentementALAideAutomatisee localSeulement = new ConsentementALAideAutomatisee(USAGER,
                    CAPITALE, true, false, MAINTENANT, "inf.tremblay",
                    "Accepte la relecture, refuse la sortie des données.");

            assertThat(localSeulement.autorise(false)).isTrue();
            assertThat(localSeulement.autorise(true)).isFalse();
            assertThat(localSeulement.noteEventuelle())
                    .contains("Accepte la relecture, refuse la sortie des données.");

            ConsentementALAideAutomatisee complet = new ConsentementALAideAutomatisee(USAGER,
                    CAPITALE, true, true, MAINTENANT, "inf.tremblay", "  ");
            assertThat(complet.autorise(true)).isTrue();
            assertThat(complet.note()).isNull();
        }

        @Test
        @DisplayName("refuse de se contredire, et exige d'être daté et imputable")
        void invariants() {
            assertThatThrownBy(() -> new ConsentementALAideAutomatisee(USAGER, CAPITALE, false, true,
                    MAINTENANT, "inf.tremblay", null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("se contredisent");
            assertThatThrownBy(() -> new ConsentementALAideAutomatisee(USAGER, CAPITALE, true, true,
                    null, "inf.tremblay", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ConsentementALAideAutomatisee(USAGER, CAPITALE, true, true,
                    MAINTENANT, " ", null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("imputable");
            assertThatThrownBy(() -> new ConsentementALAideAutomatisee(null, CAPITALE, true, true,
                    MAINTENANT, "inf.tremblay", null)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new ConsentementALAideAutomatisee(USAGER, null, true, true,
                    MAINTENANT, "inf.tremblay", null)).isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("L'indisponibilité du rédacteur")
    class Indisponibilite {

        @Test
        @DisplayName("se distingue d'une demande fautive")
        void exceptionDistincte() {
            InterpretationIndisponible sansCause =
                    new InterpretationIndisponible("service momentanément indisponible");
            assertThat(sansCause).hasMessage("service momentanément indisponible");
            assertThat(sansCause).isNotInstanceOf(RegleMetierViolee.class);

            Exception cause = new IllegalStateException("délai dépassé");
            InterpretationIndisponible avecCause =
                    new InterpretationIndisponible("appel impossible", cause);
            assertThat(avecCause).hasCause(cause);
        }
    }
}
