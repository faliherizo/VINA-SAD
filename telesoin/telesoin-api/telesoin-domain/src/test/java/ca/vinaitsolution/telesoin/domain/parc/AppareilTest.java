package ca.vinaitsolution.telesoin.domain.parc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Le cycle de vie d'un appareil du parc.
 *
 * <p>La règle qui structure tout : un appareil ne revient jamais du domicile d'un usager
 * directement à la réserve. Récupération, puis désinfection, puis stock. Un appareil qui
 * court-circuiterait ce chemin serait réattribué sans avoir été désinfecté — un risque
 * d'infection, pas un défaut de comptabilité.
 */
@DisplayName("Appareil du parc")
class AppareilTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final Instant T0 = Instant.parse("2026-08-01T09:00:00Z");

    private static Appareil enStock() {
        return Appareil.entrerEnParc("ox-2210-a", CIUSSS, FamilleAppareil.OXYMETRE,
                "Nonin 3230", T0);
    }

    @Nested
    @DisplayName("À l'entrée en parc")
    class Entree {

        @Test
        @DisplayName("il exige un numéro de série et le normalise en majuscules")
        void exigeEtNormaliseLeNumeroDeSerie() {
            /*
             * Le numéro de série est saisi tantôt sur une étiquette, tantôt au clavier : sans
             * normalisation, le même appareil entrerait deux fois au parc.
             */
            assertThat(enStock().numeroDeSerie()).isEqualTo("OX-2210-A");
            assertThatThrownBy(() -> Appareil.entrerEnParc("  ", CIUSSS,
                    FamilleAppareil.OXYMETRE, "Nonin 3230", T0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("numéro de série");
            assertThatThrownBy(() -> Appareil.entrerEnParc(null, CIUSSS,
                    FamilleAppareil.OXYMETRE, "Nonin 3230", T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("il arrive en stock, sans usager, sans réattribution")
        void arriveEnStock() {
            Appareil appareil = enStock();

            assertThat(appareil.etat()).isEqualTo(EtatAppareil.EN_STOCK);
            assertThat(appareil.usagerCourant()).isEmpty();
            assertThat(appareil.attribueA()).isEmpty();
            assertThat(appareil.motifDuDernierChangement()).isEmpty();
            assertThat(appareil.reattributions()).isZero();
            assertThat(appareil.etablissement()).isEqualTo(CIUSSS);
            assertThat(appareil.famille()).isEqualTo(FamilleAppareil.OXYMETRE);
            assertThat(appareil.modele()).isEqualTo("Nonin 3230");
            assertThat(appareil.entreEnParcA()).isEqualTo(T0);
        }

        @Test
        @DisplayName("il refuse d'exister sans établissement, sans famille ni date d'entrée")
        void refuseLesDependancesAbsentes() {
            assertThatThrownBy(() -> Appareil.entrerEnParc("OX-1", null,
                    FamilleAppareil.OXYMETRE, "Nonin", T0))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> Appareil.entrerEnParc("OX-1", CIUSSS, null, "Nonin", T0))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> Appareil.entrerEnParc("OX-1", CIUSSS,
                    FamilleAppareil.OXYMETRE, "Nonin", null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("Le chemin normal")
    class CheminNormal {

        @Test
        @DisplayName("stock → attribué → actif → récupération → désinfection → stock")
        void bouclerLeCycle() {
            Appareil appareil = enStock();

            appareil.attribuer(USAGER, T0);
            assertThat(appareil.etat()).isEqualTo(EtatAppareil.ATTRIBUE);
            assertThat(appareil.usagerCourant()).contains(USAGER);
            assertThat(appareil.attribueA()).contains(T0);
            assertThat(appareil.reattributions()).isEqualTo(1);
            assertThat(appareil.motifDuDernierChangement()).contains("Attribution");

            appareil.activer(T0.plusSeconds(3600));
            assertThat(appareil.etat()).isEqualTo(EtatAppareil.ACTIF);
            assertThat(appareil.motifDuDernierChangement()).contains("Première transmission reçue");

            appareil.demanderLaRecuperation("Fin de suivi", T0.plusSeconds(7200));
            assertThat(appareil.etat()).isEqualTo(EtatAppareil.EN_RECUPERATION);
            assertThat(appareil.motifDuDernierChangement()).contains("Fin de suivi");
            assertThat(appareil.usagerCourant())
                    .as("l'appareil est encore rattaché tant qu'il n'est pas récupéré")
                    .contains(USAGER);

            appareil.mettreEnDesinfection(T0.plusSeconds(10800));
            assertThat(appareil.etat()).isEqualTo(EtatAppareil.EN_DESINFECTION);
            assertThat(appareil.usagerCourant()).isEmpty();
            assertThat(appareil.attribueA()).isEmpty();

            appareil.remettreEnStock(T0.plusSeconds(14400));
            assertThat(appareil.etat()).isEqualTo(EtatAppareil.EN_STOCK);
            assertThat(appareil.motifDuDernierChangement()).contains("Remise en circulation");
        }

        @Test
        @DisplayName("chaque tour de cycle incrémente le compteur de réattributions")
        void compteLesReattributions() {
            Appareil appareil = enStock();
            for (int tour = 1; tour <= 3; tour++) {
                appareil.attribuer(USAGER, T0);
                appareil.activer(T0);
                appareil.demanderLaRecuperation("Fin de suivi", T0);
                appareil.mettreEnDesinfection(T0);
                appareil.remettreEnStock(T0);
                assertThat(appareil.reattributions()).isEqualTo(tour);
            }
        }
    }

    @Nested
    @DisplayName("Les transitions refusées")
    class TransitionsRefusees {

        @Test
        @DisplayName("un appareil ne revient pas du domicile directement au stock")
        void refuseLeRetourDirectAuStock() {
            /*
             * C'est la règle sanitaire du cycle : sans passage par la désinfection, l'appareil
             * serait réattribué tel qu'il est revenu.
             */
            Appareil appareil = enStock();
            appareil.attribuer(USAGER, T0);
            appareil.activer(T0);

            assertThatThrownBy(() -> appareil.remettreEnStock(T0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ACTIF -> EN_STOCK");
            assertThat(appareil.etat())
                    .as("un refus ne modifie rien")
                    .isEqualTo(EtatAppareil.ACTIF);
        }

        @Test
        @DisplayName("un appareil retiré ne repart pas")
        void leRetraitEstTerminal() {
            Appareil appareil = enStock();
            appareil.retirer("Fin de vie", T0);

            assertThat(appareil.etat()).isEqualTo(EtatAppareil.RETIRE);
            assertThatThrownBy(() -> appareil.attribuer(USAGER, T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> appareil.remettreEnStock(T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un appareil en stock ne s'active pas sans avoir été attribué")
        void refuseLActivationSansAttribution() {
            Appareil appareil = enStock();

            assertThatThrownBy(() -> appareil.activer(T0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("EN_STOCK -> ACTIF");
        }

        @Test
        @DisplayName("une attribution exige un usager identifié — et l'état reste intact sinon")
        void refuseUneAttributionAnonyme() {
            Appareil appareil = enStock();

            assertThatThrownBy(() -> appareil.attribuer(null, T0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("usager identifié");
            assertThat(appareil.etat()).isEqualTo(EtatAppareil.EN_STOCK);
            assertThat(appareil.reattributions()).isZero();
        }
    }

    @Nested
    @DisplayName("Les autres sorties")
    class AutresSorties {

        @Test
        @DisplayName("un défaut signalé mène à la réparation puis à la désinfection")
        void signalerUnDefaut() {
            Appareil appareil = enStock();
            appareil.attribuer(USAGER, T0);
            appareil.signalerUnDefaut("Capteur muet", T0);

            assertThat(appareil.etat()).isEqualTo(EtatAppareil.EN_DEFAUT);
            assertThat(appareil.motifDuDernierChangement()).contains("Capteur muet");
        }

        @Test
        @DisplayName("un appareil perdu est déclaré tel quel et peut réapparaître")
        void declarerPerdu() {
            Appareil appareil = enStock();
            appareil.attribuer(USAGER, T0);
            appareil.declarerPerdu("Non retrouvé au domicile", T0);

            assertThat(appareil.etat()).isEqualTo(EtatAppareil.PERDU);
            assertThat(appareil.motifDuDernierChangement()).contains("Non retrouvé au domicile");

            appareil.remettreEnStock(T0);
            assertThat(appareil.etat()).isEqualTo(EtatAppareil.EN_STOCK);
        }

        @Test
        @DisplayName("le retrait rompt l'appariement à l'usager")
        void leRetraitRompLAppariement() {
            Appareil appareil = enStock();
            appareil.attribuer(USAGER, T0);
            appareil.signalerUnDefaut("Boîtier fendu", T0);
            appareil.retirer("Irréparable", T0);

            assertThat(appareil.usagerCourant()).isEmpty();
            assertThat(appareil.etat().estTerminal()).isTrue();
        }
    }

    @Nested
    @DisplayName("Ce qu'il produit, et sa reconstitution")
    class ProductionEtReconstitution {

        @Test
        @DisplayName("il ne produit que les paramètres de sa famille")
        void produitSelonSaFamille() {
            Appareil oxymetre = enStock();

            assertThat(oxymetre.produit(Parametre.SATURATION_OXYGENE)).isTrue();
            assertThat(oxymetre.produit(Parametre.FREQUENCE_CARDIAQUE)).isTrue();
            assertThat(oxymetre.produit(Parametre.GLYCEMIE)).isFalse();
        }

        @Test
        @DisplayName("une passerelle ne produit aucun paramètre : elle relaie")
        void unePasserelleNeMesureRien() {
            Appareil passerelle = Appareil.entrerEnParc("GW-1", CIUSSS,
                    FamilleAppareil.PASSERELLE, "Relais LTE", T0);

            assertThat(passerelle.produit(Parametre.TEMPERATURE)).isFalse();
            assertThat(passerelle.produit(Parametre.ACTIVITE)).isFalse();
        }

        @Test
        @DisplayName("reconstitué, il retrouve exactement l'état persisté")
        void reconstituerRestitueLEtat() {
            Appareil appareil = Appareil.reconstituer("OX-9", CIUSSS, FamilleAppareil.OXYMETRE,
                    "Nonin 3230", T0,
                    new Appareil.EtatPersisteAppareil(EtatAppareil.ACTIF, USAGER,
                            T0.plusSeconds(60), "Attribution", 4));

            assertThat(appareil.etat()).isEqualTo(EtatAppareil.ACTIF);
            assertThat(appareil.usagerCourant()).contains(USAGER);
            assertThat(appareil.attribueA()).contains(T0.plusSeconds(60));
            assertThat(appareil.motifDuDernierChangement()).contains("Attribution");
            assertThat(appareil.reattributions())
                    .as("le compteur survit au rechargement, sinon les statistiques du parc repartent à zéro")
                    .isEqualTo(4);
        }
    }
}
