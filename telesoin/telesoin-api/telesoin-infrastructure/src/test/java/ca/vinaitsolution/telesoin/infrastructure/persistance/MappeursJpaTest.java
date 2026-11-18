package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Traduction entre les agrégats du domaine et les entités de persistance, éprouvée par aller-retour.
 *
 * <p>C'est ici que se produisent les pertes silencieuses : un champ oublié dans un mappeur ne casse
 * aucun test fonctionnel, ne lève aucune erreur, et n'apparaît qu'au moment de l'analyse — un an
 * plus tard. Chaque test ci-dessous convertit un agrégat vers la persistance puis le reconstitue, et
 * vérifie que rien n'a disparu en chemin.
 */
@DisplayName("Mappage entre domaine et persistance")
class MappeursJpaTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    /** Valeur « PROCHE_AIDANT » du référentiel « type-de-beneficiaire » : le consentement n'en garde que l'identifiant. */
    private static final IdentifiantValeur PROCHE_AIDANT = new IdentifiantValeur(new UUID(0x4A, 1));

    @Nested
    @DisplayName("Mesure")
    class MesureAllerRetour {

        @Test
        @DisplayName("conserve les deux horodatages, l'appareil et le mode de collecte")
        void conserveTout() {
            Mesure origine = Mesure.automatique(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("94.500"), MAINTENANT.minus(Duration.ofDays(2)), MAINTENANT, "OXY-42");

            Mesure relue = MappeursJpa.versDomaine(MappeursJpa.versJpa(origine));

            assertThat(relue.identifiant()).isEqualTo(origine.identifiant());
            assertThat(relue.usager()).isEqualTo(USAGER);
            assertThat(relue.etablissement()).isEqualTo(CAPITALE);
            assertThat(relue.parametre()).isEqualTo(Parametre.SATURATION_OXYGENE);
            assertThat(relue.valeur()).isEqualByComparingTo("94.5");
            assertThat(relue.priseA()).isEqualTo(origine.priseA());
            assertThat(relue.recueA()).isEqualTo(origine.recueA());
            assertThat(relue.appareil()).contains("OXY-42");
            assertThat(relue.modeCollecte()).isEqualTo(ModeCollecte.AUTOMATIQUE);
            assertThat(relue.estTransmiseEnDiffere()).isTrue();
        }

        @Test
        @DisplayName("conserve le mode d'une saisie humaine, sans appareil")
        void conserveUneSaisie() {
            Mesure origine = Mesure.saisie(USAGER, CAPITALE, Parametre.POIDS, new BigDecimal("78"),
                    MAINTENANT, MAINTENANT, ModeCollecte.SAISIE_MILIEU_VIE);

            Mesure relue = MappeursJpa.versDomaine(MappeursJpa.versJpa(origine));

            assertThat(relue.modeCollecte()).isEqualTo(ModeCollecte.SAISIE_MILIEU_VIE);
            assertThat(relue.appareil()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Occurrence attendue")
    class OccurrenceAllerRetour {

        @Test
        @DisplayName("conserve la bascule rétroactive, distincte de la résolution initiale")
        void conserveLaBascule() {
            MesureAttendue origine = MesureAttendue.planifier(new PlanificationMesure(USAGER, CAPITALE,
                    Parametre.SATURATION_OXYGENE, MAINTENANT.minus(Duration.ofDays(2)),
                    Duration.ofHours(4), 3));
            Instant echec = MAINTENANT.minus(Duration.ofDays(2)).plus(Duration.ofHours(5));
            origine.echoir(echec);
            origine.rapprocher(Mesure.automatique(USAGER, CAPITALE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("95"), MAINTENANT.minus(Duration.ofDays(2)), MAINTENANT, "OXY-1"),
                    MAINTENANT);

            MesureAttendue relue = MappeursJpa.versDomaine(MappeursJpa.versJpa(origine));

            assertThat(relue.statut()).isEqualTo(StatutMesureAttendue.PRISE_NON_TRANSMISE);
            assertThat(relue.resolueA()).contains(echec);
            assertThat(relue.basculeRetroactiveA()).contains(MAINTENANT);
            assertThat(relue.mesureRattachee()).isPresent();
            assertThat(relue.tolerance()).isEqualTo(Duration.ofHours(4));
            assertThat(relue.numeroVersionProtocole()).isEqualTo(3);
            assertThat(relue.fenetre()).isEqualTo(origine.fenetre());
        }

        @Test
        @DisplayName("conserve une occurrence encore planifiée sans résolution")
        void conserveUnePlanifiee() {
            MesureAttendue origine = MesureAttendue.planifier(new PlanificationMesure(USAGER, CAPITALE,
                    Parametre.POIDS, MAINTENANT, Duration.ofHours(2), 1));

            MesureAttendue relue = MappeursJpa.versDomaine(MappeursJpa.versJpa(origine));

            assertThat(relue.statut()).isEqualTo(StatutMesureAttendue.PLANIFIEE);
            assertThat(relue.resolueA()).isEmpty();
            assertThat(relue.basculeRetroactiveA()).isEmpty();
            assertThat(relue.mesureRattachee()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Alerte")
    class AlerteAllerRetour {

        /** Ce que fait le dépôt pour une alerte neuve : l'état courant, puis chaque transition. */
        private static AlerteJpa enJpa(Alerte alerte) {
            AlerteJpa entite = new AlerteJpa();
            MappeursJpa.copierEtat(alerte, entite);
            alerte.transitions().forEach(transition ->
                    entite.getTransitions().add(MappeursJpa.versJpa(transition, entite)));
            return entite;
        }

        @Test
        @DisplayName("conserve le seuil recopié, les horodatages et toutes les transitions")
        void conserveLeSeuilEtLHistoire() {
            IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
            Alerte origine = Alerte.generer(new SignalementAlerte(USAGER, CAPITALE, "SPO2-BAS",
                    "Saturation à 87 %", NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE,
                    new BigDecimal("87"), Seuil.auMoins(92), 4, UUID.randomUUID(), equipe), MAINTENANT);
            origine.consulter("inf.tremblay", MAINTENANT.plus(Duration.ofMinutes(4)));
            origine.prendreEnCharge("inf.tremblay", MAINTENANT.plus(Duration.ofMinutes(9)));
            ValeurDeReferentiel fauxPositif = new ValeurDeReferentiel(new IdentifiantValeur(UUID.randomUUID()),
                    CAPITALE, Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE, "FAUX_POSITIF",
                    Libelles.francais("Faux positif documenté"), 0, true, null,
                    new java.util.TreeMap<>(java.util.Map.of(Alerte.EST_UN_FAUX_POSITIF, "true")), null);
            origine.fermer(fauxPositif, "Capteur mal posé", "inf.tremblay",
                    MAINTENANT.plus(Duration.ofMinutes(20)));

            Alerte relue = MappeursJpa.versDomaine(enJpa(origine));

            assertThat(relue.identifiant()).isEqualTo(origine.identifiant());
            assertThat(relue.seuilApplique()).contains(Seuil.auMoins(92));
            assertThat(relue.numeroVersionSeuils()).isEqualTo(4);
            assertThat(relue.etat()).isEqualTo(EtatAlerte.FERMEE);
            assertThat(relue.disposition()).contains(fauxPositif.id());
            assertThat(relue.estFauxPositif()).isTrue();
            assertThat(relue.equipeResponsable()).contains(equipe);
            assertThat(relue.intervenantResponsable()).contains("inf.tremblay");
            assertThat(relue.delaiAvantConsultation()).contains(Duration.ofMinutes(4));
            assertThat(relue.delaiAvantPriseEnCharge()).contains(Duration.ofMinutes(9));
            assertThat(relue.delaiAvantFermeture()).contains(Duration.ofMinutes(20));
            assertThat(relue.transitions()).hasSize(4);
        }

        @Test
        @DisplayName("conserve une alerte sans seuil — une règle d'absence n'en porte pas")
        void conserveSansSeuil() {
            Alerte origine = Alerte.generer(new SignalementAlerte(USAGER, CAPITALE, "SPO2-ABSENT",
                    "3 mesures non prises", NiveauAlerte.VIGILANCE, Parametre.SATURATION_OXYGENE,
                    null, null, 0, null, null), MAINTENANT);

            Alerte relue = MappeursJpa.versDomaine(enJpa(origine));

            assertThat(relue.seuilApplique()).isEmpty();
            assertThat(relue.valeurDeclenchante()).isNull();
            assertThat(relue.mesureDeclenchante()).isEmpty();
            assertThat(relue.equipeResponsable()).isEmpty();
            assertThat(relue.etat()).isEqualTo(EtatAlerte.GENEREE);
        }
    }

    @Nested
    @DisplayName("Paramétrage et consentement")
    class ParametrageAllerRetour {

        @Test
        @DisplayName("conserve chaque borne d'un jeu de seuils versionné")
        void conserveLesSeuils() {
            JeuDeSeuils origine = new JeuDeSeuils(USAGER, 2, MAINTENANT, "pilote", "Ajustement MPOC",
                    Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(88),
                            Parametre.POIDS, Seuil.entre(60, 82)));

            JeuDeSeuils relu = DepotsEspaceUsagerJpaAccesTest.relire(origine);

            assertThat(relu.numeroVersion()).isEqualTo(2);
            assertThat(relu.motif()).isEqualTo("Ajustement MPOC");
            assertThat(relu.pour(Parametre.SATURATION_OXYGENE)).contains(Seuil.auMoins(88));
            assertThat(relu.pour(Parametre.POIDS)).contains(Seuil.entre(60, 82));
        }

        @Test
        @DisplayName("reconstitue chaque type de règle déclarative")
        void reconstitueLesRegles() {
            assertThat(MappeursJpa.versDomaine(regle(RegleAlerteJpa.TypeRegle.HORS_SEUIL, null, null, null)))
                    .isInstanceOf(RegleAlerte.HorsSeuil.class);
            assertThat(MappeursJpa.versDomaine(regle(RegleAlerteJpa.TypeRegle.VARIATION_SUR_FENETRE,
                    new BigDecimal("2"), 259200L, null)))
                    .isInstanceOf(RegleAlerte.VariationSurFenetre.class);
            assertThat(MappeursJpa.versDomaine(regle(RegleAlerteJpa.TypeRegle.ABSENCE_DE_MESURE,
                    null, null, 3)))
                    .isInstanceOf(RegleAlerte.AbsenceDeMesure.class);
        }

        @Test
        @DisplayName("conserve la portée d'un consentement et sa révocation")
        void conserveLeConsentement() {
            Consentement origine = Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("proche.roy", PROCHE_AIDANT,
                            new PorteeConsentement(true, false, true)),
                    MAINTENANT.minus(Duration.ofDays(10)), "inf.tremblay");
            origine.revoquer("Retrait demandé", MAINTENANT);

            Consentement relu = DepotsEspaceUsagerJpa.versDomaine(DepotsEspaceUsagerJpa.versJpa(origine));

            assertThat(relu.identifiant()).isEqualTo(origine.identifiant());
            assertThat(relu.beneficiaire()).isEqualTo("proche.roy");
            assertThat(relu.typeBeneficiaire()).as("l'identifiant de la valeur, aller-retour").isEqualTo(PROCHE_AIDANT);
            assertThat(relu.portee().consultationMesures()).isTrue();
            assertThat(relu.portee().saisieMesures()).isFalse();
            assertThat(relu.portee().receptionNotifications()).isTrue();
            assertThat(relu.revoqueA()).contains(MAINTENANT);
            assertThat(relu.motifRevocation()).contains("Retrait demandé");
            assertThat(relu.estActifA(MAINTENANT)).isFalse();
        }

        private RegleAlerteJpa regle(RegleAlerteJpa.TypeRegle type, BigDecimal delta, Long fenetre,
                                     Integer occurrences) {
            RegleAlerteJpa entite = new RegleAlerteJpa();
            entite.setCode("C");
            entite.setCodeProtocole("MPOC");
            entite.setVersionProtocole(1);
            entite.setParametre(Parametre.SATURATION_OXYGENE);
            entite.setNiveau(NiveauAlerte.URGENTE);
            entite.setTypeRegle(type);
            entite.setDeltaDeclencheur(delta);
            entite.setFenetreSecondes(fenetre);
            entite.setOccurrencesConsecutives(occurrences);
            return entite;
        }
    }

    /** Petit pont vers les mappeurs de seuils, qui vivent dans le paquet de persistance. */
    static final class DepotsEspaceUsagerJpaAccesTest {

        private DepotsEspaceUsagerJpaAccesTest() {
        }

        static JeuDeSeuils relire(JeuDeSeuils origine) {
            return MappeursJpa.versDomaine(MappeursJpa.versJpa(origine));
        }
    }
}
