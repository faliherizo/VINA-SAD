package ca.vinaitsolution.telesoin.application.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import ca.vinaitsolution.telesoin.domain.communication.ReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Émission des rappels de mesure non reçue.
 *
 * <p>Ce qui est éprouvé ici est ce que le domaine ne peut pas garantir seul : que rien ne parte
 * hors des heures, sans adresse, ou sans relais — et que la trace dise ce qui s'est réellement
 * passé plutôt que ce qu'on espérait.
 */
@DisplayName("Notification des mesures manquées")
class NotifierLesMesuresManqueesTest {

    private static final IdentifiantEtablissement CIUSSS =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    /** Midi heure de l'Est : au cœur de la journée de service par défaut (8 h – 20 h). */
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T17:00:00Z");

    /** Retient ce qu'on lui confie, et rend ce qu'on lui dit de rendre. */
    private static final class PasserelleEspion implements PasserelleDEnvoi {

        private final List<EnvoiNotification> transportes = new ArrayList<>();
        private boolean disponible = true;
        private boolean aboutit = true;

        @Override
        public CanalCommunication canal() {
            return CanalCommunication.COURRIEL;
        }

        @Override
        public boolean estDisponible() {
            return disponible;
        }

        @Override
        public ResultatEnvoi envoyer(EnvoiNotification envoi) {
            transportes.add(envoi);
            return aboutit ? ResultatEnvoi.aboutit() : ResultatEnvoi.echoue("adresse rejetée");
        }
    }

    private PasserelleEspion passerelle;
    private DepotsEnMemoire.MesuresAttendues attendues;
    private DepotsEnMemoire.Usagers usagers;
    private DepotsEnMemoire.Reglages reglages;
    private DepotsEnMemoire.Communication communication;
    private ConsentementsParFinalite consentements;
    private NotifierLesMesuresManquees notifier;

