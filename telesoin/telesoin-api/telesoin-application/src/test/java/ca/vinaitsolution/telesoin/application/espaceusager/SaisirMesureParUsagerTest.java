package ca.vinaitsolution.telesoin.application.espaceusager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Saisie d'une mesure par l'usager, son proche, ou le personnel de son milieu de vie.
 *
 * <p>Le point qui compte : <strong>le mode de collecte découle du rôle du saisisseur, jamais d'un
 * paramètre de la requête</strong>. Une mesure porte pour toujours la trace de qui l'a saisie, et
 * cette trace change la façon dont une personne soignante la lit — une tension relevée par un proche
 * aidant ne se pèse pas comme celle relevée par une infirmière. Laisser le client la déclarer
 * reviendrait à laisser n'importe qui signer à la place d'un autre.
 */
@DisplayName("Saisie d'une mesure par l'usager ou son entourage")
class SaisirMesureParUsagerTest {

    private static final IdentifiantEtablissement CIUSSS =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Mesures mesures;
    private DepotsEnMemoire.Consentements consentements;
    private SaisirMesureParUsager saisir;

    @BeforeEach
    void preparer() {
        mesures = new DepotsEnMemoire.Mesures();
        consentements = new DepotsEnMemoire.Consentements();
        DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CIUSSS, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));

        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        saisir = new SaisirMesureParUsager(new EnregistrerMesureRecue(mesures,
                new DepotsEnMemoire.MesuresAttendues(), new DepotsEnMemoire.Alertes(), episodes,
                new DepotsEnMemoire.Protocoles(), horloge, new DepotsEnMemoire.Questionnaires()),
                PorteesDEssai.duDossier(consentements, horloge), horloge);
    }

    private static ContexteAutorisation contexte(String utilisateur, Role... roles) {
        return new ContexteAutorisation(utilisateur, CIUSSS, Set.of(), Set.of(roles));
    }

    private void consentir(String beneficiaire, IdentifiantValeur type) {
        consentements.enregistrer(Consentement.accorder(USAGER, CIUSSS,
                new Consentement.Beneficiaire(beneficiaire, type,
                        PorteeConsentement.soutienComplet()),
                MAINTENANT.minus(Duration.ofDays(5)), "agent.inscription"));
    }

    private SaisirMesureParUsager.Commande commande(Instant priseA) {
        return new SaisirMesureParUsager.Commande(USAGER, Parametre.SATURATION_OXYGENE,
                new BigDecimal("95"), priseA);
    }

    @Test
    @DisplayName("l'usager saisit pour lui-même, et la mesure porte « saisie usager »")
    void saisieParLUsager() {
        EnregistrerMesureRecue.Resultat resultat =
                saisir.executer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER),
                        commande(MAINTENANT.minus(Duration.ofMinutes(10))));

        assertThat(resultat).isNotNull();
        assertThat(mesures.contenu).singleElement()
                .extracting(mesure -> mesure.modeCollecte())
                .isEqualTo(ModeCollecte.SAISIE_USAGER);
    }

    @Test
    @DisplayName("un proche consenti saisit, et la mesure porte « saisie proche »")
    void saisieParLeProche() {
        consentir("proche.demonstration", TypesDeBeneficiaireDEssai.PROCHE_AIDANT);

        saisir.executer(contexte("proche.demonstration", Role.ROLE_TS_PROCHE),
                commande(MAINTENANT.minus(Duration.ofMinutes(10))));

        assertThat(mesures.contenu).singleElement()
                .extracting(mesure -> mesure.modeCollecte())
                .isEqualTo(ModeCollecte.SAISIE_PROCHE);
    }

    @Test
    @DisplayName("le personnel du milieu de vie saisit, et la mesure porte « saisie milieu de vie »")
    void saisieParLeMilieuDeVie() {
        consentir("rpa.demonstration", TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE);

        saisir.executer(contexte("rpa.demonstration", Role.ROLE_TS_MILIEU_VIE),
                commande(MAINTENANT.minus(Duration.ofMinutes(10))));

        assertThat(mesures.contenu).singleElement()
                .extracting(mesure -> mesure.modeCollecte())
                .isEqualTo(ModeCollecte.SAISIE_MILIEU_VIE);
    }

    @Test
    @DisplayName("l'intervenante saisit, et la mesure porte « saisie intervenant »")
    void saisieParLIntervenante() {
        // Le cas par défaut, et le seul qui ne demande aucun consentement : c'est l'équipe soignante.
        saisir.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT),
                commande(MAINTENANT.minus(Duration.ofMinutes(10))));

        assertThat(mesures.contenu).singleElement()
                .extracting(mesure -> mesure.modeCollecte())
                .isEqualTo(ModeCollecte.SAISIE_INTERVENANT);
    }

    @Test
    @DisplayName("un proche sans consentement ne saisit rien, et rien n'est écrit")
    void procheSansConsentement() {
        /*
         * Saisir n'est pas lire : le consentement de consultation ne suffit pas, il faut celui qui
         * autorise la saisie. Une mesure introduite par quelqu'un que l'usager n'a pas désigné
         * entrerait au dossier avec la même autorité que les autres.
         */
        assertThatThrownBy(() -> saisir.executer(
                contexte("proche.inconnu", Role.ROLE_TS_PROCHE),
                commande(MAINTENANT.minus(Duration.ofMinutes(10)))))
                .isInstanceOf(AccesRefuse.class);

        assertThat(mesures.contenu).isEmpty();
    }

    @Test
    @DisplayName("un usager ne saisit pas dans le dossier d'un autre")
    void usagerTiers() {
        assertThatThrownBy(() -> saisir.executer(
                contexte(UUID.randomUUID().toString(), Role.ROLE_TS_USAGER),
                commande(MAINTENANT.minus(Duration.ofMinutes(10)))))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("l'heure de prise absente vaut maintenant ; une heure future est refusée")
    void heureDePrise() {
        /*
         * L'horloge d'un téléphone dérive : refuser une saisie qui avance de deux secondes serait
         * incompréhensible pour l'usagère, qui n'a rien fait de mal. Une heure franchement future,
         * en revanche, fausserait la chronologie du dossier — et donc la lecture d'une évolution.
         */
        saisir.executer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), commande(null));

        assertThat(mesures.contenu).singleElement()
                .extracting(mesure -> mesure.priseA())
                .isEqualTo(MAINTENANT);

        assertThatThrownBy(() -> saisir.executer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER),
                commande(MAINTENANT.plus(Duration.ofHours(2)))))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("futur");
    }
}
