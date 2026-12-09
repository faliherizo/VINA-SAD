package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.rappel.ConsulterMesRappels;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.application.referentiel.ChargementDesReferentiels;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.application.parc.GererLeParc;
import ca.vinaitsolution.telesoin.application.volumetrie.ConsulterVolumetrie;
import ca.vinaitsolution.telesoin.domain.rappel.DepotReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.rappel.ReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.communication.CanalCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Parc d'appareils, rappels et messagerie — lots E, D et F.
 *
 * <p>Trois propriétés sont éprouvées ici : le cycle logistique interdit les raccourcis (un appareil
 * ne revient jamais du domicile au stock sans désinfection), un canal externe ne peut pas porter de
 * contenu clinique, et l'accès à la messagerie suit le consentement comme le reste du dossier.
 */
@EssaiDIntegration
@SpringBootTest(properties = "spring.datasource.url="
        + "jdbc:h2:mem:telesoin-parc;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Parc, rappels et messagerie")
class ParcEtCommunicationTest {

    /** Usager du jeu de démonstration, suivi en Capitale-Nationale. */
    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");

    @Autowired
    private GererLeParc gererLeParc;

    @Autowired
    private ConsulterVolumetrie consulterVolumetrie;

    @Autowired
    private ConsulterMesRappels consulterMesRappels;

    @Autowired
    private DepotReglageDesRappels depotReglage;

    @Autowired
    private EchangerDesMessages echangerDesMessages;

    @Autowired
    private PasserUnAppel passerUnAppel;

    @Autowired
    private ChargementDesReferentiels referentiels;

    /** Nature semée par la migration 060 sous H2, retrouvée par son code comme le ferait l'écran. */
    private UUID suiviProgramme() {
        return referentiels.charger(IdentifiantEtablissement.capitaleNationale(),
                SessionAppel.REFERENTIEL_DE_LA_NATURE).parCode("SUIVI_PROGRAMME").orElseThrow().id().valeur();
    }

