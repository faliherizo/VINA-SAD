package ca.vinaitsolution.telesoin.application.volumetrie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.parc.Appareil;
import ca.vinaitsolution.telesoin.domain.parc.DepotParc;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Compteurs de volumétrie de la section 12.
 *
 * <p>Ce sont les chiffres que l'Établissement suivra chaque semaine pendant les quatorze mois
 * d'évaluation. Ils n'étaient éprouvés que par HTTP : un compteur qui additionnerait les mauvais
 * états — ou qui compterait ceux d'un autre établissement — passait donc sans être vu, parce que le
 * jeu de démonstration ne contient qu'un cas de chaque.
 */
@DisplayName("Volumétrie en temps réel")
class ConsulterVolumetrieTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantEtablissement AILLEURS = new IdentifiantEtablissement("SQ-MTL");
    private static final Instant MAINTENANT = Instant.parse("2026-08-24T12:00:00Z");

    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Alertes alertes;
    private DepotsEnMemoire.Parc parc;
    private ConsulterVolumetrie consulter;

    private static ContexteAutorisation contexte(Role... roles) {
        return new ContexteAutorisation("qui", CIUSSS, Set.of(), Set.of(roles));
    }

    private static EpisodeSuivi episode(IdentifiantEtablissement etablissement, EtatSuivi etat) {
        EpisodeSuivi suivi = EpisodeSuivi.activer(new OuvertureEpisode(
                new IdentifiantUsager(UUID.randomUUID()), etablissement, "MPOC-STANDARD", 1, null),
                MAINTENANT, "qui");
        if (etat == EtatSuivi.SUSPENDU) {
            suivi.suspendre("motif", "qui", MAINTENANT);
        } else if (etat == EtatSuivi.TERMINE_COMME_PREVU) {
            suivi.clore(EtatSuivi.TERMINE_COMME_PREVU, "motif", "qui", MAINTENANT);
        } else if (etat.estInterruption()) {
            suivi.clore(etat, "motif", "qui", MAINTENANT);
        }
        return suivi;
    }

    private static Alerte alerte(IdentifiantEtablissement etablissement, NiveauAlerte niveau) {
        return Alerte.generer(new SignalementAlerte(new IdentifiantUsager(UUID.randomUUID()),
                etablissement, "REGLE-SPO2", "motif", niveau, Parametre.SATURATION_OXYGENE,
                new BigDecimal("88"), null, 1, UUID.randomUUID(), null), MAINTENANT);
    }

    @BeforeEach
    void preparer() {
        episodes = new DepotsEnMemoire.Episodes();
        alertes = new DepotsEnMemoire.Alertes();
        parc = new DepotsEnMemoire.Parc();
        consulter = new ConsulterVolumetrie(episodes, new CompteursFacultatifs() {
            @Override
            public Optional<Alertes> alertes(ContexteAutorisation contexte) {
                DepotAlertes.CompteursAlertes lus = alertes.compteurs(contexte, PorteeDeLecture.toutLEtablissement());
                return Optional.of(new Alertes(lus.ouvertes(), lus.prioritaires()));
            }

            @Override
            public Optional<Parc> parc(ContexteAutorisation contexte) {
                DepotParc.CompteursParc lus = parc.compteurs(contexte);
                return Optional.of(new Parc(lus.total(), lus.actifs(), lus.enReserve(), lus.reattributions(),
                        lus.enDefautOuPerdus()));
            }
        });
    }

    @Test
    @DisplayName("chaque état de suivi est compté dans sa propre colonne")
    void chaqueEtatDansSaColonne() {
        /*
         * Le point le plus facile à casser sans le voir : les interruptions sont plusieurs états
         * distincts — décès, hospitalisation, refus, déménagement — additionnés en un seul chiffre.
         * Un seul suivi de chaque, et une somme qui n'en retiendrait qu'un passerait inaperçue.
         */
        episodes.enregistrer(episode(CIUSSS, EtatSuivi.ACTIF));
        episodes.enregistrer(episode(CIUSSS, EtatSuivi.ACTIF));
        episodes.enregistrer(episode(CIUSSS, EtatSuivi.SUSPENDU));
        episodes.enregistrer(episode(CIUSSS, EtatSuivi.TERMINE_COMME_PREVU));
        long interruptions = 0;
        for (EtatSuivi etat : EtatSuivi.values()) {
            if (etat.estInterruption()) {
                episodes.enregistrer(episode(CIUSSS, etat));
                interruptions++;
            }
        }

        ConsulterVolumetrie.Volumetrie vue = consulter.executer(contexte(Role.ROLE_TS_PILOTAGE));

        assertThat(vue.usagersActifsSimultanement()).isEqualTo(2);
        assertThat(vue.suivisSuspendus()).isEqualTo(1);
        assertThat(vue.suivisTermines()).isEqualTo(1);
        assertThat(vue.suivisInterrompus())
                .as("toutes les interruptions sont additionnées, pas seulement la première")
                .isEqualTo(interruptions);
        assertThat(vue.usagersUniquesRecrutes()).isEqualTo(4 + interruptions);
    }

    @Test
    @DisplayName("les alertes prioritaires sont un sous-ensemble des ouvertes")
    void alertesOuvertesEtPrioritaires() {
        alertes.enregistrer(alerte(CIUSSS, NiveauAlerte.CRITIQUE));
        alertes.enregistrer(alerte(CIUSSS, NiveauAlerte.INFORMATION));

        ConsulterVolumetrie.Volumetrie vue = consulter.executer(contexte(Role.ROLE_TS_PILOTAGE));

        assertThat(vue.alertesOuvertes()).isEqualTo(2);
        assertThat(vue.alertesPrioritaires()).isEqualTo(1);
    }

    @Test
    @DisplayName("les compteurs de parc distinguent l'actif, la réserve et l'indisponible")
    void compteursDeParc() {
        parc.enregistrer(Appareil.entrerEnParc("SN-1", CIUSSS, FamilleAppareil.OXYMETRE,
                "modele", MAINTENANT));
        Appareil defaillant = Appareil.entrerEnParc("SN-2", CIUSSS, FamilleAppareil.OXYMETRE,
                "modele", MAINTENANT);
        defaillant.signalerUnDefaut("écran cassé", MAINTENANT);
        parc.enregistrer(defaillant);

        ConsulterVolumetrie.Volumetrie vue = consulter.executer(contexte(Role.ROLE_TS_PILOTAGE));

        assertThat(vue.appareilsTotal()).isEqualTo(2);
        assertThat(vue.appareilsIndisponibles()).isEqualTo(1);
        assertThat(vue.compteursDeParcDisponibles())
                .as("le drapeau distingue « pas de gestion de parc » d'« un parc vide »")
                .isTrue();
    }

    @Test
    @DisplayName("aucun chiffre ne franchit la frontière de l'établissement")
    void cloisonnement() {
        episodes.enregistrer(episode(AILLEURS, EtatSuivi.ACTIF));
        alertes.enregistrer(alerte(AILLEURS, NiveauAlerte.CRITIQUE));

        ConsulterVolumetrie.Volumetrie vue = consulter.executer(contexte(Role.ROLE_TS_PILOTAGE));

        assertThat(vue.usagersActifsSimultanement()).isZero();
        assertThat(vue.alertesOuvertes()).isZero();
        assertThat(vue.usagersUniquesRecrutes()).isZero();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ROLE_TS_INTERVENANT", "ROLE_TS_PILOTAGE",
            "ROLE_TS_EXTRACTION"})
    @DisplayName("la volumétrie clinique est ouverte aux trois rôles qui la suivent")
    void habilitationsAcceptees(Role role) {
        assertThat(consulter.executer(contexte(role))).isNotNull();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ROLE_TS_USAGER", "ROLE_TS_PROCHE",
            "ROLE_TS_MILIEU_VIE", "ROLE_TS_PARC", "ROLE_TS_ADMINISTRATION", "ROLE_TS_INSCRIPTION"})
    @DisplayName("elle est refusée à qui ne suit pas la cohorte")
    void habilitationsRefusees(Role role) {
        assertThatThrownBy(() -> consulter.executer(contexte(role)))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("ADR-0166 : sans télésurveillance ni objets connectés, alertes à zéro et parc déclaré indisponible")
    void sansModulesFacultatifs() {
        ConsulterVolumetrie sans = new ConsulterVolumetrie(episodes, new CompteursFacultatifs() {
            @Override
            public Optional<Alertes> alertes(ContexteAutorisation contexte) {
                return Optional.empty();
            }

            @Override
            public Optional<Parc> parc(ContexteAutorisation contexte) {
                return Optional.empty();
            }
        });

        ConsulterVolumetrie.Volumetrie volumetrie = sans.executer(contexte(Role.ROLE_TS_PILOTAGE));

        assertThat(volumetrie.alertesOuvertes()).isZero();
        assertThat(volumetrie.alertesPrioritaires()).isZero();
        assertThat(volumetrie.appareilsTotal()).isZero();
        assertThat(volumetrie.compteursDeParcDisponibles()).isFalse();
    }
}
