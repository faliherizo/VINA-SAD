package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.doubles.IncompatibilitesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ContratsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.identite.CompteDUsagerParInvitation;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantIndisponible;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Ouverture de session et administration des comptes.
 *
 * <p>Ce que ces essais protègent, et qui ne se rattrape pas :
 *
 * <ul>
 *   <li><strong>l'établissement vient du compte</strong>, jamais de l'appelant. C'est la porte que
 *       l'authentification ferme : il suffisait auparavant de changer un en-tête pour lire les
 *       dossiers d'un autre établissement ;</li>
 *   <li><strong>tous les refus se ressemblent</strong>. Distinguer « ce compte n'existe pas » de
 *       « ce mot de passe est faux » offrirait la liste des comptes à qui essaie ;</li>
 *   <li><strong>un administrateur n'agit que chez lui.</strong> Le port des comptes ignore le
 *       cloisonnement — il le doit, l'authentification précède le contexte — et la règle se pose
 *       donc dans le cas d'utilisation.</li>
 * </ul>
 */
@DisplayName("Identité")
class IdentiteTest {

    private static final IdentifiantEtablissement SQ_CN =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement SQ_AT =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2026-08-19T12:00:00Z");
    private static final String MOT_DE_PASSE = "MotDePasseAssezLong!";

    private ComptesEnMemoire comptes;
    private EtablissementsEnMemoire etablissements;
    private OuvrirUneSession ouvrirUneSession;
    private AuthentificationEnMemoire authentification;
    private GererLesComptes gererLesComptes;

