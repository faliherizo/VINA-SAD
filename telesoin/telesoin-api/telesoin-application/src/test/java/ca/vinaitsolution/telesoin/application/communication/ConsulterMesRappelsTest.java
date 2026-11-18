package ca.vinaitsolution.telesoin.application.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.communication.ReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.mesure.EtatPersisteOccurrence;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les rappels de mesure présentés à l'usager.
 *
 * <p>Un rappel n'a de valeur que dans une fenêtre étroite. Trop tôt, il est oublié avant l'échéance ;
 * trop tard, il cesse d'être un rappel pour devenir une réprimande sur une mesure que la personne ne
 * peut plus prendre. Et un rappel affiché pour une mesure déjà transmise fait douter de tout ce que
 * l'application annonce.
 */
@DisplayName("Rappels de l'usager")
class ConsulterMesRappelsTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    /** 12 h 00 heure de l'Est en novembre : au milieu de la journée de service. */
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T17:00:00Z");

    /** 3 h 00 heure de l'Est : le cœur de la nuit, où rien ne doit être présenté. */
    private static final Instant NUIT = Instant.parse("2027-11-15T08:00:00Z");

    private DepotsEnMemoire.MesuresAttendues attendues;
    private DepotsEnMemoire.Consentements consentements;
    private DepotsEnMemoire.Reglages reglages;
    private ConsulterMesRappels consulter;

    @BeforeEach
    void preparer() {
        attendues = new DepotsEnMemoire.MesuresAttendues();
        consentements = new DepotsEnMemoire.Consentements();
        reglages = new DepotsEnMemoire.Reglages();
        consulter = rappelsA(MAINTENANT);
    }

    private ConsulterMesRappels rappelsA(Instant instant) {
        Clock horloge = Clock.fixed(instant, ZoneOffset.UTC);
        return rappelsA(instant, ZoneId.of("America/Toronto"));
    }

    private ConsulterMesRappels rappelsA(Instant instant, ZoneId fuseauDeLEtablissement) {
        Clock horloge = Clock.fixed(instant, ZoneOffset.UTC);
        CalendrierDesEtablissements calendrier = etablissement -> horloge.withZone(fuseauDeLEtablissement);
        return new ConsulterMesRappels(attendues, PorteesDEssai.duDossier(consentements, horloge),
                new HoraireDesRappels(reglages, calendrier), horloge);
    }

    private ContexteAutorisation usagerLuiMeme() {
        return new ContexteAutorisation(USAGER.toString(), CAPITALE, Set.of(),
                EnumSet.of(Role.ROLE_TS_USAGER));
    }

    private ContexteAutorisation contexte(String identifiant, Role... roles) {
        return new ContexteAutorisation(identifiant, CAPITALE, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private void occurrence(Parametre parametre, Instant echeance, StatutMesureAttendue statut) {
        attendues.enregistrer(MesureAttendue.reconstituer(UUID.randomUUID(),
                new PlanificationMesure(USAGER, CAPITALE, parametre, echeance,
                        Duration.ofHours(4), 1),
                new EtatPersisteOccurrence(statut, null, null, null)));
    }

    @Test
    @DisplayName("l'usager voit ses mesures attendues du jour, la plus proche en tête")
    void rappelsDuJour() {
        occurrence(Parametre.POIDS, MAINTENANT.plus(Duration.ofHours(3)),
                StatutMesureAttendue.PLANIFIEE);
        occurrence(Parametre.SATURATION_OXYGENE, MAINTENANT.plus(Duration.ofHours(1)),
                StatutMesureAttendue.PLANIFIEE);

        List<ConsulterMesRappels.VueRappel> rappels = consulter.executer(usagerLuiMeme(), USAGER);

        assertThat(rappels).extracting(ConsulterMesRappels.VueRappel::parametre)
                .as("la plus proche d'abord : c'est celle qu'il faut prendre maintenant")
                .containsExactly("SATURATION_OXYGENE", "POIDS");
        assertThat(rappels).allSatisfy(rappel -> {
            assertThat(rappel.libelle()).isNotBlank();
            assertThat(rappel.message()).isNotBlank();
            assertThat(rappel.occurrence()).isNotBlank();
        });
    }

    @Test
    @DisplayName("une mesure déjà transmise ne se rappelle pas")
    void mesureDejaTransmise() {
        /*
         * Rappeler une mesure déjà prise fait douter de tout le reste : l'usager cesse de croire
         * ce que l'application lui annonce, y compris les rappels qui, eux, sont dus.
         */
        occurrence(Parametre.POIDS, MAINTENANT.plus(Duration.ofHours(1)),
                StatutMesureAttendue.SATISFAITE);
        occurrence(Parametre.SATURATION_OXYGENE, MAINTENANT.plus(Duration.ofHours(1)),
                StatutMesureAttendue.ANNULEE);

        assertThat(consulter.executer(usagerLuiMeme(), USAGER)).isEmpty();
    }

    @Test
    @DisplayName("une mesure non prise est rappelée, et le message dit qu'elle manque")
    void mesureNonPrise() {
        // Cinq heures après l'échéance : la fenêtre de tolérance de quatre heures est close, donc
        // le retard est avéré, et le délai de grâce de six heures n'est pas encore écoulé.
        occurrence(Parametre.POIDS, MAINTENANT.minus(Duration.ofHours(5)),
                StatutMesureAttendue.NON_PRISE);

        assertThat(consulter.executer(usagerLuiMeme(), USAGER)).singleElement()
                .satisfies(rappel -> {
                    assertThat(rappel.enRetard()).isTrue();
                    assertThat(rappel.message()).contains("n'a pas encore été reçue");
                });
    }

    @Test
    @DisplayName("hors des délais d'avance et de grâce, le rappel n'est pas présenté")
    void horsDesDelais() {
        // Trop tôt, il est oublié avant l'échéance ; trop tard, il devient une réprimande sur une
        // mesure que la personne ne peut plus prendre.
        occurrence(Parametre.POIDS, MAINTENANT.plus(Duration.ofHours(6)),
                StatutMesureAttendue.PLANIFIEE);
        occurrence(Parametre.SATURATION_OXYGENE, MAINTENANT.minus(Duration.ofHours(8)),
                StatutMesureAttendue.NON_PRISE);

        assertThat(consulter.executer(usagerLuiMeme(), USAGER)).isEmpty();
    }

    @Test
    @DisplayName("rien n'est présenté la nuit, même pour une échéance toute proche")
    void heuresDeSilence() {
        /*
         * C'est le défaut que le réglage existe pour corriger. Une fenêtre de douze heures en dur
         * rendait « pertinent » un rappel à trois heures du matin : l'application réveillait
         * l'usager qu'elle est censée soutenir, et c'est ainsi qu'on la désinstalle.
         */
        occurrence(Parametre.POIDS, NUIT.plus(Duration.ofHours(2)),
                StatutMesureAttendue.PLANIFIEE);
        ConsulterMesRappels laNuit = rappelsA(NUIT);

        assertThat(laNuit.executer(usagerLuiMeme(), USAGER)).isEmpty();
    }

    @Test
    @DisplayName("sans horaire fixé, à 5 h 30 à Vancouver, aucun rappel, bien qu'il soit 8 h 30 à Toronto")
    void defautAuFuseauDeLEtablissement() {
        /*
         * L'ancien défaut lisait l'horaire à l'heure de l'Est pour tous : 13 h 30 UTC, c'est 8 h 30
         * à Toronto, dans la journée — et 5 h 30 à Vancouver, où le rappel réveillait l'usager.
         */
        Instant aubeAVancouver = Instant.parse("2027-11-15T13:30:00Z");
        occurrence(Parametre.POIDS, aubeAVancouver.plus(Duration.ofHours(1)),
                StatutMesureAttendue.PLANIFIEE);

        assertThat(rappelsA(aubeAVancouver, ZoneId.of("America/Vancouver"))
                .executer(usagerLuiMeme(), USAGER)).isEmpty();
        assertThat(rappelsA(aubeAVancouver, ZoneId.of("America/Toronto"))
                .executer(usagerLuiMeme(), USAGER)).hasSize(1);
    }

    @Test
    @DisplayName("un établissement peut allonger sa journée, et ses usagers voient davantage")
    void horaireElargi() {
        // Le réglage appartient à l'établissement : un service de soir doit pouvoir rappeler le
        // soir, sans que personne ne recompile.
        occurrence(Parametre.POIDS, NUIT.plus(Duration.ofHours(2)),
                StatutMesureAttendue.PLANIFIEE);
        reglages.enregistrer(ReglageDesRappels.parDefaut(CAPITALE, ZoneId.of("America/Toronto"))
                .avecHoraire(java.time.LocalTime.of(0, 0), java.time.LocalTime.of(23, 59)));
        ConsulterMesRappels laNuit = rappelsA(NUIT);

        assertThat(laNuit.executer(usagerLuiMeme(), USAGER)).hasSize(1);
    }

    @Test
    @DisplayName("un proche consentant voit les rappels ; sans consentement, il ne voit rien")
    void leProcheAidant() {
        occurrence(Parametre.POIDS, MAINTENANT.plus(Duration.ofHours(1)),
                StatutMesureAttendue.PLANIFIEE);
        ContexteAutorisation proche = contexte("proche.1", Role.ROLE_TS_PROCHE);

        assertThatThrownBy(() -> consulter.executer(proche, USAGER))
                .as("aider quelqu'un ne donne pas accès à son dossier : le consentement, seul, l'ouvre")
                .isInstanceOf(AccesRefuse.class);

        consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                new Consentement.Beneficiaire("proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                        new PorteeConsentement(true, false, true)),
                MAINTENANT.minus(Duration.ofDays(1)), "inf.tremblay"));

        assertThat(consulter.executer(proche, USAGER)).hasSize(1);
    }

    @Test
    @DisplayName("un compte sans habilitation ni consentement ne voit aucun rappel")
    void sansHabilitation() {
        occurrence(Parametre.POIDS, MAINTENANT.plus(Duration.ofHours(1)),
                StatutMesureAttendue.PLANIFIEE);

        assertThatThrownBy(() -> consulter.executer(contexte("curieux"), USAGER))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("l'intervenante qui suit l'usager consulte ses rappels")
    void lIntervenante() {
        occurrence(Parametre.POIDS, MAINTENANT.plus(Duration.ofHours(1)),
                StatutMesureAttendue.PLANIFIEE);

        assertThat(consulter.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT), USAGER))
                .hasSize(1);
    }

    @Test
    @DisplayName("la fabrique sans dépôt filtre elle aussi sur la pertinence")
    void depuisLesOccurrences() {
        // Voie empruntée par l'envoi automatisé, qui n'a ni contexte ni dossier à vérifier : c'est
        // le même filtre de pertinence qui décide, sans quoi les envois de nuit partiraient.
        MesureAttendue proche = MesureAttendue.reconstituer(UUID.randomUUID(),
                new PlanificationMesure(USAGER, CAPITALE, Parametre.POIDS,
                        MAINTENANT.plus(Duration.ofHours(3)), Duration.ofHours(4), 1),
                new EtatPersisteOccurrence(StatutMesureAttendue.PLANIFIEE, null, null, null));
        MesureAttendue lointaine = MesureAttendue.reconstituer(UUID.randomUUID(),
                new PlanificationMesure(USAGER, CAPITALE, Parametre.POIDS,
                        MAINTENANT.plus(Duration.ofDays(3)), Duration.ofHours(4), 1),
                new EtatPersisteOccurrence(StatutMesureAttendue.PLANIFIEE, null, null, null));

        assertThat(ConsulterMesRappels.depuisLesOccurrences(List.of(proche, lointaine), MAINTENANT,
                ReglageDesRappels.parDefaut(CAPITALE, ZoneId.of("America/Toronto"))))
                .hasSize(1);
    }
}
