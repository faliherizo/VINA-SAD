package ca.vinaitsolution.telesoin.application.identite;

import static ca.vinaitsolution.telesoin.application.identite.AuthentificationEnMemoire.EMPREINTES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur;
import ca.vinaitsolution.telesoin.domain.identite.VerificationDuFournisseur;
import ca.vinaitsolution.telesoin.domain.identite.MotifDAccesLocal;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Administration des identités : fournisseur, accès locaux, politique, débit (devis 18.1-18.14)")
class AdministrationDesIdentitesTest {

    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-18T14:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final ContexteAutorisation EXPLOITANT = new ContexteAutorisation("exploitant", SQ_CN, Set.of(),
            EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("adm.roy", SQ_CN, Set.of(),
            EnumSet.of(Role.ROLE_TS_ADMINISTRATION));

    private AuthentificationEnMemoire memoire;

    @BeforeEach
    void preparer() {
        memoire = new AuthentificationEnMemoire();
        memoire.etablissements.enregistrer(Etablissement.inscrire(SQ_CN, "Capitale-Nationale", "essai", MAINTENANT));
        memoire.comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture("adm.urgence", null,
                SQ_CN, "Urgence", Set.of(Role.ROLE_TS_ADMINISTRATION), EMPREINTES.calculer("x"), false), MAINTENANT));
    }

    @Nested
    @DisplayName("fournisseur d'identités de l'établissement")
    class Fournisseur {

        private final Map<String, ConfigurationDeFederation> enregistrees = new TreeMap<>();
        private final DepotConfigurationsDeFederation depot = new DepotConfigurationsDeFederation() {
            @Override
            public Optional<ConfigurationDeFederation> de(IdentifiantEtablissement etablissement) {
                return Optional.ofNullable(enregistrees.get(etablissement.code()));
            }

            @Override
            public List<ConfigurationDeFederation> actives() {
                return List.copyOf(enregistrees.values());
            }

            @Override
            public void enregistrer(ConfigurationDeFederation configuration) {
                enregistrees.put(configuration.etablissement().code(), configuration);
            }
        };

        private Instant echeanceDuCertificat = MAINTENANT.plus(Duration.ofDays(90));
        private final List<ConfigurationDeFederation> essayees = new ArrayList<>();

        private ConfigurerLaFederation configurer(Map<String, String> environnement) {
            EssaiDuFournisseur essai = configuration -> {
                essayees.add(configuration);
                return new EssaiDuFournisseur.Resultat(List.of(
                        new EssaiDuFournisseur.Verification(VerificationDuFournisseur.DECOUVERTE, true,
                                configuration.emetteur().toString()),
                        new EssaiDuFournisseur.Verification(VerificationDuFournisseur.CLEFS_PUBLIEES, false, "0")));
            };
            return new ConfigurerLaFederation(depot, memoire.etablissements, new ConfigurerLaFederation.Verifications(
                    reference -> Optional.ofNullable(environnement.get(reference.nomDeVariable())),
                    reference -> environnement.containsKey(reference.nomDeVariable())
                            ? Optional.of(echeanceDuCertificat) : Optional.empty(), essai), HORLOGE);
        }

        private ConfigurerLaFederation.Reglage entra(String methode, String locataire, boolean groupes,
                                                     String approbation) {
            return new ConfigurerLaFederation.Reglage("Entra ID",
                    "https://login.microsoftonline.com/72f988bf-86f1-41af-91ab-2d7cd011db47/v2.0", "telesoin",
                    "env:OIDC_SQ_CN_CERTIFICAT", "preferred_username", List.of(), approbation, true, true, methode,
                    locataire, groupes);
        }

        @Test
        @DisplayName("ADR-0249 : par certificat, avec locataire et groupes approuvés; l'échéance lointaine n'alerte pas")
        void parCertificat() {
            ConfigurerLaFederation configurer = configurer(Map.of("OIDC_SQ_CN_CERTIFICAT", "pem"));
            ConfigurerLaFederation.VueFederation vue = configurer.enregistrer(EXPLOITANT, "SQ-CN", entra("CERTIFICAT",
                    "72F988BF-86F1-41AF-91AB-2D7CD011DB47", true, "DEC-2026-12"));
            assertThat(vue.methodeDuClient()).isEqualTo("CERTIFICAT");
            assertThat(vue.locataire()).isEqualTo("72f988bf-86f1-41af-91ab-2d7cd011db47");
            assertThat(vue.lireLesGroupes()).isTrue();
            assertThat(vue.certificatExpireLe()).isEqualTo(MAINTENANT.plus(Duration.ofDays(90)));
            assertThat(vue.certificatBientotEchu()).isFalse();
            assertThat(configurer.consulter(EXPLOITANT, "SQ-CN").methodeDuClient()).isEqualTo("CERTIFICAT");
        }

        @Test
        @DisplayName("ADR-0249 : un certificat qui échoit dans le mois est signalé; un certificat absent n'a pas d'échéance")
        void echeanceProche() {
            echeanceDuCertificat = MAINTENANT.plus(Duration.ofDays(30));
            ConfigurerLaFederation.VueFederation proche = configurer(Map.of("OIDC_SQ_CN_CERTIFICAT", "pem"))
                    .enregistrer(EXPLOITANT, "SQ-CN", entra("CERTIFICAT", null, false, null));
            assertThat(proche.certificatBientotEchu()).isTrue();
            ConfigurerLaFederation.VueFederation absent = configurer(Map.of()).consulter(EXPLOITANT, "SQ-CN");
            assertThat(absent.certificatExpireLe()).isNull();
            assertThat(absent.certificatBientotEchu()).isFalse();
        }

        @Test
        @DisplayName("ADR-0249 : un secret partagé n'a pas d'échéance de certificat; méthode vide = secret partagé")
        void secretPartageSansEcheance() {
            ConfigurerLaFederation.VueFederation vue = configurer(Map.of("OIDC_SQ_CN_CERTIFICAT", "s"))
                    .enregistrer(EXPLOITANT, "SQ-CN", entra(" ", null, false, null));
            assertThat(vue.methodeDuClient()).isEqualTo("SECRET_PARTAGE");
            assertThat(vue.certificatExpireLe()).isNull();
            assertThat(configurer(Map.of()).consulter(EXPLOITANT, "SQ-CN").locataire()).isNull();
        }

        @Test
        @DisplayName("ADR-0249 : refuse une méthode inconnue, des groupes sans approbation, un locataire discordant")
        void refusEntra() {
            ConfigurerLaFederation configurer = configurer(Map.of());
            assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN", entra("MOT_DE_PASSE", null, false,
                    null))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("CERTIFICAT");
            assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN", entra("CERTIFICAT", null, true,
                    null))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("approbation");
            assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN", entra("CERTIFICAT",
                    "00000000-0000-0000-0000-000000000000", false, null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Tenant ID");
            assertThat(enregistrees).isEmpty();
        }

        @Test
        @DisplayName("ADR-0249 : l'essai porte sur le fournisseur enregistré et rend chaque vérification")
        void essai() {
            ConfigurerLaFederation configurer = configurer(Map.of());
            assertThatThrownBy(() -> configurer.essayer(EXPLOITANT, "SQ-CN"))
                    .isInstanceOf(RessourceIntrouvable.class);
            configurer.enregistrer(EXPLOITANT, "SQ-CN", reglage("https://login.exemple/tenant/v2.0", "env:OIDC_X"));
            ConfigurerLaFederation.VueEssai vue = configurer.essayer(EXPLOITANT, "SQ-CN");
            assertThat(vue.etablissement()).isEqualTo("SQ-CN");
            assertThat(vue.reussi()).isFalse();
            assertThat(vue.verifications()).containsExactly(
                    new ConfigurerLaFederation.VueVerification("DECOUVERTE", true, "https://login.exemple/tenant/v2.0"),
                    new ConfigurerLaFederation.VueVerification("CLEFS_PUBLIEES", false, "0"));
            assertThat(essayees).hasSize(1);
            assertThatThrownBy(() -> configurer.essayer(ADMINISTRATION, "SQ-CN")).isInstanceOf(AccesRefuse.class);
        }

        private ConfigurerLaFederation.Reglage reglage(String emetteur, String secret) {
            return new ConfigurerLaFederation.Reglage("Entra ID", emetteur, "telesoin", secret, "preferred_username",
                    List.of(), null, true, true);
        }

        @Test
        @DisplayName("non configuré : la vue le dit, avec la revendication suggérée")
        void absent() {
            ConfigurerLaFederation.VueFederation vue = configurer(Map.of()).consulter(EXPLOITANT, "SQ-CN");
            assertThat(vue.configure()).isFalse();
            assertThat(vue.revendicationDIdentifiant()).isEqualTo("preferred_username");
        }

        @Test
        @DisplayName("enregistré : la référence est rendue, le secret jamais — seulement s'il est fourni")
        void enregistre() {
            ConfigurerLaFederation configurer = configurer(Map.of("OIDC_SQ_CN", "valeur-secrete"));
            ConfigurerLaFederation.VueFederation vue = configurer.enregistrer(EXPLOITANT, "SQ-CN",
                    reglage(" https://login.exemple/tenant/v2.0 ", "env:OIDC_SQ_CN"));
            assertThat(vue.configure()).isTrue();
            assertThat(vue.secretDisponible()).isTrue();
            assertThat(vue.referenceDuSecret()).isEqualTo("env:OIDC_SQ_CN");
            assertThat(vue.toString()).doesNotContain("valeur-secrete");
            assertThat(vue.modifieePar()).isEqualTo("exploitant");
            assertThat(vue.modifieeA()).isEqualTo(MAINTENANT);
            assertThat(configurer(Map.of()).consulter(EXPLOITANT, "SQ-CN").secretDisponible()).isFalse();
        }

        @Test
        @DisplayName("refuse un secret collé en clair, un émetteur illisible, un réglage vide")
        void refus() {
            ConfigurerLaFederation configurer = configurer(Map.of());
            assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN",
                    reglage("https://login.exemple", "mon-secret"))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN",
                    reglage("https://login.exemple", null))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN",
                    reglage("https://espace interdit", "env:OIDC_X"))).hasMessageContaining("adresse valide");
            assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN",
                    reglage(null, "env:OIDC_X"))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> configurer.enregistrer(EXPLOITANT, "SQ-CN", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("réservé à l'exploitation, et à un établissement inscrit")
        void autorisation() {
            ConfigurerLaFederation configurer = configurer(Map.of());
            assertThatThrownBy(() -> configurer.consulter(ADMINISTRATION, "SQ-CN")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> configurer.consulter(EXPLOITANT, "SQ-XX"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("inventaire des accès locaux")
    class AccesLocaux {

        private GererLesAccesLocaux gerer() {
            return new GererLesAccesLocaux(memoire.accesLocaux, memoire.comptes, memoire.etablissements, HORLOGE);
        }

        @Test
        @DisplayName("autoriser, lister, retirer : chaque autorisation porte sa date de revue")
        void cycle() {
            GererLesAccesLocaux gerer = gerer();
            GererLesAccesLocaux.VueAccesLocal vue = gerer.autoriser(EXPLOITANT, "SQ-CN",
                    new GererLesAccesLocaux.Autorisation(" Adm.Urgence ", MotifDAccesLocal.URGENCE, "Bris de glace",
                            LocalDate.of(2027, 2, 1)));
            assertThat(vue.compte()).isEqualTo("adm.urgence");
            assertThat(vue.enVigueur()).isTrue();
            assertThat(vue.autorisePar()).isEqualTo("exploitant");
            assertThat(vue.revoirAvant()).isEqualTo(Instant.parse("2027-02-01T00:00:00Z"));
            assertThat(gerer.lister(EXPLOITANT, "SQ-CN")).extracting(GererLesAccesLocaux.VueAccesLocal::compte)
                    .containsExactly("adm.urgence");
            gerer.retirer(EXPLOITANT, "SQ-CN", "ADM.URGENCE");
            assertThat(gerer.lister(EXPLOITANT, "SQ-CN")).isEmpty();
        }

        @Test
        @DisplayName("refuse un compte d'un autre établissement ou inconnu, une autorisation incomplète")
        void refus() {
            GererLesAccesLocaux gerer = gerer();
            assertThatThrownBy(() -> gerer.autoriser(EXPLOITANT, "SQ-CN", new GererLesAccesLocaux.Autorisation(
                    "inconnu", MotifDAccesLocal.URGENCE, "x", LocalDate.of(2027, 1, 1))))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.autoriser(EXPLOITANT, "SQ-CN", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gerer.autoriser(EXPLOITANT, "SQ-CN", new GererLesAccesLocaux.Autorisation(
                    null, MotifDAccesLocal.URGENCE, "x", LocalDate.of(2027, 1, 1))))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gerer.autoriser(EXPLOITANT, "SQ-CN", new GererLesAccesLocaux.Autorisation(
                    "adm.urgence", MotifDAccesLocal.URGENCE, "x", null))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gerer.autoriser(EXPLOITANT, "SQ-CN", new GererLesAccesLocaux.Autorisation(
                    "adm.urgence", MotifDAccesLocal.URGENCE, "x", LocalDate.of(2030, 1, 1))))
                    .hasMessageContaining("année");
            assertThatThrownBy(() -> gerer.retirer(EXPLOITANT, "SQ-CN", "absent"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.retirer(EXPLOITANT, "SQ-CN", null))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.lister(ADMINISTRATION, "SQ-CN")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.lister(EXPLOITANT, "SQ-XX")).isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Test
    @DisplayName("la politique se lit dans les paramètres datés du module « identite »")
    void politiqueParParametres() {
        ParametresDEssai parametres = new ParametresDEssai(HORLOGE);
        PolitiquesParParametres politiques = new PolitiquesParParametres(parametres.lecture());
        assertThat(politiques.de(SQ_CN)).isEqualTo(PolitiqueDAuthentification.PAR_DEFAUT);
        assertThat(politiques.validiteDesLiaisonsPreparees(SQ_CN)).as("ADR-0261 : 30 jours par défaut")
                .isEqualTo(Duration.ofDays(30));
        parametres.avec(SQ_CN, "identite", PolitiquesParParametres.CONNEXION_INSTITUTIONNELLE_OBLIGATOIRE, "true")
                .avec(SQ_CN, "identite", PolitiquesParParametres.VERROUILLAGE_APRES_ECHECS, "3")
                .avec(SQ_CN, "identite", PolitiquesParParametres.VERROUILLAGE_DUREE_MINUTES, "60")
                .avec(SQ_CN, "identite", PolitiquesParParametres.INACTIVITE_MINUTES, "10")
                .avec(SQ_CN, "identite", PolitiquesParParametres.REAUTHENTIFICATION_MINUTES, "5")
                .avec(SQ_CN, "identite", PolitiquesParParametres.REVALIDATION_MINUTES, "120")
                .avec(SQ_CN, "identite", PolitiquesParParametres.LIAISON_PREPAREE_JOURS, "7");
        assertThat(politiques.validiteDesLiaisonsPreparees(SQ_CN)).isEqualTo(Duration.ofDays(7));
        PolitiqueDAuthentification politique = politiques.de(SQ_CN);
        assertThat(politique.connexionInstitutionnelleObligatoire()).isTrue();
        assertThat(politique.verrouillage().echecs()).isEqualTo(3);
        assertThat(politique.verrouillage().duree()).isEqualTo(Duration.ofHours(1));
        assertThat(politique.inactivite()).isEqualTo(Duration.ofMinutes(10));
        assertThat(politique.fenetreDeReauthentification()).isEqualTo(Duration.ofMinutes(5));
        assertThat(politique.revalidationInstitutionnelle()).isEqualTo(Duration.ofMinutes(120));
    }

    @Nested
    @DisplayName("limitation de débit (18.14)")
    class Debit {

        private final List<String> cles = new ArrayList<>();

        private FreinDesTentatives frein(String bloquee) {
            return new FreinDesTentatives((cle, maximum, fenetre) -> {
                cles.add(cle + "/" + maximum + "/" + fenetre.toMinutes());
                return cle.equals(bloquee) ? Optional.of(Duration.ofSeconds(42)) : Optional.empty();
            }, new FreinDesTentatives.Limite(30, Duration.ofMinutes(5)),
                    new FreinDesTentatives.Limite(10, Duration.ofMinutes(15)));
        }

        @Test
        @DisplayName("compte par adresse et par identifiant normalisé, les deux à chaque tentative")
        void cles() {
            frein("rien").exiger("10.0.0.1", " Inf.Tremblay ");
            assertThat(cles).containsExactly("adresse:10.0.0.1/30/5", "identifiant:inf.tremblay/10/15");
            cles.clear();
            frein("rien").exiger(null, " ");
            assertThat(cles).containsExactly("adresse:/30/5");
        }

        @Test
        @DisplayName("refuse quand l'une ou l'autre limite est atteinte, avec l'attente")
        void refus() {
            assertThatThrownBy(() -> frein("adresse:10.0.0.1").exiger("10.0.0.1", "a"))
                    .isInstanceOf(TropDeTentatives.class)
                    .satisfies(erreur -> assertThat(((TropDeTentatives) erreur).attente()).hasSeconds(42));
            assertThatThrownBy(() -> frein("identifiant:a").exiger("10.0.0.1", "a"))
                    .isInstanceOf(TropDeTentatives.class).hasMessageContaining("Patientez");
        }

        @Test
        @DisplayName("une limite compte au moins une tentative sur une durée positive")
        void limite() {
            assertThatThrownBy(() -> new FreinDesTentatives.Limite(0, Duration.ofMinutes(1)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FreinDesTentatives.Limite(1, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FreinDesTentatives.Limite(1, Duration.ZERO))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FreinDesTentatives.Limite(1, Duration.ofMinutes(-1)))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("un compte privilégié ne retire pas lui-même son second facteur imposé")
    void secondFacteurImposeNonRetirable() {
        GererLeSecondFacteur gerer = new GererLeSecondFacteur(memoire.facteurs, AuthentificationEnMemoire.CALCUL,
                AuthentificationEnMemoire.GENERATEUR, EMPREINTES, HORLOGE);
        memoire.facteurs.enregistrer(AuthentificationEnMemoire.facteurActif("adm.roy", MAINTENANT));
        assertThatThrownBy(() -> gerer.retirer(ADMINISTRATION)).isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("imposé");
        assertThat(memoire.facteurs.parCompte("adm.roy")).isPresent();
    }
}
