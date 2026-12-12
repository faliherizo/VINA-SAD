package ca.vinaitsolution.telesoin.application.identite;

import static ca.vinaitsolution.telesoin.application.identite.AuthentificationEnMemoire.EMPREINTES;
import static ca.vinaitsolution.telesoin.application.identite.AuthentificationEnMemoire.codeDe;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.AccesLocalAutorise;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ConnexionInstitutionnelleExigee;
import ca.vinaitsolution.telesoin.domain.identite.MotifDAccesLocal;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.identite.SeuilsDeVerrouillage;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Connexion locale limitée, second facteur imposé, verrouillage paramétré (devis 18.3, 18.5, 18.14)")
class ConnexionLocaleLimiteeTest {

    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-18T14:00:00Z");
    private static final String MOT_DE_PASSE = "MotDePasseAssezLong!";
    private static final Duration MINUTE = Duration.ofMinutes(1);

    private AuthentificationEnMemoire memoire;
    private OuvrirUneSession ouvrirUneSession;

    @BeforeEach
    void preparer() {
        memoire = new AuthentificationEnMemoire();
        memoire.etablissements.enregistrer(Etablissement.inscrire(SQ_CN, "Capitale-Nationale", "essai", MAINTENANT));
        ouvrir("inf.tremblay", Role.ROLE_TS_INTERVENANT);
        ouvrir("adm.roy", Role.ROLE_TS_ADMINISTRATION);
        ouvrir("usager.gagnon", Role.ROLE_TS_USAGER);
        ouvrir("eesad.julie", Role.ROLE_TS_PARTENAIRE);
        ouvrirUneSession = memoire.ouvrirUneSession(Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private void ouvrir(String identifiant, Role role) {
        memoire.comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, SQ_CN,
                "Compte " + identifiant, Set.of(role), EMPREINTES.calculer(MOT_DE_PASSE), false), MAINTENANT));
    }

    private OuvrirUneSession.PremiereEtape entrer(String identifiant, String motDePasse) {
        return ouvrirUneSession.executer(new OuvrirUneSession.Identifiants(identifiant, motDePasse));
    }

    private void exigerLaConnexionInstitutionnelle() {
        memoire.politique = new PolitiqueDAuthentification(true, SeuilsDeVerrouillage.PAR_DEFAUT, MINUTE, MINUTE,
                MINUTE);
    }

    private void autoriserLAccesLocal(String compte, Instant revoirAvant) {
        memoire.accesLocaux.enregistrer(new AccesLocalAutorise(SQ_CN, compte, MotifDAccesLocal.URGENCE,
                "Bris de glace", "exploitant", MAINTENANT.minus(Duration.ofDays(10)), revoirAvant));
    }

    @Nested
    @DisplayName("connexion institutionnelle obligatoire")
    class Obligatoire {

        @Test
        @DisplayName("refuse le mot de passe local au personnel, après un mot de passe juste, et le journalise")
        void refusee() {
            exigerLaConnexionInstitutionnelle();
            assertThatThrownBy(() -> entrer("inf.tremblay", MOT_DE_PASSE))
                    .isInstanceOf(ConnexionInstitutionnelleExigee.class);
            assertThat(memoire.journal.contient("REFUS|SQ-CN|inf.tremblay|connexion institutionnelle exigée")).isTrue();
        }

        @Test
        @DisplayName("un mot de passe faux reçoit le refus indifférencié : l'exigence ne se révèle pas avant")
        void motDePasseFaux() {
            exigerLaConnexionInstitutionnelle();
            assertThatThrownBy(() -> entrer("inf.tremblay", "Faux!"))
                    .isInstanceOf(AccesRefuse.class)
                    .isNotInstanceOf(ConnexionInstitutionnelleExigee.class);
        }

        @Test
        @DisplayName("l'usager, hors annuaire de l'établissement, entre toujours par mot de passe")
        void usager() {
            exigerLaConnexionInstitutionnelle();
            assertThat(entrer("usager.gagnon", MOT_DE_PASSE).session()).isNotNull();
        }

        @Test
        @DisplayName("un accès local autorisé et non échu laisse entrer, et impose le second facteur")
        void accesLocalAutorise() {
            exigerLaConnexionInstitutionnelle();
            autoriserLAccesLocal("inf.tremblay", MAINTENANT.plus(Duration.ofDays(30)));
            OuvrirUneSession.SessionOuverte session = entrer("inf.tremblay", MOT_DE_PASSE).session();
            assertThat(session.cadre().secondFacteurAEnroler()).isTrue();
        }

        @Test
        @DisplayName("un accès local échu ne dispense plus de rien")
        void accesLocalEchu() {
            exigerLaConnexionInstitutionnelle();
            autoriserLAccesLocal("inf.tremblay", MAINTENANT);
            assertThatThrownBy(() -> entrer("inf.tremblay", MOT_DE_PASSE))
                    .isInstanceOf(ConnexionInstitutionnelleExigee.class);
        }
    }

    @Nested
    @DisplayName("second facteur imposé")
    class SecondFacteurImpose {

        @Test
        @DisplayName("au compte privilégié sans facteur : la session ne sert qu'à l'enrôler")
        void privilegieSansFacteur() {
            OuvrirUneSession.SessionOuverte session = entrer("adm.roy", MOT_DE_PASSE).session();
            assertThat(session.cadre().secondFacteurAEnroler()).isTrue();
        }

        @Test
        @DisplayName("au compte privilégié qui en a un : la seconde étape est exigée, rien à enrôler ensuite")
        void privilegieAvecFacteur() {
            memoire.facteurs.enregistrer(AuthentificationEnMemoire.facteurActif("adm.roy", MAINTENANT));
            OuvrirUneSession.PremiereEtape etape = entrer("adm.roy", MOT_DE_PASSE);
            assertThat(etape.secondFacteurExige()).isTrue();
            OuvrirUneSession.SessionOuverte session = ouvrirUneSession.acheverAvecLeSecondFacteur("adm.roy",
                    codeDe(MAINTENANT, 0), false);
            assertThat(session.cadre().secondFacteurAEnroler()).isFalse();
        }

        @Test
        @DisplayName("levé en développement : le compte privilégié entre sans enrôler")
        void leveEnDeveloppement() {
            memoire.secondFacteurImpose = false;
            OuvrirUneSession session = memoire.ouvrirUneSession(Clock.fixed(MAINTENANT, ZoneOffset.UTC));
            assertThat(session.executer(new OuvrirUneSession.Identifiants("adm.roy", MOT_DE_PASSE)).session().cadre()
                    .secondFacteurAEnroler()).isFalse();
        }

        @Test
        @DisplayName("US-624 (Q16) : au partenaire externe sans facteur, la session ne sert qu'à l'enrôler")
        void partenaireSansFacteur() {
            assertThat(entrer("eesad.julie", MOT_DE_PASSE).session().cadre().secondFacteurAEnroler()).isTrue();
        }

        @Test
        @DisplayName("US-624 (Q16) : le partenaire qui a son facteur passe par la seconde étape, sans session avant")
        void partenaireAvecFacteur() {
            memoire.facteurs.enregistrer(AuthentificationEnMemoire.facteurActif("eesad.julie", MAINTENANT));
            OuvrirUneSession.PremiereEtape etape = entrer("eesad.julie", MOT_DE_PASSE);
            assertThat(etape.secondFacteurExige()).isTrue();
            assertThat(etape.session()).isNull();
            assertThat(ouvrirUneSession.acheverAvecLeSecondFacteur("eesad.julie", codeDe(MAINTENANT, 0), false).cadre()
                    .secondFacteurAEnroler()).isFalse();
        }

        @Test
        @DisplayName("pas au personnel ordinaire")
        void ordinaire() {
            assertThat(entrer("inf.tremblay", MOT_DE_PASSE).session().cadre().secondFacteurAEnroler()).isFalse();
        }
    }

    @Test
    @DisplayName("le cadre de session reprend l'inactivité et la fenêtre de réauthentification de l'établissement")
    void cadre() {
        memoire.politique = new PolitiqueDAuthentification(false, SeuilsDeVerrouillage.PAR_DEFAUT,
                Duration.ofMinutes(12), Duration.ofMinutes(7), Duration.ofMinutes(90));
        OuvrirUneSession.Cadre cadre = entrer("inf.tremblay", MOT_DE_PASSE).session().cadre();
        assertThat(cadre.inactivite()).isEqualTo(Duration.ofMinutes(12));
        assertThat(cadre.fenetreDeReauthentification()).isEqualTo(Duration.ofMinutes(7));
        assertThat(cadre.authentifieeA()).isEqualTo(MAINTENANT);
        assertThat(cadre.valableJusqua()).isNull();
        assertThat(cadre.etablissementFederation()).isNull();
        assertThat(memoire.journal.contient("REUSSITE|SQ-CN|inf.tremblay|session ouverte")).isTrue();
    }

    @Test
    @DisplayName("le verrouillage suit le seuil de l'établissement, et chaque échec est journalisé")
    void verrouillageParametre() {
        memoire.politique = new PolitiqueDAuthentification(false, new SeuilsDeVerrouillage(3, Duration.ofMinutes(45)),
                MINUTE, MINUTE, MINUTE);
        for (int essai = 0; essai < 3; essai++) {
            assertThatThrownBy(() -> entrer("inf.tremblay", "Faux!")).isInstanceOf(AccesRefuse.class);
        }
        CompteUtilisateur compte = memoire.comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow();
        assertThat(compte.verrouilleJusqua()).contains(MAINTENANT.plus(Duration.ofMinutes(45)));
        assertThatThrownBy(() -> entrer("inf.tremblay", MOT_DE_PASSE)).isInstanceOf(AccesRefuse.class);
        assertThat(memoire.journal.contient("REFUS|SQ-CN|inf.tremblay|mot de passe erroné")).isTrue();
        assertThat(memoire.journal.contient("REFUS|SQ-CN|inf.tremblay|compte désactivé ou verrouillé")).isTrue();
        // Le verrouillage est un événement à lui seul, consigné une fois — au moment où il survient.
        assertThat(memoire.journal.lignes).filteredOn(ligne -> ligne.startsWith("VERROUILLAGE|"))
                .containsExactly("VERROUILLAGE|SQ-CN|inf.tremblay|mot de passe : seuil d'échecs atteint");
    }

    @Test
    @DisplayName("un second facteur erroné est journalisé")
    void secondFacteurErrone() {
        memoire.facteurs.enregistrer(AuthentificationEnMemoire.facteurActif("inf.tremblay", MAINTENANT));
        assertThatThrownBy(() -> ouvrirUneSession.acheverAvecLeSecondFacteur("inf.tremblay", "C0", false))
                .isInstanceOf(AccesRefuse.class);
        assertThat(memoire.journal.contient("second facteur erroné")).isTrue();
    }

    @Test
    @DisplayName("le verrouillage du second facteur, puis chaque refus qui le heurte, sont journalisés (lot 11)")
    void verrouillageDuSecondFacteur() {
        memoire.facteurs.enregistrer(AuthentificationEnMemoire.facteurActif("inf.tremblay", MAINTENANT));
        for (int essai = 0; essai < SecondFacteur.ECHECS_AVANT_VERROUILLAGE; essai++) {
            assertThatThrownBy(() -> ouvrirUneSession.acheverAvecLeSecondFacteur("inf.tremblay", "C0", false))
                    .isInstanceOf(AccesRefuse.class);
        }
        assertThat(memoire.journal.contient("VERROUILLAGE|SQ-CN|inf.tremblay|second facteur : seuil d'échecs atteint"))
                .isTrue();

        assertThatThrownBy(() -> ouvrirUneSession.acheverAvecLeSecondFacteur("inf.tremblay", "C0", false))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining("quelques minutes");
        assertThat(memoire.journal.contient("REFUS|SQ-CN|inf.tremblay|second facteur verrouillé ou inactif")).isTrue();
        assertThat(memoire.journal.lignes).filteredOn(ligne -> ligne.startsWith("VERROUILLAGE|")).hasSize(1);
    }

    @Test
    @DisplayName("un compte verrouillé qui présente son second facteur est refusé, et le refus journalisé")
    void secondFacteurSurCompteVerrouille() {
        memoire.facteurs.enregistrer(AuthentificationEnMemoire.facteurActif("inf.tremblay", MAINTENANT));
        CompteUtilisateur compte = memoire.comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow();
        compte.desactiver();
        memoire.comptes.enregistrer(compte);
        assertThatThrownBy(() -> ouvrirUneSession.acheverAvecLeSecondFacteur("inf.tremblay", "C0", false))
                .isInstanceOf(AccesRefuse.class);
        assertThat(memoire.journal.contient("REFUS|SQ-CN|inf.tremblay|second facteur : compte désactivé ou verrouillé"))
                .isTrue();
    }

    @Test
    @DisplayName("un établissement suspendu ferme sa porte, et le refus est journalisé")
    void etablissementSuspendu() {
        memoire.etablissements.enregistrer(memoire.etablissements.parIdentifiant(SQ_CN).orElseThrow().suspendre());
        assertThatThrownBy(() -> entrer("inf.tremblay", MOT_DE_PASSE)).isInstanceOf(AccesRefuse.class);
        assertThat(memoire.journal.contient("établissement inactif")).isTrue();
    }

    @Nested
    @DisplayName("réauthentification avant une action sensible (18.9)")
    class Reauthentification {

        @Test
        @DisplayName("mot de passe juste : l'instant de la preuve est rendu et journalisé")
        void reussie() {
            assertThat(ouvrirUneSession.reauthentifier("inf.tremblay", MOT_DE_PASSE, null)).isEqualTo(MAINTENANT);
            assertThat(memoire.journal.contient("REUSSITE|SQ-CN|inf.tremblay|réauthentification")).isTrue();
        }

        @Test
        @DisplayName("mot de passe faux ou absent : refus, et l'échec compte au verrouillage")
        void motDePasseFaux() {
            assertThatThrownBy(() -> ouvrirUneSession.reauthentifier("inf.tremblay", "Faux!", null))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(memoire.comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow().echecsConsecutifs())
                    .isEqualTo(1);
            assertThatThrownBy(() -> ouvrirUneSession.reauthentifier("inf.tremblay", " ", null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> ouvrirUneSession.reauthentifier(null, MOT_DE_PASSE, null))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("second facteur actif : le code est exigé, et doit être juste")
        void avecSecondFacteur() {
            memoire.facteurs.enregistrer(AuthentificationEnMemoire.facteurActif("adm.roy", MAINTENANT));
            assertThatThrownBy(() -> ouvrirUneSession.reauthentifier("adm.roy", MOT_DE_PASSE, null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> ouvrirUneSession.reauthentifier("adm.roy", MOT_DE_PASSE, "C1"))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("réauthentification : second facteur erroné")).isTrue();
            assertThat(ouvrirUneSession.reauthentifier("adm.roy", MOT_DE_PASSE, " " + codeDe(MAINTENANT, 0) + " "))
                    .isEqualTo(MAINTENANT);
        }
    }
}