    /** Empreinte d'essai : lisible, déterministe, et sans rapport avec BCrypt — inutile ici. */
    private static final EmpreinteMotDePasse EMPREINTES = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String motDePasseEnClair) {
            return "empreinte:" + motDePasseEnClair;
        }

        @Override
        public boolean correspond(String motDePasseEnClair, String empreinte) {
            return empreinte != null && empreinte.equals("empreinte:" + motDePasseEnClair);
        }
    };

    /** Dépôt d'essai : aucun second facteur inscrit, ce qui est le cas de la plupart des comptes. */
    private static final class SecondsFacteursEnMemoire implements DepotSecondsFacteurs {
        private final Map<String, SecondFacteur> parCompte = new HashMap<>();

        @Override
        public Optional<SecondFacteur> parCompte(String identifiantCompte) {
            return Optional.ofNullable(parCompte.get(identifiantCompte));
        }

        @Override
        public void enregistrer(SecondFacteur facteur) {
            parCompte.put(facteur.identifiantCompte(), facteur);
        }

        @Override
        public void retirer(String identifiantCompte) {
            parCompte.remove(identifiantCompte);
        }
    }

    private SecondsFacteursEnMemoire facteurs;

    /** Calcul d'essai : le code est le numéro de pas, ce qui rend chaque tranche reconnaissable. */
    private static final CalculTotp CALCUL = (secret, pas) -> "C" + pas;

    @BeforeEach
    void preparer() {
        facteurs = new SecondsFacteursEnMemoire();
        comptes = new ComptesEnMemoire();
        etablissements = new EtablissementsEnMemoire();
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);

        etablissements.enregistrer(Etablissement.inscrire(SQ_CN, "Capitale-Nationale", "essai", MAINTENANT));
        etablissements.enregistrer(Etablissement.inscrire(SQ_AT, "Abitibi-Témiscamingue", "essai", MAINTENANT));

        authentification = new AuthentificationEnMemoire();
        ouvrirUneSession = new OuvrirUneSession(facteurs, CALCUL, comptes, etablissements,
                EMPREINTES, authentification.encadrement(horloge));
        gererLesComptes = new GererLesComptes(comptes, EMPREINTES,
                new ReglesDesComptes(new PolitiqueDesMotsDePasse(new ParametresDEssai().lecture(), EMPREINTES),
                        new PlafondDesLicences(new ContratsEnMemoire(), new ContratsEnMemoire()),
                        new CumulDesRolesDeDepart(new ChargementDesRoles(List.of(),
                                new RolesEnMemoire(), UUID::randomUUID,
                                horloge), new IncompatibilitesEnMemoire())),
                horloge);

        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                "inf.tremblay", null, SQ_CN, "Julie Tremblay",
                EnumSet.of(Role.ROLE_TS_INTERVENANT), EMPREINTES.calculer(MOT_DE_PASSE), false),
                MAINTENANT));
    }

    private static ContexteAutorisation contexte(String utilisateur,
                                                 IdentifiantEtablissement etablissement,
                                                 Role... roles) {
        return new ContexteAutorisation(utilisateur, etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.of(roles[0], roles));
    }

    @Nested
    @DisplayName("Ouverture de session")
    class Ouverture {

        @Test
        @DisplayName("rend l'établissement du compte, que personne ne choisit")
        void ouvertureReussie() {
            var etape = ouvrirUneSession.executer(
                    new OuvrirUneSession.Identifiants("inf.tremblay", MOT_DE_PASSE));

            // Sans second facteur inscrit, la première étape ouvre pour de bon.
            assertThat(etape.secondFacteurExige()).isFalse();
            var session = etape.session();
            assertThat(session.identifiant()).isEqualTo("inf.tremblay");
            assertThat(session.etablissement()).isEqualTo("SQ-CN");
            assertThat(session.nomEtablissement()).isEqualTo("Capitale-Nationale");
            assertThat(session.roles()).containsExactly("ROLE_TS_INTERVENANT");
        }

        @Test
        @DisplayName("la connexion est consignée sur le compte, et remet le compteur d'échecs à zéro")
        void connexionConsignee() {
            /*
             * Deux effets d'une même écriture. La dernière connexion sert au décompte des licences
             * — un poste sans connexion récente est un poste rendable — et le compteur d'échecs
             * doit retomber : sans cela, quatre erreurs de frappe étalées sur quatre mois
             * finiraient par verrouiller un compte au cinquième essai, des semaines après.
             */
            comptes.parIdentifiantDeConnexion("inf.tremblay").ifPresent(compte ->
                    assertThat(compte.derniereConnexion()).as("aucune connexion au départ").isEmpty());

            ouvrirUneSession.executer(new OuvrirUneSession.Identifiants("inf.tremblay", MOT_DE_PASSE));

            assertThat(comptes.parIdentifiantDeConnexion("inf.tremblay")).hasValueSatisfying(compte -> {
                assertThat(compte.derniereConnexion()).contains(MAINTENANT);
                assertThat(compte.echecsConsecutifs()).isZero();
            });
        }

        @Test
        @DisplayName("compte inconnu, mot de passe faux, saisie vide : le même refus")
        void refusIndistinct() {
            List<String> messages = new ArrayList<>();
            for (OuvrirUneSession.Identifiants essai : List.of(
                    new OuvrirUneSession.Identifiants("personne", MOT_DE_PASSE),
                    new OuvrirUneSession.Identifiants("inf.tremblay", "MauvaisMotDePasse!"),
                    new OuvrirUneSession.Identifiants("inf.tremblay", " "))) {
                assertThatThrownBy(() -> ouvrirUneSession.executer(essai))
                        .isInstanceOf(AccesRefuse.class)
                        .satisfies(refus -> messages.add(refus.getMessage()));
            }
            assertThat(messages).hasSize(3).containsOnly(messages.getFirst());
        }

        /**
         * US-648 — le délai de réponse ne doit pas dire si le compte existe : un identifiant inconnu fait le travail
         * d'une empreinte, une seule fois, au coût du port, comme un mot de passe faux fait une comparaison. L'ancienne
         * empreinte leurre, figée à un coût inférieur, répondait quatre fois plus vite.
         */
        @Test
        @DisplayName("US-648 : compte inconnu et mot de passe faux font le même travail d'empreinte, une fois chacun")
        void memeTravailDEmpreinte() {
            List<String> travail = new ArrayList<>();
            EmpreinteMotDePasse comptees = new EmpreinteMotDePasse() {
                @Override
                public String calculer(String motDePasseEnClair) {
                    travail.add("calcul");
                    return EMPREINTES.calculer(motDePasseEnClair);
                }

                @Override
                public boolean correspond(String motDePasseEnClair, String empreinte) {
                    travail.add("comparaison");
                    return EMPREINTES.correspond(motDePasseEnClair, empreinte);
                }
            };
            OuvrirUneSession session = new OuvrirUneSession(facteurs, CALCUL, comptes, etablissements, comptees,
                    authentification.encadrement(Clock.fixed(MAINTENANT, ZoneOffset.UTC)));

            assertThatThrownBy(() -> session.executer(new OuvrirUneSession.Identifiants("personne", "Faux!")))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(travail).containsExactly("calcul");
            travail.clear();
            assertThatThrownBy(() -> session.executer(new OuvrirUneSession.Identifiants("inf.tremblay", "Faux!")))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(travail).containsExactly("comparaison");
        }

        @Test
        @DisplayName("se verrouille après cinq échecs, puis refuse le bon mot de passe")
        void verrouillage() {
            for (int essai = 0; essai < CompteUtilisateur.ECHECS_AVANT_VERROUILLAGE; essai++) {
                assertThatThrownBy(() -> ouvrirUneSession.executer(
                        new OuvrirUneSession.Identifiants("inf.tremblay", "Faux!")))
                        .isInstanceOf(AccesRefuse.class);
            }

            // Le bon mot de passe ne rouvre pas un compte verrouillé : sans cela, le verrou se
            // contourne en attendant qu'il expire pendant qu'on continue d'essayer.
            assertThatThrownBy(() -> ouvrirUneSession.executer(
                    new OuvrirUneSession.Identifiants("inf.tremblay", MOT_DE_PASSE)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un établissement suspendu n'ouvre plus de session, sans perdre ses données")
        void etablissementSuspendu() {
            etablissements.enregistrer(etablissements.parIdentifiant(SQ_CN).orElseThrow().suspendre());

            assertThatThrownBy(() -> ouvrirUneSession.executer(
                    new OuvrirUneSession.Identifiants("inf.tremblay", MOT_DE_PASSE)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un établissement absent de l'inventaire refuse, plutôt que d'échouer")
        void etablissementInconnu() {
            comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "orphelin", null, new IdentifiantEtablissement("SQ-INCONNU"), "Orphelin",
                    EnumSet.of(Role.ROLE_TS_USAGER), EMPREINTES.calculer(MOT_DE_PASSE), false),
                    MAINTENANT));

            assertThatThrownBy(() -> ouvrirUneSession.executer(
                    new OuvrirUneSession.Identifiants("orphelin", MOT_DE_PASSE)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("des identifiants absents refusent sans lever d'erreur technique")
        void identifiantsAbsents() {
            assertThatThrownBy(() -> ouvrirUneSession.executer(null))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Administration des comptes")
    class Administration {

        private ContexteAutorisation administrateur() {
            return contexte("admin.capitale", SQ_CN, Role.ROLE_TS_ADMINISTRATION);
        }

        @Test
        @DisplayName("le compte créé prend l'établissement de l'administrateur, non celui demandé")
        void etablissementImpose() {
            var cree = gererLesComptes.creer(administrateur(), new GererLesComptes.Creation(
                    "nouvel.agent", "Nouvel agent", Set.of("ROLE_TS_INSCRIPTION"), MOT_DE_PASSE));

            assertThat(cree.etablissement()).isEqualTo("SQ-CN");
            // Un mot de passe distribué par l'administrateur est connu de deux personnes.
            assertThat(cree.motDePasseAChanger()).isTrue();
            assertThat(cree.roles()).containsExactly("ROLE_TS_INSCRIPTION");
        }

        @Test
        @DisplayName("une administration n'accorde pas le rôle d'exploitant de la plateforme")
        void refuseDAccorderLExploitation() {
            /*
             * C'est le chemin d'élévation qu'il fallait fermer. Sans cette borne, une
             * administration ouvrait un compte porteur du rôle d'exploitant, s'y connectait, et
             * disposait du registre de *tous* les établissements. Le cloisonnement ne tenait plus
             * à une règle mais à la discrétion de chaque administrateur local — c'est-à-dire à
             * rien.
             */
            assertThatThrownBy(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation("faux.exploitant", "Élévation",
                            Set.of("ROLE_TS_SUPER_ADMIN"), MOT_DE_PASSE)))
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("exploitant de la plateforme");

            // Y compris glissé au milieu de rôles légitimes.
            assertThatThrownBy(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation("faux.agent", "Élévation discrète",
                            Set.of("ROLE_TS_INSCRIPTION", "ROLE_TS_SUPER_ADMIN"), MOT_DE_PASSE)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("une administration n'ouvre pas le compte d'un usager : il s'ouvre par invitation (US-641)")
        void refuseLeCompteDUnUsager() {
            /*
             * L'usager est reconnu titulaire de son dossier par l'UUID de sa fiche, que cet écran ne
             * connaît pas : le compte s'ouvrirait, se connecterait, et n'atteindrait aucun dossier
             * (ADR-0244). Seul ou parmi d'autres rôles, le refus tient, et rien n'est enregistré.
             */
            assertThatThrownBy(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation("louise.ecran", "Louise", Set.of("ROLE_TS_USAGER"),
                            MOT_DE_PASSE)))
                    .isInstanceOf(CompteDUsagerParInvitation.class)
                    .hasMessageContaining("invitation à usage unique");
            assertThatThrownBy(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation("louise.melee", "Louise",
                            Set.of("ROLE_TS_PROCHE", "role_ts_usager"), MOT_DE_PASSE)))
                    .isInstanceOf(CompteDUsagerParInvitation.class);

            assertThat(gererLesComptes.lister(administrateur()))
                    .extracting(GererLesComptes.VueCompte::identifiant)
                    .doesNotContain("louise.ecran", "louise.melee");
        }

        @Test
        @DisplayName("le rôle d'exploitant reste un refus d'accès, même demandé avec celui d'usager")
        void lExploitationPrimeSurLUsager() {
            assertThatThrownBy(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation("double.refus", "Élévation",
                            Set.of("ROLE_TS_USAGER", "ROLE_TS_SUPER_ADMIN"), MOT_DE_PASSE)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("elle ouvre le compte d'un proche aidant : son compte est son identité")
        void accordeLeCompteDUnProche() {
            /*
             * Le consentement de l'usager désigne le proche par l'identifiant de son compte
             * (AccesAuDossier) : les deux identités confondues sont ici justes.
             */
            var cree = gererLesComptes.creer(administrateur(), new GererLesComptes.Creation(
                    "proche.gagnon", "Marc Gagnon", Set.of("ROLE_TS_PROCHE"), MOT_DE_PASSE));

            assertThat(cree.roles()).containsExactly("ROLE_TS_PROCHE");
            assertThat(comptes.parIdentifiantDeConnexion("proche.gagnon").orElseThrow().identifiantMetier())
                    .isEqualTo("proche.gagnon");
        }

        @Test
        @DisplayName("elle accorde en revanche les rôles cliniques : c'est son métier")
        void accordeLesRolesCliniques() {
            /*
             * Le lui interdire obligerait à faire créer les comptes d'infirmières par une
             * infirmière. La protection n'est pas là : elle est qu'une administration ne *porte*
             * aucun rôle clinique, et ne peut donc rien lire de ce qu'elle ouvre.
             */
            var cree = gererLesComptes.creer(administrateur(), new GererLesComptes.Creation(
                    "inf.nouvelle", "Nouvelle infirmière", Set.of("ROLE_TS_INTERVENANT"),
                    MOT_DE_PASSE));

            assertThat(cree.roles()).containsExactly("ROLE_TS_INTERVENANT");
        }

        @Test
        @DisplayName("désactiver, réactiver et lister : l'état suit, et se relit")
        void cycleDeVieDUnCompte() {
            /*
             * Ce sont les gestes par lesquels un établissement retire un accès. Un compte
             * désactivé qui continuerait d'ouvrir des sessions serait un départ non traité — le
             * cas le plus courant de fuite d'accès, et le moins visible.
             */
            gererLesComptes.creer(administrateur(), new GererLesComptes.Creation(
                    "agent.partant", "Agent partant", Set.of("ROLE_TS_INSCRIPTION"), MOT_DE_PASSE));

            gererLesComptes.desactiver(administrateur(), "agent.partant");
            assertThat(vue("agent.partant").actif()).isFalse();

            gererLesComptes.reactiver(administrateur(), "agent.partant");
            assertThat(vue("agent.partant").actif()).isTrue();
            assertThat(vue("agent.partant").nomAffichage()).isEqualTo("Agent partant");
            assertThat(vue("agent.partant").etablissement()).isEqualTo("SQ-CN");
        }

        @Test
        @DisplayName("chacun change le sien : l'ancien est exigé, et le nouveau doit différer")
        void changerSonMotDePasse() {
            gererLesComptes.creer(administrateur(), new GererLesComptes.Creation(
                    "agent.zele", "Agent", Set.of("ROLE_TS_INSCRIPTION"), MOT_DE_PASSE));
            ContexteAutorisation agent = contexte("agent.zele", SQ_CN, Role.ROLE_TS_INSCRIPTION);

            assertThatThrownBy(() -> gererLesComptes.changerSonMotDePasse(agent,
                    "MauvaisAncienMot!", "UnAutreMotDePasse!"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gererLesComptes.changerSonMotDePasse(agent, MOT_DE_PASSE,
                    MOT_DE_PASSE))
                    .as("le remplacer par lui-même n'aurait aucun effet")
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gererLesComptes.changerSonMotDePasse(agent, MOT_DE_PASSE,
                    "court"))
                    .isInstanceOf(RegleMetierViolee.class);

            gererLesComptes.changerSonMotDePasse(agent, MOT_DE_PASSE, "UnAutreMotDePasse!");
            assertThat(vue("agent.zele").motDePasseAChanger()).isFalse();
        }

        @Test
        @DisplayName("un mot de passe de douze caractères passe : la borne est un minimum")
        void borneDuMotDePasse() {
            gererLesComptes.creer(administrateur(), new GererLesComptes.Creation(
                    "agent.limite", "Agent", Set.of("ROLE_TS_INSCRIPTION"), "AbcdefghijK1"));

            assertThatThrownBy(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation("agent.court", "Agent",
                            Set.of("ROLE_TS_INSCRIPTION"), "AbcdefghijK")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("chaque geste d'administration refuse un compte qui n'administre pas")
        void chaquePorteRefuse() {
            ContexteAutorisation intervenante =
                    contexte("inf.tremblay", SQ_CN, Role.ROLE_TS_INTERVENANT);

            assertThatThrownBy(() -> gererLesComptes.lister(intervenante))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gererLesComptes.creer(intervenante,
                    new GererLesComptes.Creation("x.y", "X", Set.of("ROLE_TS_INSCRIPTION"),
                            MOT_DE_PASSE)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gererLesComptes.desactiver(intervenante, "inf.tremblay"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gererLesComptes.reactiver(intervenante, "inf.tremblay"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gererLesComptes.reinitialiserLeMotDePasse(intervenante,
                    "inf.tremblay", MOT_DE_PASSE))
                    .isInstanceOf(AccesRefuse.class);
        }

        /**
         * US-648 (E10) — l'identifiant est unique sur toute la plateforme. Pris dans cet établissement ou dans un
         * autre, l'administration reçoit le même refus, neutre, sans la valeur saisie : elle n'apprend rien d'un
         * établissement qu'elle ne voit pas.
         */
        @Test
        @DisplayName("US-648 : identifiant pris ici ou dans un autre établissement — le même refus neutre, sans écho")
        void identifiantIndisponibleNeutre() {
            comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "inf.abitibi", null, SQ_AT, "Infirmière d'Abitibi",
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), EMPREINTES.calculer(MOT_DE_PASSE), false), MAINTENANT));

            Throwable ici = refusDeCreation("inf.tremblay");
            Throwable ailleurs = refusDeCreation("INF.ABITIBI");

            assertThat(ici).isInstanceOf(IdentifiantIndisponible.class);
            assertThat(ailleurs).isInstanceOf(IdentifiantIndisponible.class)
                    .hasMessage(ici.getMessage())
                    .hasMessageNotContainingAny("abitibi", "ABITIBI", "tremblay");
            assertThat(((RegleMetierViolee) ailleurs).motif()).isEqualTo(((RegleMetierViolee) ici).motif());
            assertThat(comptes.parIdentifiantDeConnexion("inf.abitibi").orElseThrow().etablissement())
                    .as("le compte de l'autre établissement reste intact").isEqualTo(SQ_AT);
            assertThat(gererLesComptes.lister(administrateur())).extracting(GererLesComptes.VueCompte::identifiant)
                    .doesNotContain("inf.abitibi");
        }

        @Test
        @DisplayName("US-648 : un identifiant absent n'est jamais « indisponible » — le domaine le refuse pour ce qu'il est")
        void identifiantAbsent() {
            assertThat(refusDeCreation(null)).isNotInstanceOf(IdentifiantIndisponible.class)
                    .isInstanceOf(RuntimeException.class);
        }

        private Throwable refusDeCreation(String identifiant) {
            return catchThrowable(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation(identifiant, "Doublon", Set.of("ROLE_TS_INSCRIPTION"), MOT_DE_PASSE)));
        }

        private GererLesComptes.VueCompte vue(String identifiant) {
            return gererLesComptes.lister(administrateur()).stream()
                    .filter(compte -> compte.identifiant().equals(identifiant))
                    .findFirst().orElseThrow();
        }

        @Test
        @DisplayName("refuse un identifiant déjà pris, un rôle inconnu, un mot de passe trop court")
        void refus() {
            assertThatThrownBy(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation("inf.tremblay", "Doublon",
                            Set.of("ROLE_TS_INSCRIPTION"), MOT_DE_PASSE)))
                    .isInstanceOf(IdentifiantIndisponible.class);

            assertThatThrownBy(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation("x.y", "X", Set.of("ROLE_INVENTE"), MOT_DE_PASSE)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Rôle inconnu");

            assertThatThrownBy(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation("x.y", "X", Set.of("ROLE_TS_INSCRIPTION"), "court")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("12 caractères");

            assertThatThrownBy(() -> gererLesComptes.creer(administrateur(),
                    new GererLesComptes.Creation("x.y", "X", Set.of(), MOT_DE_PASSE)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("sans le rôle d'administration, rien n'est possible")
        void habilitationExigee() {
            ContexteAutorisation intervenante = contexte("inf.tremblay", SQ_CN,
                    Role.ROLE_TS_INTERVENANT);

            assertThatThrownBy(() -> gererLesComptes.lister(intervenante))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gererLesComptes.creer(intervenante,
                    new GererLesComptes.Creation("x.y", "X", Set.of("ROLE_TS_INSCRIPTION"), MOT_DE_PASSE)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un administrateur n'agit pas sur un compte d'un autre établissement")
        void cloisonnementDeLAdministration() {
            comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "inf.abitibi", null, SQ_AT, "Infirmière d'Abitibi",
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), EMPREINTES.calculer(MOT_DE_PASSE), false),
                    MAINTENANT));

            // Le port des comptes ignore le cloisonnement — il le doit — et c'est donc ici que la
            // règle se pose. Sans elle, un administrateur réinitialiserait le mot de passe d'un
            // compte d'un autre établissement.
            // US-648 : refusé comme un compte qui n'existe pas — même type, même message —, sans quoi la différence
            // dirait que « inf.abitibi » existe dans un autre établissement.
            for (String identifiant : List.of("inf.abitibi", "personne.nulle.part")) {
                assertThatThrownBy(() -> gererLesComptes.reinitialiserLeMotDePasse(administrateur(),
                        identifiant, MOT_DE_PASSE)).isInstanceOf(RessourceIntrouvable.class)
                        .hasMessage("Compte introuvable.");
                assertThatThrownBy(() -> gererLesComptes.desactiver(administrateur(), identifiant))
                        .isInstanceOf(RessourceIntrouvable.class).hasMessage("Compte introuvable.");
                assertThatThrownBy(() -> gererLesComptes.reactiver(administrateur(), identifiant))
                        .isInstanceOf(RessourceIntrouvable.class).hasMessage("Compte introuvable.");
            }
            assertThatThrownBy(() -> gererLesComptes.desactiver(administrateur(), null))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessage("Compte introuvable.");
            assertThat(comptes.parIdentifiantDeConnexion("inf.abitibi").orElseThrow().estActif()).isTrue();

            assertThat(gererLesComptes.lister(administrateur()))
                    .extracting(GererLesComptes.VueCompte::identifiant)
                    .doesNotContain("inf.abitibi");
        }

        @Test
        @DisplayName("réinitialiser impose un changement au prochain usage")
        void reinitialisation() {
            gererLesComptes.reinitialiserLeMotDePasse(administrateur(), "inf.tremblay",
                    "MotDePasseProvisoire!");

            var compte = comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow();
            assertThat(compte.motDePasseAChanger()).isTrue();
            assertThat(EMPREINTES.correspond("MotDePasseProvisoire!", compte.empreinteMotDePasse()))
                    .isTrue();
        }

        @Test
        @DisplayName("un administrateur ne se désactive pas lui-même")
        void pasDAutoDesactivation() {
            comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    "admin.capitale", null, SQ_CN, "Administratrice",
                    EnumSet.of(Role.ROLE_TS_ADMINISTRATION), EMPREINTES.calculer(MOT_DE_PASSE),
                    false), MAINTENANT));

            assertThatThrownBy(() -> gererLesComptes.desactiver(administrateur(), "admin.capitale"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sans administrateur");
        }

        @Test
        @DisplayName("désactiver puis réactiver un compte de son établissement")
        void desactivationEtReactivation() {
            gererLesComptes.desactiver(administrateur(), "inf.tremblay");
            assertThat(comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow().estActif())
                    .isFalse();

            gererLesComptes.reactiver(administrateur(), "inf.tremblay");
            assertThat(comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow().estActif())
                    .isTrue();
        }

        @Test
        @DisplayName("un compte inexistant est introuvable, non refusé")
        void compteInexistant() {
            assertThatThrownBy(() -> gererLesComptes.desactiver(administrateur(), "fantome"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Changement de son propre mot de passe")
    class ChangementDeMotDePasse {

        private ContexteAutorisation elleMeme() {
            return contexte("inf.tremblay", SQ_CN, Role.ROLE_TS_INTERVENANT);
        }

        @Test
        @DisplayName("réussit sans rôle d'administration : c'est son propre compte")
        void changementReussi() {
            assertThatCode(() -> gererLesComptes.changerSonMotDePasse(elleMeme(), MOT_DE_PASSE,
                    "UnAutreMotDePasse!")).doesNotThrowAnyException();

            assertThat(EMPREINTES.correspond("UnAutreMotDePasse!",
                    comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow()
                            .empreinteMotDePasse())).isTrue();
        }

        @Test
        @DisplayName("exige l'ancien mot de passe, refuse un mot de passe court ou identique")
        void refus() {
            assertThatThrownBy(() -> gererLesComptes.changerSonMotDePasse(elleMeme(), "Faux!",
                    "UnAutreMotDePasse!")).isInstanceOf(AccesRefuse.class);

            assertThatThrownBy(() -> gererLesComptes.changerSonMotDePasse(elleMeme(), MOT_DE_PASSE,
                    "court")).isInstanceOf(RegleMetierViolee.class);

            assertThatThrownBy(() -> gererLesComptes.changerSonMotDePasse(elleMeme(), MOT_DE_PASSE,
                    MOT_DE_PASSE)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("identique");
        }
    }

    /** Registre de comptes en mémoire, sans cloisonnement — comme l'adaptateur réel. */
    private static final class ComptesEnMemoire implements DepotComptes {

        private final Map<String, CompteUtilisateur> contenu = new HashMap<>();

        /**
         * Copié à l'écriture <strong>et</strong> à la lecture.
         *
         * <p>Un compte se fait muter à chaque tentative de connexion — compteur d'échecs,
         * verrouillage, dernière connexion. Rendre la référence stockée rendait ces mutations
         * visibles sans écriture : les tests validaient un verrouillage qui n'aurait jamais été
         * persisté, et un compte réellement verrouillé n'aurait rien retenu au redémarrage.
         */
        private static CompteUtilisateur copie(CompteUtilisateur compte) {
            return CompteUtilisateur.reconstituer(compte.identifiant(), compte.identifiantMetier(),
                    compte.etablissement(), compte.nomAffichage(), compte.roles(), compte.creeA(),
                    new CompteUtilisateur.EtatPersiste(compte.empreinteMotDePasse(),
                            compte.estActif(), compte.echecsConsecutifs(),
                            compte.verrouilleJusqua().orElse(null),
                            compte.derniereConnexion().orElse(null),
                            compte.motDePasseAChanger()));
        }

        @Override
        public Optional<CompteUtilisateur> parIdentifiantDeConnexion(String identifiant) {
            return Optional.ofNullable(contenu.get(identifiant == null ? "" : identifiant.toLowerCase()))
                    .map(ComptesEnMemoire::copie);
        }

        @Override
        public List<CompteUtilisateur> deLEtablissement(ContexteAutorisation contexte,
                                                        IdentifiantEtablissement etablissement) {
            contexte.exigerMemeEtablissement(etablissement);
            return contenu.values().stream()
                    .filter(compte -> compte.etablissement().equals(etablissement))
                    .map(ComptesEnMemoire::copie)
                    .toList();
        }

        @Override
        public void enregistrer(CompteUtilisateur compte) {
            contenu.put(compte.identifiant(), copie(compte));
        }
    }

    private static final class EtablissementsEnMemoire implements DepotEtablissements {

        private final Map<String, Etablissement> contenu = new HashMap<>();

        @Override
        public Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant) {
            return Optional.ofNullable(contenu.get(identifiant.code()));
        }

        @Override
        public List<Etablissement> tous() {
            return List.copyOf(contenu.values());
        }

        @Override
        public void enregistrer(Etablissement etablissement) {
            contenu.put(etablissement.identifiant().code(), etablissement);
        }
    }
}
