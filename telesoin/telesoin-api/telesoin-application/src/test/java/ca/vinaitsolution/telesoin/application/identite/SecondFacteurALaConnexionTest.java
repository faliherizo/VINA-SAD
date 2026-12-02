package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDeSecret;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le second facteur à la connexion : ce que la première étape rend, et ce qu'elle retient.
 *
 * <p>La propriété qui compte ici n'est pas qu'un bon code ouvre la session — c'est que le
 * <strong>mot de passe seul n'ouvre rien</strong>, et surtout qu'il ne rende rien. Un appelant qui
 * ignorerait la seconde étape ne doit disposer ni du nom, ni des rôles, ni de l'établissement :
 * sans quoi le facteur se contourne en s'arrêtant à mi-chemin.
 */
class SecondFacteurALaConnexionTest {

    private static final Instant MAINTENANT = Instant.parse("2026-08-26T12:00:00Z");
    private static final IdentifiantEtablissement SQ_CN =
            IdentifiantEtablissement.capitaleNationale();
    private static final String MOT_DE_PASSE = "Telesoin2026!";
    private static final String SECRET = "JBSWY3DPEHPK3PXP";

    private static final CalculTotp CALCUL = (secret, pas) -> "C" + pas;

    private static final EmpreinteMotDePasse EMPREINTES = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String enClair) {
            return "empreinte:" + enClair;
        }

        @Override
        public boolean correspond(String enClair, String empreinte) {
            return empreinte != null && empreinte.equals("empreinte:" + enClair);
        }
    };

    private static final GenerateurDeSecret GENERATEUR = new GenerateurDeSecret() {
        private int rang;

        @Override
        public String secretTotp() {
            return SECRET;
        }

        @Override
        public String codeDeSecours() {
            return "SECOURS-" + rang++;
        }
    };

    private final Map<String, CompteUtilisateur> comptes = new HashMap<>();
    private final Map<String, SecondFacteur> facteurs = new HashMap<>();
    private OuvrirUneSession ouvrirUneSession;
    private SecondFacteur facteur;

    private static String codeDe(Instant instant, long decalage) {
        return "C" + (instant.getEpochSecond() / CalculTotp.SECONDES_PAR_PAS + decalage);
    }

    @BeforeEach
    void preparer() {
        DepotComptes depotComptes = new DepotComptes() {
            @Override
            public Optional<CompteUtilisateur> parIdentifiantDeConnexion(String identifiant) {
                return Optional.ofNullable(comptes.get(identifiant));
            }

            @Override
            public List<CompteUtilisateur> deLEtablissement(ContexteAutorisation contexte,
                                                            IdentifiantEtablissement etablissement) {
                return List.copyOf(comptes.values());
            }

            @Override
            public void enregistrer(CompteUtilisateur compte) {
                comptes.put(compte.identifiant(), compte);
            }
        };
        DepotSecondsFacteurs depotFacteurs = new DepotSecondsFacteurs() {
            @Override
            public Optional<SecondFacteur> parCompte(String identifiantCompte) {
                return Optional.ofNullable(facteurs.get(identifiantCompte));
            }

            @Override
            public void enregistrer(SecondFacteur enregistre) {
                facteurs.put(enregistre.identifiantCompte(), enregistre);
            }

            @Override
            public void retirer(String identifiantCompte) {
                facteurs.remove(identifiantCompte);
            }
        };
        DepotEtablissements depotEtablissements = new DepotEtablissements() {
            @Override
            public Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant) {
                return Optional.of(Etablissement.inscrire(SQ_CN, "Capitale-Nationale", "essai", MAINTENANT));
            }

            @Override
            public List<Etablissement> tous() {
                return List.of();
            }

            @Override
            public void enregistrer(Etablissement etablissement) {
            }
        };

        comptes.put("inf.tremblay", CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                "inf.tremblay", null, SQ_CN, "Julie Tremblay", Set.of(Role.ROLE_TS_INTERVENANT),
                EMPREINTES.calculer(MOT_DE_PASSE), false), MAINTENANT));

        facteur = SecondFacteur.amorcer("inf.tremblay", SECRET);
        facteur.confirmer(codeDe(MAINTENANT, 0), CALCUL, GENERATEUR, EMPREINTES, MAINTENANT);
        facteurs.put("inf.tremblay", facteur);

        ouvrirUneSession = new OuvrirUneSession(depotFacteurs, CALCUL, depotComptes,
                depotEtablissements, EMPREINTES,
                new AuthentificationEnMemoire().encadrement(Clock.fixed(MAINTENANT, ZoneOffset.UTC)));
    }

    private OuvrirUneSession.PremiereEtape premiereEtape() {
        return ouvrirUneSession.executer(
                new OuvrirUneSession.Identifiants("inf.tremblay", MOT_DE_PASSE));
    }

    @Test
    @DisplayName("le mot de passe seul n'ouvre rien, et ne rend rien")
    void la_premiere_etape_ne_rend_aucune_identite() {
        /*
         * C'est la propriété qui fait tenir le dispositif. Rendre le nom et les rôles « en
         * attendant » suffirait à contourner le facteur : un appelant qui s'arrête ici disposerait
         * déjà de ce qu'il venait chercher.
         */
        OuvrirUneSession.PremiereEtape etape = premiereEtape();

        assertThat(etape.secondFacteurExige()).isTrue();
        assertThat(etape.session()).isNull();
    }

    @Test
    @DisplayName("la connexion n'est datée qu'à l'issue de la seconde étape")
    void ne_constate_pas_la_connexion_a_la_premiere_etape() {
        // La dater plus tôt inscrirait au journal des connexions qui n'ont jamais abouti — et
        // masquerait une campagne de mots de passe devinés qui s'arrête faute de second facteur.
        premiereEtape();

        assertThat(comptes.get("inf.tremblay").derniereConnexion()).isEmpty();
    }

    @Test
    void un_code_juste_acheve_la_connexion() {
        premiereEtape();

        /*
         * Le pas suivant, non le pas courant : la confirmation de l'inscription a consommé
         * celui-ci, et la règle d'usage unique le refuse désormais. L'essai le prenait pour un
         * défaut ; c'est la protection contre le rejeu qui s'exerce.
         */
        OuvrirUneSession.SessionOuverte session = ouvrirUneSession.acheverAvecLeSecondFacteur(
                "inf.tremblay", codeDe(MAINTENANT, 1), false);

        assertThat(session.nomAffichage()).isEqualTo("Julie Tremblay");
        assertThat(session.roles()).containsExactly("ROLE_TS_INTERVENANT");
        assertThat(comptes.get("inf.tremblay").derniereConnexion()).isPresent();
    }

    @Test
    void un_code_faux_refuse_sans_rien_dire_de_plus() {
        premiereEtape();

        assertThatThrownBy(() -> ouvrirUneSession.acheverAvecLeSecondFacteur("inf.tremblay",
                "000000", false))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    void un_code_de_secours_acheve_la_connexion_et_se_consomme() {
        // Le cas du téléphone resté à la maison : sans cette voie, la personne serait bloquée
        // jusqu'à ce qu'une administratrice intervienne.
        List<String> secours = facteur.renouvelerLesCodesDeSecours(GENERATEUR, EMPREINTES);
        premiereEtape();

        OuvrirUneSession.SessionOuverte session = ouvrirUneSession.acheverAvecLeSecondFacteur(
                "inf.tremblay", secours.getFirst(), true);

        assertThat(session.nomAffichage()).isEqualTo("Julie Tremblay");
        assertThat(facteurs.get("inf.tremblay").codesDeSecoursRestants())
                .isEqualTo(SecondFacteur.CODES_DE_SECOURS - 1);
    }

    @Test
    @DisplayName("le verrouillage se dit, pour éviter qu'on s'acharne")
    void le_verrouillage_est_annonce() {
        premiereEtape();
        for (int essai = 0; essai < SecondFacteur.ECHECS_AVANT_VERROUILLAGE; essai++) {
            try {
                ouvrirUneSession.acheverAvecLeSecondFacteur("inf.tremblay", "000000", false);
            } catch (AccesRefuse attendu) {
                // Chaque échec compte ; le message reste indifférencié jusqu'au verrou.
            }
        }

        assertThatThrownBy(() -> ouvrirUneSession.acheverAvecLeSecondFacteur("inf.tremblay",
                "000000", false))
                .isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("quelques minutes")
                .satisfies(refus -> assertThat(((AccesRefuse) refus).motif()).hasValueSatisfying(motif -> assertThat(
                        motif.cle()).isEqualTo("refus.application.identite.second-facteur-verrouille")));
    }

    @Test
    @DisplayName("un second facteur amorcé mais jamais confirmé n'achève pas la connexion, et le dit")
    void un_facteur_inactif_est_refuse() {
        facteurs.put("inf.tremblay", SecondFacteur.amorcer("inf.tremblay", SECRET));

        assertThatThrownBy(() -> ouvrirUneSession.acheverAvecLeSecondFacteur("inf.tremblay",
                "000000", false))
                .isInstanceOf(AccesRefuse.class)
                .hasMessage("Ce second facteur n'est pas actif.")
                .satisfies(refus -> assertThat(((AccesRefuse) refus).motif()).hasValueSatisfying(motif -> assertThat(
                        motif.cle()).isEqualTo("refus.application.identite.second-facteur-inactif")));
    }

    @Test
    void un_compte_sans_second_facteur_ouvre_en_une_seule_etape() {
        // Le facteur est facultatif par compte : c'est ce qui permet de l'imposer par vagues.
        facteurs.remove("inf.tremblay");

        OuvrirUneSession.PremiereEtape etape = premiereEtape();

        assertThat(etape.secondFacteurExige()).isFalse();
        assertThat(etape.session()).isNotNull();
    }

    @Test
    void refuse_une_seconde_etape_pour_un_compte_sans_facteur() {
        // Arriver ici sans facteur inscrit n'est pas une erreur de manipulation.
        facteurs.remove("inf.tremblay");

        assertThatThrownBy(() -> ouvrirUneSession.acheverAvecLeSecondFacteur("inf.tremblay",
                "C1", false))
                .isInstanceOf(AccesRefuse.class);
    }
}