    private ContexteAutorisation logistique() {
        return new ContexteAutorisation("magasin.capitale",
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_PARC, Role.ROLE_TS_INSCRIPTION));
    }

    private ContexteAutorisation intervenant() {
        return new ContexteAutorisation("inf.tremblay",
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private ContexteAutorisation usagere() {
        return new ContexteAutorisation(USAGER.toString(),
                IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_USAGER));
    }

    private String entrerUnOxymetre() {
        String numero = "OXY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        gererLeParc.entrerEnParc(logistique(),
                new GererLeParc.CommandeEntree(numero, FamilleAppareil.OXYMETRE, "Modèle d'essai"));
        return numero;
    }

    @Nested
    @DisplayName("Cycle logistique du parc")
    class CycleLogistique {

        @Test
        @DisplayName("déroule le cycle complet attribution → récupération → désinfection → stock")
        void cycleComplet() {
            String numero = entrerUnOxymetre();
            ContexteAutorisation logistique = logistique();

            gererLeParc.attribuer(logistique, numero, USAGER);
            gererLeParc.activer(logistique, numero);
            gererLeParc.demanderLaRecuperation(logistique, numero, "Fin de suivi");
            gererLeParc.mettreEnDesinfection(logistique, numero);
            gererLeParc.remettreEnStock(logistique, numero);

            var appareil = gererLeParc.inventaire(logistique, null, FamilleAppareil.OXYMETRE,
                            new Pagination(0, 200)).elements().stream()
                    .filter(ligne -> ligne.numeroDeSerie().equals(numero))
                    .findFirst().orElseThrow();

            assertThat(appareil.etat()).isEqualTo(EtatAppareil.EN_STOCK.name());
            assertThat(appareil.reattributions()).isEqualTo(1);
            assertThat(appareil.usager()).isNull();
        }

        @Test
        @DisplayName("interdit le retour direct du domicile au stock, sans désinfection")
        void interditLeRaccourci() {
            String numero = entrerUnOxymetre();
            gererLeParc.attribuer(logistique(), numero, USAGER);
            gererLeParc.activer(logistique(), numero);

            // Un appareil sorti d'un domicile ne retourne pas en réserve sans être désinfecté :
            // c'est une exigence de prévention des infections, pas une convention interne.
            assertThatThrownBy(() -> gererLeParc.remettreEnStock(logistique(), numero))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("interdite");
        }

        @Test
        @DisplayName("refuse d'attribuer un appareil à un usager sans suivi ouvert")
        void refuseSansSuiviOuvert() {
            String numero = entrerUnOxymetre();
            IdentifiantUsager inconnu = new IdentifiantUsager(UUID.randomUUID());

            assertThatThrownBy(() -> gererLeParc.attribuer(logistique(), numero, inconnu))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sans jamais être réclamé");
        }

        @Test
        @DisplayName("refuse deux appareils de même numéro de série")
        void refuseUnDoublon() {
            String numero = entrerUnOxymetre();

            assertThatThrownBy(() -> gererLeParc.entrerEnParc(logistique(),
                    new GererLeParc.CommandeEntree(numero, FamilleAppareil.BALANCE, "Autre")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("porte déjà le numéro");
        }

        @Test
        @DisplayName("complète les compteurs de volumétrie exigés à la section 12")
        void completeLaVolumetrie() {
            String numero = entrerUnOxymetre();
            gererLeParc.attribuer(logistique(), numero, USAGER);
            gererLeParc.activer(logistique(), numero);

            ConsulterVolumetrie.Volumetrie volumetrie = consulterVolumetrie.executer(intervenant());

            assertThat(volumetrie.compteursDeParcDisponibles()).isTrue();
            assertThat(volumetrie.appareilsTotal()).isPositive();
            assertThat(volumetrie.appareilsActifs()).isPositive();
            assertThat(volumetrie.appareilsReattribues()).isPositive();
        }

        @Test
        @DisplayName("cloisonne le parc par établissement")
        void cloisonneParEtablissement() {
            entrerUnOxymetre();

            ContexteAutorisation abitibi = new ContexteAutorisation("magasin.abitibi",
                    IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(),
                    EnumSet.of(Role.ROLE_TS_PARC));

            assertThat(gererLeParc.inventaire(abitibi, null, null, new Pagination(0, 50)).elements())
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("Rappels")
    class Rappels {

        /**
         * Horaire permissif, posé avant chaque scénario de rappel.
         *
         * <p>Ces tests s'exécutent sur l'horloge réelle : sans horaire fixé, ils passeraient ou
         * échoueraient selon l'heure de la construction, ce qui est le pire des deux — une porte
         * qui échoue par intermittence finit ignorée. Ce qu'ils vérifient n'est pas l'horaire mais
         * ce que le rappel contient ; l'horaire, lui, est éprouvé dans le domaine.
         */
        @BeforeEach
        void ouvrirLaJourneeEntiere() {
            depotReglage.enregistrer(new ReglageDesRappels(
                    IdentifiantEtablissement.capitaleNationale(),
                    LocalTime.MIDNIGHT, LocalTime.of(23, 59),
                    Duration.ofHours(24), Duration.ofHours(24), ZoneOffset.UTC));
        }

        @Test
        @DisplayName("sont calculés depuis les occurrences attendues, sans calendrier parallèle")
        void calculesDepuisLesOccurrences() {
            // Aucune table de rappels n'existe : la liste provient des occurrences du protocole.
            var rappels = consulterMesRappels.executer(intervenant(), USAGER);

            assertThat(rappels).isNotEmpty();
            assertThat(rappels).allSatisfy(rappel -> {
                assertThat(rappel.occurrence()).isNotBlank();
                assertThat(rappel.message()).isNotBlank();
            });
        }

        @Test
        @DisplayName("écartent les occurrences hors de la fenêtre utile — ni trop tôt, ni trop tard")
        void ecartentLesOccurrencesHorsFenetre() {
            // Avec l'horaire permissif posé ci-dessus, la borne est celle des délais : vingt-quatre
            // heures de part et d'autre. Ce qui est vérifié reste la propriété — un rappel ne
            // porte jamais sur une échéance lointaine — et non la valeur, qui se règle désormais.
            var rappels = consulterMesRappels.executer(intervenant(), USAGER);
            Instant maintenant = Instant.now();

            assertThat(rappels).allSatisfy(rappel ->
                    assertThat(Duration.between(maintenant, rappel.echeance()).abs())
                            .isLessThanOrEqualTo(Duration.ofHours(24)));
        }

        @Test
        @DisplayName("ne portent aucun contenu clinique dans leur message")
        void aucunContenuClinique() {
            var rappels = consulterMesRappels.executer(intervenant(), USAGER);

            assertThat(rappels).isNotEmpty();
            assertThat(rappels).allSatisfy(rappel ->
                    assertThat(rappel.message())
                            .doesNotContainIgnoringCase("seuil")
                            .doesNotContainIgnoringCase("alerte")
                            .doesNotMatch(".*\\d+\\s*(%|mmHg|kg).*"));
        }

        @Test
        @DisplayName("un canal externe ne peut pas porter de contenu clinique")
        void canalExterneSansClinique() {
            // La règle est appliquée à la construction : elle ne dépend pas de la vigilance de
            // l'appelant, qui finirait par céder.
            assertThatThrownBy(() -> new EnvoiNotification(UUID.randomUUID(), USAGER,
                    IdentifiantEtablissement.capitaleNationale(), CanalCommunication.SMS,
                    "5145550000", "Saturation à 87 %", true, Instant.now(), true))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("écran verrouillé");
        }

        @Test
        @DisplayName("l'application peut, elle, porter du contenu clinique")
        void applicationPeutPorterDuClinique() {
            assertThat(CanalCommunication.APPLICATION.peutPorterDuContenuClinique()).isTrue();
            assertThat(CanalCommunication.SMS.peutPorterDuContenuClinique()).isFalse();
            assertThat(CanalCommunication.COURRIEL.peutPorterDuContenuClinique()).isFalse();
        }
    }

    @Nested
    @DisplayName("Appels laissés sans suite")
    class AppelsSansSuite {

        /**
         * Le défaut que ces essais ferment : un appel dont tout le monde est sorti restait
         * « en cours », donc rejoignable — et le téléphone de l'usager annonçait un appel de son
         * équipe des heures après qu'elle eut raccroché. La base de démonstration en comptait
         * vingt-huit.
         */
        @Test
        @DisplayName("un appel dont tout le monde est sorti disparaît des appels rejoignables")
        void salonVideNestPlusProposé() {
            String appel = passerUnAppel.ouvrir(intervenant(), USAGER, suiviProgramme(),
                    true, null).appel().identifiant();
            passerUnAppel.rejoindre(usagere(), appel);

            assertThat(passerUnAppel.appelsOuvertsDe(usagere(), USAGER))
                    .extracting(PasserUnAppel.VueAppel::identifiant).contains(appel);

            passerUnAppel.quitter(usagere(), appel);
            passerUnAppel.quitter(intervenant(), appel);

            assertThat(passerUnAppel.appelsOuvertsDe(usagere(), USAGER))
                    .extracting(PasserUnAppel.VueAppel::identifiant).doesNotContain(appel);
        }

        @Test
        @DisplayName("l'appelant qui renonce annule son appel — l'usager n'est pas déclaré injoignable")
        void renoncementNestPasUnAppelManque() {
            String appel = passerUnAppel.ouvrir(intervenant(), USAGER, suiviProgramme(),
                    true, null).appel().identifiant();

            passerUnAppel.quitter(intervenant(), appel);

            // « Manqué » est le signal d'un usager qu'on ne joint plus : le produire ici
            // fabriquerait une alerte à partir d'un intervenant qui a changé d'avis.
            assertThat(passerUnAppel.historique(intervenant(), USAGER, Pagination.de(0, 20))
                    .elements())
                    .filteredOn(vue -> vue.identifiant().equals(appel))
                    .singleElement()
                    .satisfies(vue -> assertThat(vue.etat()).isEqualTo("ANNULE"));
        }
    }

    @Nested
    @DisplayName("Messagerie")
    class Messagerie {

        @Test
        @DisplayName("un intervenant envoie un message, tracé avec son rôle")
        void envoiTrace() {
            echangerDesMessages.envoyer(intervenant(), USAGER, "Bonjour, comment allez-vous ?");

            var fil = echangerDesMessages.fil(intervenant(), USAGER, Pagination.premiere());

            assertThat(fil.elements()).isNotEmpty();
            assertThat(fil.elements().getFirst().roleAuteur())
                    .isEqualTo(Message.RoleAuteur.INTERVENANT.name());
            assertThat(fil.elements().getFirst().lu()).isFalse();
            // L'auteur se lit par son nom (profil, sinon compte), non par son identifiant de connexion.
            assertThat(fil.elements().getFirst().nomAuteur()).contains("Tremblay").isNotEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("le rôle de l'auteur est déduit du contexte, jamais reçu du client")
        void roleDeduitDuContexte() {
            ContexteAutorisation usager = new ContexteAutorisation(USAGER.toString(),
                    IdentifiantEtablissement.capitaleNationale(), Set.of(),
                    EnumSet.of(Role.ROLE_TS_USAGER));

            echangerDesMessages.envoyer(usager, USAGER, "Merci, tout va bien.");

            assertThat(echangerDesMessages.fil(intervenant(), USAGER, Pagination.premiere()).elements())
                    .extracting(vue -> vue.roleAuteur())
                    .contains(Message.RoleAuteur.USAGER.name());
            // L'usager écrit sous l'identifiant de son dossier : c'est le nom de sa fiche qui se lit.
            assertThat(echangerDesMessages.fil(intervenant(), USAGER, Pagination.premiere()).elements())
                    .filteredOn(vue -> vue.auteur().equals(USAGER.toString()))
                    .extracting(EchangerDesMessages.VueMessage::nomAuteur)
                    .isNotEmpty()
                    .doesNotContain(USAGER.toString());
        }

        @Test
        @DisplayName("un message vide ne s'envoie pas")
        void refuseUnMessageVide() {
            assertThatThrownBy(() -> echangerDesMessages.envoyer(intervenant(), USAGER, "   "))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("vide");
        }

        @Test
        @DisplayName("l'accès suit le consentement, comme le reste du dossier")
        void accesSuitLeConsentement() {
            ContexteAutorisation procheSansConsentement = new ContexteAutorisation("proche.inconnu",
                    IdentifiantEtablissement.capitaleNationale(), Set.of(),
                    EnumSet.of(Role.ROLE_TS_PROCHE));

            assertThatThrownBy(() -> echangerDesMessages.fil(procheSansConsentement, USAGER,
                    Pagination.premiere()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("marquer lu ne modifie pas le message d'origine")
        void marquerLuPreserveLOriginal() {
            UUID identifiant = echangerDesMessages.envoyer(intervenant(), USAGER, "Message à lire");
            echangerDesMessages.marquerLu(intervenant(), identifiant);

            var message = echangerDesMessages.fil(intervenant(), USAGER, Pagination.premiere())
                    .elements().stream()
                    .filter(vue -> vue.identifiant().equals(identifiant.toString()))
                    .findFirst().orElseThrow();

            assertThat(message.lu()).isTrue();
            assertThat(message.contenu()).isEqualTo("Message à lire");
        }
    }
}