    private void inscrireAvecCourriel(String courriel) {
        usagers.enregistrer(Usager.reconstituer(USAGER, CIUSSS,
                new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Tremblay",
                        "Louise", LocalDate.of(1948, 5, 31), null, courriel),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT.minus(Duration.ofDays(60)), "agent", null));
    }

    /** Occurrence échue depuis trois heures, donc dans la fenêtre de grâce (six heures). */
    private void occurrenceEchueA(Instant instant) {
        attendues.enregistrer(MesureAttendue.planifier(new PlanificationMesure(USAGER, CIUSSS,
                Parametre.SATURATION_OXYGENE, instant.minus(Duration.ofHours(3)),
                Duration.ofHours(1), 1)));
    }

    private void occurrenceEchue() {
        occurrenceEchueA(MAINTENANT);
    }

    private NotifierLesMesuresManquees a(Instant instant) {
        return a(instant, ZoneId.of("America/Toronto"));
    }

    private NotifierLesMesuresManquees a(Instant instant, ZoneId fuseauDeLEtablissement) {
        Clock horloge = Clock.fixed(instant, ZoneOffset.UTC);
        return new NotifierLesMesuresManquees(attendues, usagers,
                new HoraireDesRappels(reglages, etablissement -> horloge.withZone(fuseauDeLEtablissement)),
                communication, passerelle, consentements, horloge);
    }

    @BeforeEach
    void preparer() {
        passerelle = new PasserelleEspion();
        attendues = new DepotsEnMemoire.MesuresAttendues();
        usagers = new DepotsEnMemoire.Usagers();
        reglages = new DepotsEnMemoire.Reglages();
        communication = new DepotsEnMemoire.Communication();
        consentements = ConsentementsParFinaliteDEssai.toutAdmis();
        notifier = a(MAINTENANT);
    }

    @Test
    @DisplayName("16.18 : l'usager qui a refusé les communications est retiré de la série, sans envoi ni trace d'envoi")
    void sansConsentementAuxCommunications() {
        /*
         * Rien n'est tenté : consigner un échec laisserait croire à un problème d'adresse. Les autres
         * traitements ne sont pas touchés — le refus porte sur les communications seulement.
         */
        inscrireAvecCourriel("louise@example.ca");
        occurrenceEchue();
        consentements = ConsentementsParFinaliteDEssai.refuse(TraitementSoumisAuConsentement.COMMUNICATIONS, USAGER);

        assertThat(a(MAINTENANT).executer()).isZero();
        assertThat(passerelle.transportes).isEmpty();
        assertThat(communication.envois).isEmpty();

        consentements = ConsentementsParFinaliteDEssai.refuse(TraitementSoumisAuConsentement.OBJETS_CONNECTES, USAGER);
        assertThat(a(MAINTENANT).executer()).as("un refus d'une autre finalité ne retient pas le rappel").isEqualTo(1);
    }

    @Test
    @DisplayName("sans relais configuré, rien n'est tenté et rien n'est consigné")
    void sansRelais() {
        /*
         * Se déclarer disponible ferait tenter quatre cents envois qui échoueraient un par un et
         * noierait le journal. L'absence de relais se dit une fois, avant la série.
         */
        passerelle.disponible = false;
        inscrireAvecCourriel("louise@example.ca");
        occurrenceEchue();

        assertThat(notifier.executer()).isZero();
        assertThat(passerelle.transportes).isEmpty();
        assertThat(communication.envois).isEmpty();
    }

    @Test
    @DisplayName("le message part neutre : rien de clinique ne franchit le canal externe")
    void messageNeutre() {
        /*
         * Ce n'est pas une précaution de rédaction : le domaine refuse à la construction un contenu
         * clinique sur ce canal. Ce qui arrive dans une boîte aux lettres est une invitation à
         * ouvrir la plateforme, lisible sur un écran verrouillé sans rien apprendre à qui regarde
         * par-dessus l'épaule.
         */
        inscrireAvecCourriel("louise@example.ca");
        occurrenceEchue();

        assertThat(notifier.executer()).isEqualTo(1);
        assertThat(passerelle.transportes).singleElement().satisfies(envoi -> {
            assertThat(envoi.contientDuClinique()).isFalse();
            assertThat(envoi.canal()).isEqualTo(CanalCommunication.COURRIEL);
            assertThat(envoi.destinataire()).isEqualTo("louise@example.ca");
            assertThat(envoi.message()).doesNotContain("88").doesNotContain("seuil");
        });
    }

    @Test
    @DisplayName("hors des heures de service, rien ne part")
    void horsDesHeures() {
        /*
         * C'est tout l'objet du réglage des rappels. Réveiller quelqu'un à trois heures du matin
         * pour une mesure manquée est le meilleur moyen de lui faire désinstaller l'application —
         * et la mesure ne sera pas prise davantage.
         */
        Instant troisHeuresDuMatin = Instant.parse("2027-11-15T08:00:00Z");
        inscrireAvecCourriel("louise@example.ca");
        // Échue depuis trois heures, donc dans la fenêtre de grâce : seule l'heure locale bloque.
        occurrenceEchueA(troisHeuresDuMatin);

        assertThat(a(troisHeuresDuMatin).executer()).isZero();
        assertThat(passerelle.transportes).isEmpty();
    }

    @Test
    @DisplayName("sans horaire fixé, rien ne part à 5 h 30 à Vancouver, bien qu'il soit 8 h 30 à Toronto")
    void defautAuFuseauDeLEtablissement() {
        // L'ancien défaut lisait la journée à l'heure de l'Est, quel que soit l'établissement.
        Instant aubeAVancouver = Instant.parse("2027-11-15T13:30:00Z");
        inscrireAvecCourriel("louise@example.ca");
        occurrenceEchueA(aubeAVancouver);

        assertThat(a(aubeAVancouver, ZoneId.of("America/Vancouver")).executer()).isZero();
        assertThat(a(aubeAVancouver, ZoneId.of("America/Toronto")).executer()).isEqualTo(1);
    }

    @Test
    @DisplayName("l'horaire de l'établissement l'emporte sur le défaut")
    void horaireDeLEtablissement() {
        // Un service de nuit existe : la plateforme ne doit pas lui imposer ses heures de bureau.
        Instant troisHeuresDuMatin = Instant.parse("2027-11-15T08:00:00Z");
        inscrireAvecCourriel("louise@example.ca");
        occurrenceEchueA(troisHeuresDuMatin);
        reglages.enregistrer(ReglageDesRappels.parDefaut(CIUSSS, ZoneId.of("America/Toronto"))
                .avecHoraire(LocalTime.of(0, 0), LocalTime.of(23, 59)));

        assertThat(a(troisHeuresDuMatin).executer())
                .as("la même occurrence, la même heure : seul l'horaire a changé")
                .isEqualTo(1);
    }

    @Test
    @DisplayName("sans adresse au dossier, la personne est passée, non mise en échec")
    void sansAdresse() {
        /*
         * Rien à faire n'est pas un échec. Consigner un envoi non remis pour quelqu'un qu'on n'a
         * jamais pu joindre ferait grossir la liste des anomalies d'une ligne qui n'appelle aucun
         * geste de l'exploitation — c'est la fiche de l'usager qu'il faut compléter, ailleurs.
         */
        inscrireAvecCourriel(null);
        occurrenceEchue();

        assertThat(notifier.executer()).isZero();
        assertThat(communication.envois).isEmpty();
    }

    @Test
    @DisplayName("un échec de transport est consigné comme tel, non compté pour remis")
    void echecConsigne() {
        /*
         * La correction du défaut d'origine : le drapeau « remis » était posé à vrai d'avance, et
         * la trace affirmait donc que tout arrivait. Ne consigner que les réussites laisserait un
         * établissement croire que personne n'a de problème d'adresse.
         */
        inscrireAvecCourriel("adresse-invalide@example.ca");
        occurrenceEchue();
        passerelle.aboutit = false;

        assertThat(notifier.executer()).isZero();
        assertThat(communication.envois).singleElement()
                .satisfies(envoi -> assertThat(envoi.remis()).isFalse());
    }

    @Test
    @DisplayName("une remise réussie est consignée comme remise")
    void remiseConsignee() {
        inscrireAvecCourriel("louise@example.ca");
        occurrenceEchue();

        assertThat(notifier.executer()).isEqualTo(1);
        assertThat(communication.envois).singleElement()
                .satisfies(envoi -> assertThat(envoi.remis()).isTrue());
    }

    @Test
    @DisplayName("aucune occurrence échue : rien ne part, et le compte le dit")
    void rienAFaire() {
        inscrireAvecCourriel("louise@example.ca");

        assertThat(notifier.executer()).isZero();
    }

    @Test
    @DisplayName("un rappel remis n'est pas renvoyé au passage suivant de l'ordonnanceur")
    void pasDeDoublonAuPassageSuivant() {
        /*
         * L'ordonnanceur repasse toutes les quinze minutes et la fenêtre de grâce dure des heures :
         * sans ce contrôle, la même personne recevait le même courriel à chaque passage.
         */
        inscrireAvecCourriel("louise@example.ca");
        occurrenceEchue();

        assertThat(notifier.executer()).isEqualTo(1);
        assertThat(a(MAINTENANT.plus(Duration.ofMinutes(15))).executer()).isZero();

        assertThat(passerelle.transportes).hasSize(1);
        assertThat(communication.envois).singleElement()
                .satisfies(envoi -> assertThat(envoi.occurrence()).isNotNull());
    }

    @Test
    @DisplayName("un rappel dont le transport a échoué est retenté au passage suivant")
    void echecRetente() {
        inscrireAvecCourriel("louise@example.ca");
        occurrenceEchue();
        passerelle.aboutit = false;
        assertThat(notifier.executer()).isZero();

        passerelle.aboutit = true;
        assertThat(a(MAINTENANT.plus(Duration.ofMinutes(15))).executer()).isEqualTo(1);

        assertThat(passerelle.transportes).hasSize(2);
        assertThat(communication.envois).extracting(EnvoiNotification::remis)
                .containsExactly(false, true);
    }
}
