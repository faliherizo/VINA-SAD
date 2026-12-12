package ca.vinaitsolution.telesoin.application.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * L'appel média entre l'équipe et l'usager.
 *
 * <p>Deux règles gouvernent tout le reste. La première : un appel vidéo <strong>entre dans le
 * domicile</strong> de la personne. Y faire entrer quelqu'un qui n'a qu'un titre de lecture — un
 * pilote clinique, par exemple — reviendrait à ouvrir sa caméra à une personne qu'il n'a jamais
 * rencontrée. Consulter et participer ne sont donc pas la même habilitation.
 *
 * <p>La seconde : un appel sans réponse est <strong>manqué</strong>, jamais terminé. Un appel
 * terminé de durée nulle est indiscernable d'une conversation très brève, et l'on perdrait le
 * signal le plus utile d'un télésuivi — un usager devenu injoignable.
 */
@DisplayName("Appel média")
class PasserUnAppelTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Appels appels;
    private DepotsEnMemoire.Consentements consentements;
    private ReferentielsDEssai referentiels;
    private PasserUnAppel passer;

    /** Natures d'appel semées comme en production, lues par leur identifiant. */
    private UUID suiviProgramme;
    private UUID demandeDeLUsager;

    @BeforeEach
    void preparer() {
        appels = new DepotsEnMemoire.Appels();
        consentements = new DepotsEnMemoire.Consentements();
        referentiels = new ReferentielsDEssai();
        suiviProgramme = nature("SUIVI_PROGRAMME");
        demandeDeLUsager = nature("DEMANDE_DE_LUSAGER");
        passer = new PasserUnAppel(sources(), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private PasserUnAppel.Sources sources() {
        return new PasserUnAppel.Sources(appels,
                PorteesDEssai.duDossier(consentements, Clock.fixed(MAINTENANT, ZoneOffset.UTC)),
                new DepotsEnMemoire.JetonsMedia(),
                referentiels.consultation());
    }

    private UUID nature(String code) {
        return referentiels.valeur(CAPITALE, SessionAppel.REFERENTIEL_DE_LA_NATURE, code);
    }

    private ContexteAutorisation contexte(String identifiant, IdentifiantEtablissement etablissement,
                                          Role... roles) {
        return new ContexteAutorisation(identifiant, etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation intervenante() {
        return contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);
    }

    private ContexteAutorisation usagerLuiMeme() {
        return contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);
    }

    private PasserUnAppel.VueAppel vueDe(String identifiant) {
        return passer.historique(intervenante(), USAGER, Pagination.premiere()).elements().stream()
                .filter(vue -> vue.identifiant().equals(identifiant))
                .findFirst().orElseThrow();
    }

    private String etatDe(String identifiant) {
        return vueDe(identifiant).etat();
    }

    private String ouvrirUnSuivi() {
        return passer.ouvrir(intervenante(), USAGER, suiviProgramme, true, null)
                .appel().identifiant();
    }

    @Nested
    @DisplayName("Ouverture")
    class Ouverture {

        @Test
        @DisplayName("l'équipe ouvre un suivi programmé et reçoit un jeton publiant")
        void ouvrirUnSuiviProgramme() {
            PasserUnAppel.AccesAUnAppel acces = passer.ouvrir(intervenante(), USAGER,
                    suiviProgramme, true, null);

            assertThat(acces.appel().usager()).isEqualTo(USAGER.toString());
            assertThat(acces.appel().nature()).isEqualTo(suiviProgramme.toString());
            assertThat(acces.appel().avecVideo()).isTrue();
            assertThat(acces.jeton().peutPublier())
                    .as("celui qui ouvre l'appel parle : un jeton en lecture seule ferait un appelant muet")
                    .isTrue();
            assertThat(acces.jeton().estValideA(MAINTENANT)).isTrue();
        }

        @Test
        @DisplayName("un usager ne programme pas un suivi : il demande à être rappelé")
        void lUsagerNOuvrePasUnSuiviProgramme() {
            /*
             * Sans cette distinction, chaque appel entrant deviendrait une consultation planifiée
             * dans les statistiques — et l'on ne saurait plus lesquelles l'équipe a réellement
             * décidées.
             */
            assertThatThrownBy(() -> passer.ouvrir(usagerLuiMeme(), USAGER,
                    suiviProgramme, true, null))
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("demander à être rappelé");
        }

        @Test
        @DisplayName("un usager ouvre un appel de sa propre initiative")
        void lUsagerDemandeUnAppel() {
            PasserUnAppel.AccesAUnAppel acces = passer.ouvrir(usagerLuiMeme(), USAGER,
                    demandeDeLUsager, false, null);

            assertThat(acces.appel().nature()).isEqualTo(demandeDeLUsager.toString());
            assertThat(acces.appel().avecVideo()).isFalse();
        }

        @Test
        @DisplayName("un pilote clinique n'entre pas dans le domicile de l'usager")
        void lePiloteNEntrePas() {
            // Il lit les dossiers pour régler les protocoles ; il n'a jamais rencontré la personne.
            assertThatThrownBy(() -> passer.ouvrir(
                    contexte("pilote.clinique", CAPITALE, Role.ROLE_TS_PILOTAGE), USAGER,
                    suiviProgramme, true, null))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un proche consentant participe ; sans consentement, il est refusé")
        void leProcheAidant() {
            ContexteAutorisation proche = contexte("proche.1", CAPITALE, Role.ROLE_TS_PROCHE);

            assertThatThrownBy(() -> passer.ouvrir(proche, USAGER,
                    demandeDeLUsager, true, null))
                    .isInstanceOf(AccesRefuse.class);

            consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            new PorteeConsentement(true, true, true)),
                    MAINTENANT.minus(Duration.ofDays(1)), "inf.tremblay"));

            assertThat(passer.ouvrir(proche, USAGER, demandeDeLUsager, true, null)
                    .appel()).isNotNull();
        }

        @Test
        @DisplayName("la vue porte l'identifiant de la nature et son libellé, lu dans le référentiel")
        void libelleDuReferentiel() {
            PasserUnAppel.VueAppel vue = passer.ouvrir(intervenante(), USAGER, suiviProgramme, true, null)
                    .appel();

            assertThat(vue.libelleNature()).isEqualTo("Suivi programmé");
        }

        @Test
        @DisplayName("une nature créée par l'établissement et ouverte à l'usager se laisse ouvrir par lui")
        void natureDeLEtablissementOuverteALUsager() {
            UUID rappelDuProche = referentiels.ajouter(CAPITALE, SessionAppel.REFERENTIEL_DE_LA_NATURE,
                    "RAPPEL_DU_PROCHE", Map.of(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, "false"));

            assertThat(passer.ouvrir(usagerLuiMeme(), USAGER, rappelDuProche, false, null).appel()
                    .libelleNature()).isEqualTo("RAPPEL_DU_PROCHE");
        }

        @Test
        @DisplayName("une nature créée sans se prononcer reste réservée à l'équipe : le défaut ne s'ouvre pas à l'usager")
        void natureDeLEtablissementReserveeParDefaut() {
            UUID bilan = referentiels.ajouter(CAPITALE, SessionAppel.REFERENTIEL_DE_LA_NATURE,
                    "BILAN_TRIMESTRIEL", Map.of());

            assertThatThrownBy(() -> passer.ouvrir(usagerLuiMeme(), USAGER, bilan, false, null))
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("BILAN_TRIMESTRIEL");
            assertThat(passer.ouvrir(intervenante(), USAGER, bilan, false, null).appel()).isNotNull();
        }

        @Test
        @DisplayName("une nature désactivée ne se choisit plus, mais les appels passés la relisent")
        void natureDesactivee() {
            String ancien = ouvrirUnSuivi();
            referentiels.desactiver(CAPITALE, SessionAppel.REFERENTIEL_DE_LA_NATURE, suiviProgramme);

            assertThatThrownBy(() -> passer.ouvrir(intervenante(), USAGER, suiviProgramme, true, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("désactivée");
            assertThat(vueDe(ancien).libelleNature()).isEqualTo("Suivi programmé");
        }

        @Test
        @DisplayName("une nature est obligatoire")
        void natureObligatoire() {
            assertThatThrownBy(() -> passer.ouvrir(intervenante(), USAGER, null, true, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Déroulement")
    class Deroulement {

        @Test
        @DisplayName("rejoindre rend un jeton neuf à chaque entrée")
        void rejoindre() {
            /*
             * Le jeton a une durée de vie courte. Le mettre en cache côté client donnerait un droit
             * d'entrée dans une salle dont on est déjà sorti.
             */
            String appel = ouvrirUnSuivi();

            PasserUnAppel.AccesAUnAppel premier = passer.rejoindre(usagerLuiMeme(), appel);
            PasserUnAppel.AccesAUnAppel second = passer.rejoindre(usagerLuiMeme(), appel);

            assertThat(premier.jeton().jeton()).isNotBlank();
            assertThat(second.jeton().jeton()).isNotBlank();
            assertThat(second.appel().identifiant()).isEqualTo(appel);
        }

        @Test
        @DisplayName("chaque clôture laisse l'appel dans l'état qui lui correspond")
        void cloturesManuelles() {
            /*
             * Compter les appels ne suffit pas : c'est l'état final qui distingue une conversation
             * qui a eu lieu d'un appel manqué, et c'est sur cette distinction que se lit
             * l'injoignabilité d'un usager. Chaque geste est donc vérifié par son état.
             */
            String termine = ouvrirUnSuivi();
            passer.rejoindre(usagerLuiMeme(), termine);
            passer.terminer(intervenante(), termine);
            assertThat(etatDe(termine)).isEqualTo("TERMINE");
            assertThat(vueDe(termine).termineA()).isEqualTo(MAINTENANT);
            assertThat(vueDe(termine).dureeSecondes()).isNotNull();

            String quitte = ouvrirUnSuivi();
            passer.rejoindre(usagerLuiMeme(), quitte);
            passer.quitter(usagerLuiMeme(), quitte);
            assertThat(vueDe(quitte).participants())
                    .as("quitter retire le participant, sans clore l'appel pour les autres")
                    .doesNotContain(USAGER.toString());

            String annule = ouvrirUnSuivi();
            passer.annuler(intervenante(), annule);
            assertThat(etatDe(annule)).isEqualTo("ANNULE");

            String manque = ouvrirUnSuivi();
            PasserUnAppel apresLaSonnerie = new PasserUnAppel(sources(), Clock.fixed(MAINTENANT.plus(Duration.ofMinutes(3)), ZoneOffset.UTC));
            // Le constat d'un appel manqué n'est plus un geste : seul le balayage du serveur le pose.
            apresLaSonnerie.cloreLesAppelsSansReponse();
            assertThat(etatDe(manque)).isEqualTo("MANQUE");
        }

        @Test
        @DisplayName("US-633 : l'usager refuse l'appel qui sonne — « Refusé », et la vue rendue le dit aux autres")
        void refus() {
            String appel = ouvrirUnSuivi();

            PasserUnAppel.VueAppel vue = passer.refuser(usagerLuiMeme(), appel);

            assertThat(vue.etat()).isEqualTo("REFUSE");
            assertThat(vue.libelleEtat()).isEqualTo("Refusé");
            assertThat(etatDe(appel)).isEqualTo("REFUSE");
            assertThat(passer.appelsOuvertsDe(usagerLuiMeme(), USAGER)).isEmpty();
        }

        @Test
        @DisplayName("US-633 : l'appelante qui raccroche pendant la sonnerie annule l'appel — le téléphone cesse de sonner")
        void raccrocherPendantLaSonnerie() {
            String appel = ouvrirUnSuivi();

            assertThat(passer.terminer(intervenante(), appel).etat()).isEqualTo("ANNULE");
            assertThat(passer.appelsOuvertsDe(usagerLuiMeme(), USAGER)).isEmpty();
        }

        @Test
        @DisplayName("US-633 : chaque clôture rend la vue de l'appel, pour être annoncée aux autres participants")
        void cloturesRendentLaVue() {
            String termine = ouvrirUnSuivi();
            passer.rejoindre(usagerLuiMeme(), termine);
            assertThat(passer.terminer(usagerLuiMeme(), termine).etat()).isEqualTo("TERMINE");

            String quitte = ouvrirUnSuivi();
            assertThat(passer.quitter(intervenante(), quitte).etat())
                    .as("l'appelant qui repart d'un appel que personne n'a rejoint l'annule").isEqualTo("ANNULE");

            String annule = ouvrirUnSuivi();
            assertThat(passer.annuler(intervenante(), annule).identifiant()).isEqualTo(annule);
        }

        @Test
        @DisplayName("US-633 : hors de la portée du dossier, nul ne termine, n'annule, ne quitte ni ne refuse l'appel")
        void gestesHorsPortee() {
            String appel = ouvrirUnSuivi();
            ContexteAutorisation procheSansConsentement = contexte("proche.1", CAPITALE, Role.ROLE_TS_PROCHE);
            ContexteAutorisation pilote = contexte("pilote.clinique", CAPITALE, Role.ROLE_TS_PILOTAGE);

            for (ContexteAutorisation etranger : List.of(procheSansConsentement, pilote)) {
                assertThatThrownBy(() -> passer.terminer(etranger, appel)).isInstanceOf(AccesRefuse.class);
                assertThatThrownBy(() -> passer.annuler(etranger, appel)).isInstanceOf(AccesRefuse.class);
                assertThatThrownBy(() -> passer.quitter(etranger, appel)).isInstanceOf(AccesRefuse.class);
                assertThatThrownBy(() -> passer.refuser(etranger, appel)).isInstanceOf(AccesRefuse.class);
            }
            assertThat(etatDe(appel)).as("l'appel n'en est pas affecté").isEqualTo("OUVERT");
        }

        @Test
        @DisplayName("rejoindre inscrit le participant et fait passer l'appel en conversation")
        void rejoindreChangeLEtat() {
            String appel = ouvrirUnSuivi();

            passer.rejoindre(usagerLuiMeme(), appel);

            PasserUnAppel.VueAppel vue = vueDe(appel);
            assertThat(vue.etat()).isEqualTo("EN_COURS");
            assertThat(vue.participants()).contains(USAGER.toString());
            assertThat(vue.libelleEtat()).isNotBlank();
            assertThat(vue.libelleNature()).isNotBlank();
            assertThat(vue.enregistre())
                    .as("aucun appel n'est enregistré, et l'écran doit pouvoir le dire")
                    .isFalse();
        }

        @Test
        @DisplayName("seuls les états non terminaux sont joignables")
        void etatsJoignables() {
            for (EtatAppel etat : EtatAppel.values()) {
                assertThat(PasserUnAppel.estJoignable(etat))
                        .as("joignable ? %s", etat)
                        .isEqualTo(!etat.estTerminal());
            }
        }

        @Test
        @DisplayName("un appel inconnu, mal formé, ou d'ailleurs, est introuvable")
        void appelIntrouvable() {
            String appel = ouvrirUnSuivi();

            assertThatThrownBy(() -> passer.terminer(intervenante(), "pas-un-uuid"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> passer.terminer(intervenante(),
                    UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> passer.terminer(
                    contexte("inf.autre", ABITIBI, Role.ROLE_TS_INTERVENANT), appel))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Ce que l'usager peut rejoindre en ce moment")
    class AppelsRejoignables {

        @Test
        @DisplayName("un appel encore dans son délai de réponse est proposé")
        void appelFrais() {
            ouvrirUnSuivi();

            assertThat(passer.appelsOuvertsDe(usagerLuiMeme(), USAGER)).hasSize(1);
        }

        @Test
        @DisplayName("un appel périmé n'est plus proposé, même s'il n'a pas été clos")
        void appelPerime() {
            /*
             * Un appel ouvert n'est refermé par personne quand l'appelant ferme simplement son
             * onglet. Sans ce filtre, l'usager répond à un appel périmé, entre dans une salle vide,
             * et l'appel réellement en cours reste sans réponse.
             */
            ouvrirUnSuivi();
            PasserUnAppel plusTard = new PasserUnAppel(sources(), Clock.fixed(MAINTENANT.plus(Duration.ofHours(2)), ZoneOffset.UTC));

            assertThat(plusTard.appelsOuvertsDe(usagerLuiMeme(), USAGER)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Balayages d'exploitation")
    class Balayages {

        @Test
        @DisplayName("un appel sans réponse est marqué manqué, non terminé")
        void cloreLesAppelsSansReponse() {
            /*
             * Un appel terminé de durée nulle est indiscernable d'une conversation très brève. Les
             * confondre effacerait le signal d'un usager devenu injoignable — celui qui compte le
             * plus dans un télésuivi.
             */
            ouvrirUnSuivi();
            PasserUnAppel plusTard = new PasserUnAppel(sources(), Clock.fixed(MAINTENANT.plus(Duration.ofHours(2)), ZoneOffset.UTC));

            assertThat(plusTard.cloreLesAppelsSansReponse()).isEqualTo(1);
            assertThat(plusTard.compteurs(intervenante(), 30).manques()).isEqualTo(1);
            assertThat(plusTard.cloreLesAppelsSansReponse())
                    .as("le second passage ne trouve plus rien à clore")
                    .isZero();
        }

        @Test
        @DisplayName("une conversation abandonnée est terminée, non marquée manquée")
        void cloreLesConversationsAbandonnees() {
            // Quelqu'un a décroché : la conversation a eu lieu. La compter comme manquée
            // fabriquerait un signal d'injoignabilité à partir d'un appel qui a abouti.
            String appel = ouvrirUnSuivi();
            passer.rejoindre(usagerLuiMeme(), appel);
            PasserUnAppel bienPlusTard = new PasserUnAppel(sources(), Clock.fixed(MAINTENANT.plus(Duration.ofHours(12)), ZoneOffset.UTC));

            assertThat(bienPlusTard.cloreLesConversationsAbandonnees()).isEqualTo(1);
            assertThat(bienPlusTard.compteurs(intervenante(), 30).manques())
                    .as("elle n'est pas comptée parmi les appels manqués")
                    .isZero();
            assertThat(bienPlusTard.cloreLesConversationsAbandonnees())
                    .as("le second passage ne trouve plus rien : la clôture a bien été écrite")
                    .isZero();
        }

        @Test
        @DisplayName("un balayage qui ne trouve rien ne touche à rien")
        void balayageSansRien() {
            // Le compte rendu part au journal d'exploitation. Un balayage qui rendrait un nombre
            // arbitraire ferait croire à une activité de clôture qui n'a pas eu lieu.
            assertThat(passer.cloreLesAppelsSansReponse()).isZero();
            assertThat(passer.cloreLesConversationsAbandonnees()).isZero();
        }

        @Test
        @DisplayName("l'état écrit est celui que le balayage annonce, relu depuis le dépôt")
        void etatsEcritsEtRelus() {
            /*
             * Les deux balayages ferment des appels que personne n'a fermés, mais ils n'en disent
             * pas la même chose : « manqué » signale une personne injoignable, « terminé » une
             * conversation qui a eu lieu. Relire l'état après coup est la seule façon de vérifier
             * que la distinction a survécu à l'écriture.
             */
            ouvrirUnSuivi();
            PasserUnAppel plusTard = new PasserUnAppel(sources(), Clock.fixed(MAINTENANT.plus(Duration.ofHours(2)), ZoneOffset.UTC));
            plusTard.cloreLesAppelsSansReponse();

            assertThat(plusTard.historique(intervenante(), USAGER, Pagination.premiere()).elements())
                    .singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.etat()).isEqualTo(EtatAppel.MANQUE.name());
                        assertThat(vue.termineA()).isNotNull();
                    });
        }
    }

    @Nested
    @DisplayName("Historique et compteurs")
    class HistoriqueEtCompteurs {

        @Test
        @DisplayName("l'historique s'ouvre à qui peut consulter le dossier")
        void historique() {
            ouvrirUnSuivi();

            assertThat(passer.historique(intervenante(), USAGER, Pagination.premiere())
                    .elements()).hasSize(1);
            assertThat(passer.historique(usagerLuiMeme(), USAGER, Pagination.premiere())
                    .elements()).hasSize(1);
            assertThatThrownBy(() -> passer.historique(contexte("curieux", CAPITALE), USAGER,
                    Pagination.premiere()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("les compteurs s'ouvrent aussi à l'évaluation, qui ne rejoint aucun appel")
        void compteurs() {
            ouvrirUnSuivi();

            for (Role role : List.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                    Role.ROLE_TS_EXTRACTION)) {
                assertThat(passer.compteurs(contexte("compte", CAPITALE, role), 30).ouverts())
                        .as("compteurs pour %s", role).isEqualTo(1);
            }
            assertThatThrownBy(() -> passer.compteurs(contexte("curieux", CAPITALE), 30))
                    .isInstanceOf(AccesRefuse.class);
        }
    }
}
