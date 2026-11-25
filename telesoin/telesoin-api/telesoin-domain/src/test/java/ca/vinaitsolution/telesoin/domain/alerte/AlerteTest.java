package ca.vinaitsolution.telesoin.domain.alerte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Alerte clinique")
class AlerteTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement ETABLISSEMENT = IdentifiantEtablissement.capitaleNationale();
    private static final Instant GENERATION = Instant.parse("2027-11-15T08:12:00Z");
    private static final Seuil SEUIL_AU_MOMENT = Seuil.auMoins(92);

    private Alerte alerteSaturation() {
        SignalementAlerte signalement = new SignalementAlerte(USAGER, ETABLISSEMENT, "SPO2-BAS",
                "Saturation à 88 %, hors des bornes ≥ 92", NiveauAlerte.URGENTE,
                Parametre.SATURATION_OXYGENE, new BigDecimal("88"), SEUIL_AU_MOMENT, 3,
                UUID.randomUUID(), null);
        return Alerte.generer(signalement, GENERATION);
    }

    @Nested
    @DisplayName("Intégrité de l'historique — réponse à la question 15 de l'avis")
    class IntegriteHistorique {

        @Test
        @DisplayName("recopie le seuil en vigueur au moment de la génération, et non une référence")
        void recopieLeSeuil() {
            Alerte alerte = alerteSaturation();

            assertThat(alerte.seuilApplique()).contains(SEUIL_AU_MOMENT);
            assertThat(alerte.numeroVersionSeuils()).isEqualTo(3);
        }

        @Test
        @DisplayName("le seuil recopié est un objet valeur immuable, insensible aux ajustements ultérieurs")
        void leSeuilRecopieEstImmuable() {
            Alerte alerte = alerteSaturation();

            // Le pilote clinique assouplit ensuite les seuils de l'usager : l'alerte déjà générée
            // continue de porter la borne qui s'appliquait au moment où elle a été produite.
            Seuil seuilAssoupliPlusTard = Seuil.auMoins(88);

            assertThat(alerte.seuilApplique()).contains(SEUIL_AU_MOMENT);
            assertThat(alerte.seuilApplique().orElseThrow()).isNotEqualTo(seuilAssoupliPlusTard);
            assertThat(alerte.seuilApplique().orElseThrow().description()).isEqualTo("≥ 92");
        }

        @Test
        @DisplayName("conserve chaque transition sans jamais en supprimer")
        void conserveChaqueTransition() {
            Alerte alerte = alerteSaturation();
            alerte.consulter("inf.tremblay", GENERATION.plus(Duration.ofMinutes(4)));
            alerte.prendreEnCharge("inf.tremblay", GENERATION.plus(Duration.ofMinutes(9)));
            alerte.fermer(MotifsDEssai.SUIVI_TELEPHONIQUE, "Usager rejoint, état stable",
                    "inf.tremblay", GENERATION.plus(Duration.ofMinutes(35)));

            assertThat(alerte.transitions()).hasSize(4);
            assertThat(alerte.transitions())
                    .extracting(TransitionAlerte::etat)
                    .containsExactly(EtatAlerte.GENEREE, EtatAlerte.CONSULTEE,
                            EtatAlerte.PRISE_EN_CHARGE, EtatAlerte.FERMEE);
        }

        @Test
        @DisplayName("la liste des transitions n'est pas modifiable de l'extérieur")
        void listeNonModifiable() {
            Alerte alerte = alerteSaturation();

            assertThatThrownBy(() -> alerte.transitions().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("Cycle de vie")
    class CycleDeVie {

        @Test
        @DisplayName("calcule les délais exigés par la section 17.1")
        void calculeLesDelais() {
            Alerte alerte = alerteSaturation();
            alerte.consulter("inf.tremblay", GENERATION.plus(Duration.ofMinutes(4)));
            alerte.prendreEnCharge("inf.tremblay", GENERATION.plus(Duration.ofMinutes(9)));
            alerte.fermer(MotifsDEssai.AUCUNE_ACTION_REQUISE, null, "inf.tremblay",
                    GENERATION.plus(Duration.ofMinutes(35)));

            assertThat(alerte.delaiAvantConsultation()).contains(Duration.ofMinutes(4));
            assertThat(alerte.delaiAvantPriseEnCharge()).contains(Duration.ofMinutes(9));
            assertThat(alerte.delaiAvantFermeture()).contains(Duration.ofMinutes(35));
        }

        @Test
        @DisplayName("refuse une transition interdite")
        void refuseUneTransitionInterdite() {
            Alerte alerte = alerteSaturation();
            alerte.fermer(MotifsDEssai.AUCUNE_ACTION_REQUISE, null, "inf.tremblay",
                    GENERATION.plus(Duration.ofMinutes(10)));

            assertThatThrownBy(() -> alerte.prendreEnCharge("inf.roy", GENERATION.plus(Duration.ofMinutes(20))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("interdite");
        }

        @Test
        @DisplayName("exige une disposition documentée à la fermeture")
        void exigeUneDisposition() {
            Alerte alerte = alerteSaturation();

            assertThatThrownBy(() -> alerte.fermer(null, "note", "inf.roy", GENERATION))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("disposition");
        }

        @Test
        @DisplayName("exige un intervenant identifié — la traçabilité l'impose")
        void exigeUnIntervenantIdentifie() {
            Alerte alerte = alerteSaturation();

            assertThatThrownBy(() -> alerte.prendreEnCharge("  ", GENERATION))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("identifié");
        }

        @Test
        @DisplayName("n'enregistre la consultation qu'une seule fois")
        void consultationUneSeuleFois() {
            Alerte alerte = alerteSaturation();
            alerte.consulter("inf.tremblay", GENERATION.plus(Duration.ofMinutes(4)));
            alerte.consulter("inf.roy", GENERATION.plus(Duration.ofMinutes(6)));

            assertThat(alerte.transitions()).hasSize(2);
            assertThat(alerte.delaiAvantConsultation()).contains(Duration.ofMinutes(4));
        }
    }

    @Nested
    @DisplayName("Escalade et faux positifs")
    class EscaladeEtFauxPositifs {

        @Test
        @DisplayName("exige une escalade lorsque le délai de prise en charge du niveau est dépassé")
        void exigeUneEscalade() {
            Alerte alerte = alerteSaturation(); // niveau URGENTE : 4 heures

            assertThat(alerte.exigeEscalade(GENERATION.plus(Duration.ofHours(3)))).isFalse();
            assertThat(alerte.exigeEscalade(GENERATION.plus(Duration.ofHours(5)))).isTrue();
        }

        @Test
        @DisplayName("le délai que fixe l'établissement remplace le délai livré du niveau (ADR-0108)")
        void delaiDeLEtablissement() {
            Alerte alerte = alerteSaturation(); // niveau URGENTE : 4 heures livrées

            assertThat(alerte.exigeEscalade(GENERATION.plus(Duration.ofHours(3)), Duration.ofHours(2))).isTrue();
            assertThat(alerte.exigeEscalade(GENERATION.plus(Duration.ofHours(5)), Duration.ofHours(6))).isFalse();
            assertThat(alerte.exigeEscalade(GENERATION.plus(Duration.ofMinutes(120)), Duration.ofHours(2))).isFalse();
        }

        @Test
        @DisplayName("n'exige plus d'escalade une fois prise en charge")
        void plusDEscaladeApresPriseEnCharge() {
            Alerte alerte = alerteSaturation();
            alerte.prendreEnCharge("inf.tremblay", GENERATION.plus(Duration.ofMinutes(30)));

            assertThat(alerte.exigeEscalade(GENERATION.plus(Duration.ofHours(9)))).isFalse();
        }

        @Test
        @DisplayName("marque le faux positif de façon exploitable par l'évaluation")
        void marqueLeFauxPositif() {
            Alerte alerte = alerteSaturation();
            alerte.prendreEnCharge("inf.tremblay", GENERATION.plus(Duration.ofMinutes(5)));
            alerte.fermer(MotifsDEssai.FAUX_POSITIF, "Capteur mal positionné", "inf.tremblay",
                    GENERATION.plus(Duration.ofMinutes(12)));

            assertThat(alerte.estFauxPositif()).isTrue();
            assertThat(alerte.disposition()).contains(MotifsDEssai.FAUX_POSITIF.id());
        }

        @Test
        @DisplayName("un autre motif n'est pas un faux positif, et une alerte ouverte non plus")
        void unAutreMotifNEstPasUnFauxPositif() {
            Alerte alerte = alerteSaturation();
            assertThat(alerte.estFauxPositif()).as("ouverte : rien n'est encore documenté").isFalse();

            alerte.fermer(MotifsDEssai.SUIVI_TELEPHONIQUE, null, "inf.tremblay",
                    GENERATION.plus(Duration.ofMinutes(12)));

            assertThat(alerte.estFauxPositif()).isFalse();
        }

        @Test
        @DisplayName("un motif créé par l'établissement décide par son attribut, jamais par son code")
        void unMotifCreeDecideParSonAttribut() {
            Alerte capteur = alerteSaturation();
            capteur.fermer(MotifsDEssai.nouveau("CAPTEUR_MAL_PLACE",
                            java.util.Map.of(Alerte.EST_UN_FAUX_POSITIF, "true")), null, "inf.tremblay",
                    GENERATION.plus(Duration.ofMinutes(12)));
            Alerte nommeFauxPositif = alerteSaturation();
            nommeFauxPositif.fermer(MotifsDEssai.nouveau("FAUX_POSITIF_BIS", java.util.Map.of()), null,
                    "inf.tremblay", GENERATION.plus(Duration.ofMinutes(12)));

            assertThat(capteur.estFauxPositif()).as("l'attribut vrai suffit, quel que soit le code").isTrue();
            assertThat(nommeFauxPositif.estFauxPositif())
                    .as("sans l'attribut, un motif ne compte pas comme faux positif — même nommé ainsi")
                    .isFalse();
        }

        @Test
        @DisplayName("le faux positif relu est celui décidé à la fermeture, non rejugé")
        void leFauxPositifReluNEstPasRejuge() {
            Alerte modele = alerteSaturation();

            Alerte relue = Alerte.reconstituer(UUID.randomUUID(), modele.signalement(), GENERATION,
                    new EtatPersisteAlerte(EtatAlerte.FERMEE, "inf.tremblay", MotifsDEssai.SUIVI_TELEPHONIQUE.id(),
                            true, null, null, GENERATION.plusSeconds(600), List.of()));

            assertThat(relue.estFauxPositif()).isTrue();
            assertThat(relue.disposition()).contains(MotifsDEssai.SUIVI_TELEPHONIQUE.id());
        }
    }

    @Nested
    @DisplayName("Ce que l'alerte restitue et ce qu'elle refuse")
    class RestitutionEtRefus {

        @Test
        @DisplayName("elle expose exactement le signalement qui l'a produite")
        void exposeSonSignalement() {
            /*
             * Ces accès nourrissent la file de travail des intervenantes et la reddition de
             * comptes. Une inversion entre usager et établissement, ou un motif vidé, ne se verrait
             * ni à la compilation ni à l'écran — l'alerte s'afficherait, simplement rattachée à la
             * mauvaise personne.
             */
            Alerte alerte = alerteSaturation();

            assertThat(alerte.identifiant()).isNotNull();
            assertThat(alerte.usager()).isEqualTo(USAGER);
            assertThat(alerte.etablissement()).isEqualTo(ETABLISSEMENT);
            assertThat(alerte.codeRegle()).isEqualTo("SPO2-BAS");
            assertThat(alerte.motif()).isEqualTo("Saturation à 88 %, hors des bornes ≥ 92");
            assertThat(alerte.parametre()).isEqualTo(Parametre.SATURATION_OXYGENE);
            assertThat(alerte.valeurDeclenchante()).isEqualByComparingTo(new BigDecimal("88"));
            assertThat(alerte.niveau()).isEqualTo(NiveauAlerte.URGENTE);
            assertThat(alerte.genereeA()).isEqualTo(GENERATION);
            assertThat(alerte.etat()).isEqualTo(EtatAlerte.GENEREE);
            assertThat(alerte.signalement().codeRegle()).isEqualTo("SPO2-BAS");
            assertThat(alerte.mesureDeclenchante()).isPresent();
            assertThat(alerte.equipeResponsable()).isEmpty();
            assertThat(alerte.intervenantResponsable()).isEmpty();
            assertThat(alerte.estFauxPositif())
                    .as("une alerte encore ouverte n'a aucune disposition, donc rien à qualifier")
                    .isFalse();
        }

        @Test
        @DisplayName("une alerte fermée autrement qu'en faux positif ne l'est pas")
        void fermeeSansEtreUnFauxPositif() {
            Alerte alerte = alerteSaturation();
            alerte.prendreEnCharge("inf.tremblay", GENERATION.plusSeconds(60));
            alerte.fermer(MotifsDEssai.INTERVENTION_A_DOMICILE, "Visite planifiée", "inf.tremblay",
                    GENERATION.plusSeconds(600));

            assertThat(alerte.estFauxPositif()).isFalse();
        }

        @Test
        @DisplayName("l'escalade et la fermeture inscrivent leur transition dans l'histoire")
        void chaqueGesteLaisseUneTrace() {
            Alerte escaladee = alerteSaturation();
            int avant = escaladee.transitions().size();

            escaladee.escalader("systeme", "Délai de prise en charge dépassé",
                    GENERATION.plus(Duration.ofHours(5)));

            assertThat(escaladee.transitions()).hasSize(avant + 1);
            assertThat(escaladee.etat()).isEqualTo(EtatAlerte.ESCALADEE);
            assertThat(escaladee.transitions().getLast().note())
                    .isEqualTo("Délai de prise en charge dépassé");

            Alerte fermee = alerteSaturation();
            fermee.prendreEnCharge("inf.tremblay", GENERATION.plusSeconds(60));
            int avantFermeture = fermee.transitions().size();
            fermee.fermer(MotifsDEssai.INTERVENTION_A_DOMICILE, "Visite planifiée", "inf.tremblay",
                    GENERATION.plusSeconds(600));

            assertThat(fermee.transitions()).hasSize(avantFermeture + 1);
            assertThat(fermee.transitions().getLast().note()).isEqualTo("Visite planifiée");
        }

        @Test
        @DisplayName("une escalade n'est plus exigée une fois l'alerte escaladée ou fermée")
        void plusDEscaladeApresEscaladeOuFermeture() {
            Alerte escaladee = alerteSaturation();
            escaladee.escalader("systeme", "Délai dépassé", GENERATION.plus(Duration.ofHours(5)));

            assertThat(escaladee.exigeEscalade(GENERATION.plus(Duration.ofHours(20))))
                    .as("escalader deux fois pour le même retard doublerait les rappels")
                    .isFalse();

            Alerte fermee = alerteSaturation();
            fermee.prendreEnCharge("inf.tremblay", GENERATION.plusSeconds(60));
            fermee.fermer(MotifsDEssai.INTERVENTION_A_DOMICILE, "Visite", "inf.tremblay",
                    GENERATION.plusSeconds(600));

            assertThat(fermee.exigeEscalade(GENERATION.plus(Duration.ofHours(20)))).isFalse();
        }

        @Test
        @DisplayName("le délai d'escalade se dépasse strictement, pas à la minute pile")
        void leDelaiSeDepasseStrictement() {
            /*
             * Le délai de la section 17.1 est un maximum accordé, pas un instant d'expiration :
             * une prise en charge à la quatrième heure pile respecte l'engagement. Escalader à
             * cette minute enverrait un rappel à une intervenante parfaitement à l'heure.
             */
            Alerte alerte = alerteSaturation(); // niveau URGENTE : 240 minutes

            assertThat(alerte.exigeEscalade(GENERATION.plus(Duration.ofMinutes(240)))).isFalse();
            assertThat(alerte.exigeEscalade(GENERATION.plus(Duration.ofMinutes(241)))).isTrue();
        }
    }

    @Nested
    @DisplayName("Réattribution")
    class Reattribution {

        @Test
        @DisplayName("elle change l'équipe et l'inscrit dans l'histoire, sans changer d'état")
        void reattribuer() {
            Alerte alerte = alerteSaturation();
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            int avant = alerte.transitions().size();

            alerte.reattribuer(equipe, "coord.gagnon", GENERATION.plusSeconds(300));

            assertThat(alerte.equipeResponsable()).contains(equipe);
            assertThat(alerte.etat())
                    .as("changer d'équipe ne fait pas avancer le traitement clinique")
                    .isEqualTo(EtatAlerte.GENEREE);
            assertThat(alerte.transitions()).hasSize(avant + 1);
            assertThat(alerte.transitions().getLast().note()).contains("Réattribution");
        }

        @Test
        @DisplayName("une alerte fermée ne se réattribue plus")
        void refuseDeReattribuerUneAlerteFermee() {
            Alerte alerte = alerteSaturation();
            alerte.prendreEnCharge("inf.tremblay", GENERATION.plusSeconds(60));
            alerte.fermer(MotifsDEssai.INTERVENTION_A_DOMICILE, "Visite", "inf.tremblay",
                    GENERATION.plusSeconds(600));
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());

            assertThatThrownBy(() -> alerte.reattribuer(equipe, "coord.gagnon",
                    GENERATION.plusSeconds(900)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("fermée");
        }
    }

    @Nested
    @DisplayName("Reconstitution depuis la persistance")
    class Reconstitution {

        @Test
        @DisplayName("l'histoire enregistrée remplace celle de la construction")
        void lHistoireEnregistreeRemplace() {
            /*
             * Reconstituer doit restituer l'histoire telle qu'elle a été consignée. Si la
             * transition de génération créée par le constructeur survivait, chaque rechargement
             * ajouterait une ligne à l'historique d'une alerte que personne n'a touchée.
             */
            Alerte modele = alerteSaturation();
            UUID identifiant = UUID.randomUUID();
            List<TransitionAlerte> histoire = List.of(
                    new TransitionAlerte(EtatAlerte.GENEREE, GENERATION, "systeme", null),
                    new TransitionAlerte(EtatAlerte.CONSULTEE, GENERATION.plusSeconds(120),
                            "inf.tremblay", null));

            Alerte rechargee = Alerte.reconstituer(identifiant, modele.signalement(), GENERATION,
                    new EtatPersisteAlerte(EtatAlerte.CONSULTEE, "inf.tremblay", null, false,
                            GENERATION.plusSeconds(120), null, null, histoire));

            assertThat(rechargee.identifiant()).isEqualTo(identifiant);
            assertThat(rechargee.etat()).isEqualTo(EtatAlerte.CONSULTEE);
            assertThat(rechargee.intervenantResponsable()).contains("inf.tremblay");
            assertThat(rechargee.transitions())
                    .as("exactement l'histoire consignée, ni plus ni moins")
                    .hasSize(2)
                    .extracting(TransitionAlerte::etat)
                    .containsExactly(EtatAlerte.GENEREE, EtatAlerte.CONSULTEE);
        }

        @Test
        @DisplayName("sans histoire enregistrée, celle de la construction est conservée")
        void sansHistoireEnregistree() {
            Alerte modele = alerteSaturation();

            Alerte rechargee = Alerte.reconstituer(UUID.randomUUID(), modele.signalement(),
                    GENERATION, new EtatPersisteAlerte(EtatAlerte.GENEREE, null, null, false, null, null,
                            null, List.of()));

            assertThat(rechargee.transitions())
                    .as("une alerte sans transition serait une alerte sans origine")
                    .isNotEmpty();
        }
    }
}
