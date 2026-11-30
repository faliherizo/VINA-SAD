package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.dossier.VoletsDuTelesuivi;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.InscriptionsDesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerHorsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.sante.ProduitDuRepertoire;
import ca.vinaitsolution.telesoin.domain.sante.SignesVitaux;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergie;
import ca.vinaitsolution.telesoin.domain.sante.SystemeDeCodage;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Dossier de santé — cas d'utilisation.
 *
 * <p>Trois catégories de règles vivent ici, et nulle part ailleurs, parce qu'elles supposent de
 * connaître autre chose que l'objet qu'on écrit : les <strong>doublons</strong> (P6, M5), le
 * <strong>rapprochement avec les allergies</strong> (M6), et le <strong>contexte figé à la
 * clôture</strong> (C4). S'y ajoute la question qui traverse toute la plateforme : qui a le droit de
 * faire quoi, et que voit-on depuis l'autre établissement.
 */
@DisplayName("Dossier de santé — cas d'utilisation")
class DossierDeSanteTest {

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final Instant AVANT = MAINTENANT.minus(Duration.ofDays(30));

    private DepotsEnMemoire.Problemes problemes;
    private DepotsEnMemoire.Allergies allergies;
    private DepotsEnMemoire.Medication medication;
    private DepotsEnMemoire.Consultations consultations;
    private DepotsEnMemoire.Produits produits;
    private DepotsEnMemoire.Consentements consentements;
    private DepotsEnMemoire.Mesures mesures;
    private DepotsEnMemoire.Alertes alertes;
    private DepotsEnMemoire.Syntheses syntheses;

    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    /** L'usager n'est inscrit que dans la Capitale-Nationale (C-2026-006). */
    private static final InscriptionsDesUsagers INSCRIPTIONS = (contexte, usager) ->
            contexte.etablissement().equals(CAPITALE) && usager.equals(USAGER);

    /** L'intervenante d'un autre établissement que celui de l'usager. */
    private ContexteAutorisation dAilleurs() {
        return contexte("inf.abitibi", ABITIBI, Role.ROLE_TS_INTERVENANT);
    }

    @BeforeEach
    void preparer() {
        problemes = new DepotsEnMemoire.Problemes();
        allergies = new DepotsEnMemoire.Allergies();
        medication = new DepotsEnMemoire.Medication();
        consultations = new DepotsEnMemoire.Consultations();
        produits = new DepotsEnMemoire.Produits();
        consentements = new DepotsEnMemoire.Consentements();
        mesures = new DepotsEnMemoire.Mesures();
        alertes = new DepotsEnMemoire.Alertes();
        syntheses = new DepotsEnMemoire.Syntheses();

        produits.contenu.add(new ProduitDuRepertoire("02245678", "Metoprolol",
                "Métoprolol tartrate", "comprimé", "50 mg", true));
        produits.contenu.add(new ProduitDuRepertoire("02330044", "Pénicilline V",
                "Pénicilline V potassique", "comprimé", "300 mg", true));
    }

    private ContexteAutorisation contexte(String utilisateur, IdentifiantEtablissement etablissement,
                                          Role... roles) {
        Set<Role> ensemble = roles.length == 0 ? EnumSet.noneOf(Role.class)
                : EnumSet.copyOf(List.of(roles));
        return new ContexteAutorisation(utilisateur, etablissement, Set.of(), ensemble);
    }

    private ContexteAutorisation infirmiere() {
        return contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);
    }

    private ContexteAutorisation pilote() {
        return contexte("pilote.clinique", CAPITALE, Role.ROLE_TS_PILOTAGE);
    }

    private TenirLaListeDesProblemes casDesProblemes() {
        return new TenirLaListeDesProblemes(problemes, PorteesDEssai.duDossier(consentements, INSCRIPTIONS, horloge), horloge);
    }

    private TenirLesAllergies casDesAllergies() {
        return new TenirLesAllergies(allergies, PorteesDEssai.duDossier(consentements, INSCRIPTIONS, horloge), referentiels.consultation(), horloge);
    }

    private TenirLeProfilMedicamenteux casDeLaMedication() {
        return new TenirLeProfilMedicamenteux(new TenirLeProfilMedicamenteux.Sources(medication, allergies,
                produits, PorteesDEssai.duDossier(consentements, INSCRIPTIONS, horloge), referentiels.consultation()), horloge);
    }

    private TenirLesConsultations casDesConsultations() {
        return new TenirLesConsultations(new TenirLesConsultations.Sources(consultations, problemes, medication,
                allergies, PorteesDEssai.duDossier(consentements, INSCRIPTIONS, horloge), referentiels.consultation()), horloge);
    }

    @Nested
    @DisplayName("Les problèmes de santé")
    class Problemes {

        @Test
        @DisplayName("se consignent avec leur date, leur auteur et un codage facultatif")
        void consignation() {
            VuesDuDossierDeSante.VueProbleme vue = casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "Insuffisance cardiaque",
                            SystemeDeCodage.CIM_10, "i50", AVANT, "Classe NYHA III"));

            assertThat(vue.libelle()).isEqualTo("Insuffisance cardiaque");
            assertThat(vue.code()).isEqualTo("I50");
            assertThat(vue.systemeDeCodage()).isEqualTo("CIM-10");
            assertThat(vue.consignePar()).isEqualTo("inf.tremblay");
            assertThat(vue.actif()).isTrue();
            assertThat(problemes.contenu).hasSize(1);
        }

        @Test
        @DisplayName("refusent un codage donné à moitié")
        void codagePartiel() {
            assertThatThrownBy(() -> casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "P", SystemeDeCodage.CIM_10,
                            null, AVANT, null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("entier ou pas du tout");
            assertThatThrownBy(() -> casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "P", null, "I50", AVANT, null)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refusent un second problème actif de même code (P6)")
        void doublonSurLeCode() {
            casDesProblemes().consigner(infirmiere(), consignation("Insuffisance cardiaque", "I50"));

            assertThatThrownBy(() -> casDesProblemes().consigner(infirmiere(),
                    consignation("Insuffisance cardiaque congestive", "I50")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà actif");
            assertThat(problemes.contenu).hasSize(1);
        }

        @Test
        @DisplayName("acceptent deux libellés identiques sans code : le texte n'est pas une identité")
        void doublonSansCodeTolere() {
            casDesProblemes().consigner(infirmiere(), consignation("Douleur au genou", null));
            casDesProblemes().consigner(infirmiere(), consignation("Douleur au genou", null));

            assertThat(problemes.contenu).hasSize(2);
        }

        @Test
        @DisplayName("acceptent de reconsigner un code dont le problème a été résolu")
        void codeReutilisableApresResolution() {
            VuesDuDossierDeSante.VueProbleme premier = casDesProblemes().consigner(infirmiere(),
                    consignation("Pneumonie", "J18"));
            casDesProblemes().resoudre(infirmiere(), new TenirLaListeDesProblemes.Resolution(
                    UUID.fromString(premier.identifiant()), MAINTENANT.minus(Duration.ofDays(2))));

            assertThatCode(() -> casDesProblemes().consigner(infirmiere(),
                    consignation("Pneumonie", "J18"))).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("se trient : actifs d'abord, résolus ensuite, erronés en dernier")
        void triDAffichage() {
            VuesDuDossierDeSante.VueProbleme resolu = casDesProblemes().consigner(infirmiere(),
                    consignation("Pneumonie", "J18"));
            VuesDuDossierDeSante.VueProbleme errone = casDesProblemes().consigner(infirmiere(),
                    consignation("Fracture", "S72"));
            casDesProblemes().consigner(infirmiere(), consignation("MPOC", "J44"));

            casDesProblemes().resoudre(infirmiere(), new TenirLaListeDesProblemes.Resolution(
                    UUID.fromString(resolu.identifiant()), MAINTENANT));
            casDesProblemes().signalerUneErreur(infirmiere(),
                    new TenirLaListeDesProblemes.SignalementDErreur(
                            UUID.fromString(errone.identifiant()), "Dossier voisin"));

            List<VuesDuDossierDeSante.VueProbleme> liste =
                    casDesProblemes().consulter(infirmiere(), USAGER);
            assertThat(liste).extracting(VuesDuDossierDeSante.VueProbleme::statut)
                    .containsExactly("ACTIF", "RESOLU", "ERRONE");
        }

        @Test
        @DisplayName("ne se consignent pas depuis le pilotage clinique, qui lit sans soigner")
        void pilotageLitSansEcrire() {
            casDesProblemes().consigner(infirmiere(), consignation("MPOC", "J44"));

            assertThat(casDesProblemes().consulter(pilote(), USAGER)).hasSize(1);
            assertThatThrownBy(() -> casDesProblemes().consigner(pilote(),
                    consignation("Autre", "I10"))).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("restent invisibles depuis l'autre établissement")
        void cloisonnement() {
            casDesProblemes().consigner(infirmiere(), consignation("MPOC", "J44"));
            ContexteAutorisation ailleurs = contexte("inf.abitibi", ABITIBI, Role.ROLE_TS_INTERVENANT);

            assertThat(casDesProblemes().consulter(ailleurs, USAGER)).isEmpty();
            assertThatThrownBy(() -> casDesProblemes().resoudre(ailleurs,
                    new TenirLaListeDesProblemes.Resolution(
                            problemes.contenu.get(0).identifiant(), MAINTENANT)))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("ne se consignent pas depuis l'autre établissement sur un usager qui n'y est pas inscrit (C-2026-006)")
        void consignationHorsDeLEtablissement() {
            assertThatThrownBy(() -> casDesProblemes().consigner(dAilleurs(), consignation("MPOC", "J44")))
                    .isInstanceOf(UsagerHorsDeLEtablissement.class).hasMessage("Usager introuvable.");
            assertThat(problemes.contenu).as("aucune ligne orpheline").isEmpty();
        }

        @Test
        @DisplayName("sont lisibles par l'usager lui-même et par un proche consenti")
        void lecturesAutorisees() {
            casDesProblemes().consigner(infirmiere(), consignation("MPOC", "J44"));

            ContexteAutorisation luiMeme = contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER);
            assertThat(casDesProblemes().consulter(luiMeme, USAGER)).hasSize(1);

            consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("proche.fille", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            PorteeConsentement.consultationSeule()),
                    AVANT, "inf.tremblay"));
            ContexteAutorisation proche = contexte("proche.fille", CAPITALE, Role.ROLE_TS_PROCHE);
            assertThat(casDesProblemes().consulter(proche, USAGER)).hasSize(1);

            ContexteAutorisation procheSansConsentement =
                    contexte("proche.voisin", CAPITALE, Role.ROLE_TS_PROCHE);
            assertThatThrownBy(() -> casDesProblemes().consulter(procheSansConsentement, USAGER))
                    .isInstanceOf(AccesRefuse.class);
        }

        private TenirLaListeDesProblemes.Consignation consignation(String libelle, String code) {
            return new TenirLaListeDesProblemes.Consignation(USAGER, libelle,
                    code == null ? null : SystemeDeCodage.CIM_10, code, AVANT, null);
        }

        @Test
        @DisplayName("résoudre et signaler une erreur rendent le problème dans son nouvel état")
        void resolutionEtErreurRendentLEtat() {
            /*
             * L'écran affiche ce que le cas d'utilisation rend, sans relire : rendre l'état
             * d'avant ferait disparaître la ligne au rafraîchissement suivant, sans que
             * l'intervenante sache si son geste a porté. Elle recommencerait — et le domaine
             * refuserait, cette fois avec un message qui n'a aucun sens pour elle.
             */
            VuesDuDossierDeSante.VueProbleme aResoudre = casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "Pneumonie",
                            SystemeDeCodage.CIM_10, "J18", AVANT, null));
            VuesDuDossierDeSante.VueProbleme aCorriger = casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "Asthme",
                            SystemeDeCodage.CIM_10, "J45", AVANT, null));

            VuesDuDossierDeSante.VueProbleme resolu = casDesProblemes().resoudre(infirmiere(),
                    new TenirLaListeDesProblemes.Resolution(
                            UUID.fromString(aResoudre.identifiant()), MAINTENANT));
            VuesDuDossierDeSante.VueProbleme errone = casDesProblemes().signalerUneErreur(
                    infirmiere(), new TenirLaListeDesProblemes.SignalementDErreur(
                            UUID.fromString(aCorriger.identifiant()), "saisi sur le mauvais dossier"));

            assertThat(resolu.statut()).isEqualTo("RESOLU");
            assertThat(errone.statut()).isEqualTo("ERRONE");

            // Puis relu : la vue rendue et l'état écrit doivent dire la même chose.
            assertThat(casDesProblemes().consulter(infirmiere(), USAGER))
                    .extracting(VuesDuDossierDeSante.VueProbleme::statut)
                    .containsExactly("RESOLU", "ERRONE");
        }

        @Test
        @DisplayName("la liste range l'actif avant le résolu, et le résolu avant l'erroné")
        void rangDAffichage() {
            /*
             * L'ordre porte un jugement clinique : ce qui est actif se lit en premier parce que
             * c'est ce sur quoi on agit. Un problème erroné en tête de liste ferait raisonner sur
             * une saisie qu'on a précisément déclarée fausse.
             */
            VuesDuDossierDeSante.VueProbleme resolu = casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "Pneumonie",
                            SystemeDeCodage.CIM_10, "J18", AVANT, null));
            VuesDuDossierDeSante.VueProbleme errone = casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "Asthme",
                            SystemeDeCodage.CIM_10, "J45", AVANT, null));
            casDesProblemes().consigner(infirmiere(), new TenirLaListeDesProblemes.Consignation(
                    USAGER, "MPOC", SystemeDeCodage.CIM_10, "J44", AVANT, null));

            /*
             * L'erroné est marqué avant le résolu, délibérément : sans cela, l'ordre d'écriture
             * reproduirait par hasard l'ordre attendu, et un tri absent passerait pour un tri
             * correct. Un test d'ordre doit partir d'un désordre.
             */
            casDesProblemes().signalerUneErreur(infirmiere(),
                    new TenirLaListeDesProblemes.SignalementDErreur(
                            UUID.fromString(errone.identifiant()), "mauvais dossier"));
            casDesProblemes().resoudre(infirmiere(), new TenirLaListeDesProblemes.Resolution(
                    UUID.fromString(resolu.identifiant()), MAINTENANT));

            assertThat(casDesProblemes().consulter(infirmiere(), USAGER))
                    .extracting(VuesDuDossierDeSante.VueProbleme::libelle)
                    .containsExactly("MPOC", "Pneumonie", "Asthme");
        }
    }

    @Nested
    @DisplayName("Le volet allergique")
    class Allergies {

        @Test
        @DisplayName("part de « non documenté », que l'écran doit pouvoir dire")
        void etatInitial() {
            TenirLesAllergies.VoletAllergique volet =
                    casDesAllergies().consulter(infirmiere(), USAGER);

            assertThat(volet.statut().etat()).isEqualTo("NON_DOCUMENTE");
            assertThat(volet.statut().questionPosee()).isFalse();
            assertThat(volet.allergies()).isEmpty();
        }

        @Test
        @DisplayName("distingue « aucune allergie connue » d'une liste vide (A4)")
        void aucuneConnue() {
            TenirLesAllergies.VoletAllergique volet =
                    casDesAllergies().declarerAucuneAllergieConnue(infirmiere(), USAGER);

            assertThat(volet.statut().etat()).isEqualTo("AUCUNE_CONNUE");
            assertThat(volet.statut().questionPosee()).isTrue();
            assertThat(volet.statut().declarePar()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("refuse « aucune allergie connue » sur un dossier qui en porte une")
        void contradiction() {
            casDesAllergies().consigner(infirmiere(), consignation(referentiels.criticite(CAPITALE, "SEVERE"), "Urticaire"));

            assertThatThrownBy(() ->
                    casDesAllergies().declarerAucuneAllergieConnue(infirmiere(), USAGER))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("contredirait");
        }

        @Test
        @DisplayName("passe à « documenté » sans geste supplémentaire dès qu'une allergie est consignée")
        void passageAutomatique() {
            TenirLesAllergies.VoletAllergique volet = casDesAllergies().consigner(infirmiere(),
                    consignation(referentiels.criticite(CAPITALE, "POTENTIELLEMENT_FATALE"), "Œdème de Quincke"));

            assertThat(volet.statut().etat()).isEqualTo("DOCUMENTE");
            assertThat(volet.allergies()).hasSize(1);
        }

        @Test
        @DisplayName("présente la plus grave en premier, avec son libellé en toutes lettres")
        void triParCriticite() {
            casDesAllergies().consigner(infirmiere(), consignation(referentiels.criticite(CAPITALE, "LEGERE"), null));
            TenirLesAllergies.VoletAllergique volet = casDesAllergies().consigner(infirmiere(),
                    new TenirLesAllergies.Consignation(USAGER, "Pénicilline",
                            referentiels.categorie(CAPITALE, "MEDICAMENT"), referentiels.criticite(CAPITALE, "POTENTIELLEMENT_FATALE"),
                            "Œdème de Quincke"));

            assertThat(volet.allergies()).extracting(VuesDuDossierDeSante.VueAllergie::criticite)
                    .containsExactly(referentiels.criticite(CAPITALE, "POTENTIELLEMENT_FATALE").toString(),
                            referentiels.criticite(CAPITALE, "LEGERE").toString());
            assertThat(volet.allergies()).extracting(VuesDuDossierDeSante.VueAllergie::gravite)
                    .containsExactly(4, 1);
            assertThat(volet.allergies().get(0).criticiteLibelle())
                    .isEqualTo("Potentiellement fatale");
        }

        @Test
        @DisplayName("se laisse recueillir par l'agent d'inscription, non par le pilotage")
        void habilitations() {
            ContexteAutorisation inscription =
                    contexte("agent.inscription", CAPITALE, Role.ROLE_TS_INSCRIPTION);
            assertThatCode(() -> casDesAllergies().consigner(inscription,
                    consignation(referentiels.criticite(CAPITALE, "MODEREE"), null))).doesNotThrowAnyException();

            assertThatThrownBy(() -> casDesAllergies().consigner(pilote(),
                    consignation(referentiels.criticite(CAPITALE, "MODEREE"), null))).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("se révise avec un motif, et cesse alors d'être opposable si elle est infirmée")
        void revision() {
            TenirLesAllergies.VoletAllergique volet = casDesAllergies().consigner(infirmiere(),
                    consignation(referentiels.criticite(CAPITALE, "SEVERE"), "Urticaire"));
            UUID identifiant = UUID.fromString(volet.allergies().get(0).identifiant());

            TenirLesAllergies.VoletAllergique apres = casDesAllergies().reviser(infirmiere(),
                    new TenirLesAllergies.Revision(identifiant, StatutAllergie.INFIRMEE, null, null,
                            "Bilan allergologique négatif"));

            assertThat(apres.allergies().get(0).statut()).isEqualTo("INFIRMEE");
            assertThat(apres.allergies().get(0).opposable()).isFalse();
            assertThat(apres.allergies().get(0).motifDeRevision())
                    .isEqualTo("Bilan allergologique négatif");
        }

        @Test
        @DisplayName("ne se révise pas depuis un autre établissement")
        void cloisonnement() {
            TenirLesAllergies.VoletAllergique volet = casDesAllergies().consigner(infirmiere(),
                    consignation(referentiels.criticite(CAPITALE, "SEVERE"), "Urticaire"));
            UUID identifiant = UUID.fromString(volet.allergies().get(0).identifiant());
            ContexteAutorisation ailleurs = contexte("inf.abitibi", ABITIBI, Role.ROLE_TS_INTERVENANT);

            assertThatThrownBy(() -> casDesAllergies().reviser(ailleurs,
                    new TenirLesAllergies.Revision(identifiant, StatutAllergie.INFIRMEE, null, null,
                            "Motif"))).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("ne se consignent ni ne se déclarent absentes depuis l'autre établissement (C-2026-006)")
        void consignationHorsDeLEtablissement() {
            assertThatThrownBy(() -> casDesAllergies().consigner(dAilleurs(),
                    consignation(referentiels.criticite(CAPITALE, "SEVERE"), "Urticaire")))
                    .isInstanceOf(UsagerHorsDeLEtablissement.class);
            assertThatThrownBy(() -> casDesAllergies().declarerAucuneAllergieConnue(dAilleurs(), USAGER))
                    .isInstanceOf(UsagerHorsDeLEtablissement.class);
            assertThat(allergies.contenu).as("aucune ligne orpheline").isEmpty();
            assertThat(allergies.statuts).isEmpty();
        }

        private TenirLesAllergies.Consignation consignation(UUID criticite, String reaction) {
            return new TenirLesAllergies.Consignation(USAGER, "Arachide", referentiels.categorie(CAPITALE, "ALIMENT"),
                    criticite, reaction);
        }
    }

    @Nested
    @DisplayName("Le profil médicamenteux")
    class Medication {

        @Test
        @DisplayName("reprend la dénomination du répertoire quand le produit y figure (M1)")
        void denominationDuRepertoire() {
            List<VuesDuDossierDeSante.VueMedication> profil = casDeLaMedication()
                    .consigner(infirmiere(), consignation("02245678", "Metoprolol", null));

            assertThat(profil).hasSize(1);
            assertThat(profil.get(0).denomination()).isEqualTo("Metoprolol 50 mg, comprimé");
            assertThat(profil.get(0).codeProduit()).isEqualTo("02245678");
            assertThat(profil.get(0).active()).isTrue();
        }

        @Test
        @DisplayName("accepte un produit absent du répertoire, sans rien perdre (M1)")
        void saisieLibre() {
            List<VuesDuDossierDeSante.VueMedication> profil = casDeLaMedication()
                    .consigner(infirmiere(), consignation(null, "Préparation magistrale 2 %", null));

            assertThat(profil.get(0).denomination()).isEqualTo("Préparation magistrale 2 %");
            assertThat(profil.get(0).codeProduit()).isNull();
        }

        @Test
        @DisplayName("refuse une seconde ligne active pour le même produit (M5)")
        void doublon() {
            casDeLaMedication().consigner(infirmiere(), consignation("02245678", "Metoprolol", null));

            assertThatThrownBy(() -> casDeLaMedication().consigner(infirmiere(),
                    consignation("02245678", "Metoprolol", null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("dose double");
        }

        @Test
        @DisplayName("accepte de reconsigner un produit dont le traitement a été arrêté")
        void reprisApresArret() {
            List<VuesDuDossierDeSante.VueMedication> profil = casDeLaMedication()
                    .consigner(infirmiere(), consignation("02245678", "Metoprolol", null));
            casDeLaMedication().arreter(infirmiere(), new TenirLeProfilMedicamenteux.Arret(
                    UUID.fromString(profil.get(0).identifiant()), MAINTENANT, "Bradycardie"));

            assertThatCode(() -> casDeLaMedication().consigner(infirmiere(),
                    consignation("02245678", "Metoprolol", null))).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("refuse un produit auquel la personne est allergique, sauf dérogation motivée (M6)")
        void rapprochementAvecLesAllergies() {
            casDesAllergies().consigner(infirmiere(), new TenirLesAllergies.Consignation(USAGER,
                    "Pénicilline", referentiels.categorie(CAPITALE, "MEDICAMENT"), referentiels.criticite(CAPITALE, "POTENTIELLEMENT_FATALE"),
                    "Œdème de Quincke"));

            assertThatThrownBy(() -> casDeLaMedication().consigner(infirmiere(),
                    consignation("02330044", "Pénicilline V", null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("allergie à « Pénicilline »");

            List<VuesDuDossierDeSante.VueMedication> profil = casDeLaMedication()
                    .consigner(infirmiere(), consignation("02330044", "Pénicilline V",
                            "Désensibilisation supervisée en allergologie"));
            assertThat(profil.get(0).derogee()).isTrue();
            assertThat(profil.get(0).derogationAllergie())
                    .isEqualTo("Désensibilisation supervisée en allergologie");
        }

        @Test
        @DisplayName("ne s'oppose plus à un produit dont l'allergie a été infirmée")
        void allergieInfirmee() {
            TenirLesAllergies.VoletAllergique volet = casDesAllergies().consigner(infirmiere(),
                    new TenirLesAllergies.Consignation(USAGER, "Pénicilline",
                            referentiels.categorie(CAPITALE, "MEDICAMENT"), referentiels.criticite(CAPITALE, "SEVERE"), "Urticaire"));
            casDesAllergies().reviser(infirmiere(), new TenirLesAllergies.Revision(
                    UUID.fromString(volet.allergies().get(0).identifiant()),
                    StatutAllergie.INFIRMEE, null, null, "Bilan négatif"));

            assertThatCode(() -> casDeLaMedication().consigner(infirmiere(),
                    consignation("02330044", "Pénicilline V", null))).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("s'arrête avec son motif, et sort des traitements actifs")
        void arret() {
            List<VuesDuDossierDeSante.VueMedication> profil = casDeLaMedication()
                    .consigner(infirmiere(), consignation("02245678", "Metoprolol", null));

            List<VuesDuDossierDeSante.VueMedication> apres = casDeLaMedication().arreter(
                    infirmiere(), new TenirLeProfilMedicamenteux.Arret(
                            UUID.fromString(profil.get(0).identifiant()), MAINTENANT,
                            "Bradycardie symptomatique"));

            assertThat(apres.get(0).active()).isFalse();
            assertThat(apres.get(0).motifDArret()).isEqualTo("Bradycardie symptomatique");
            assertThat(apres.get(0).arreteePar()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("propose les produits à partir de trois caractères, et rien en deçà")
        void autocompletion() {
            assertThat(casDeLaMedication().chercherUnProduit(infirmiere(), "Me")).isEmpty();
            assertThat(casDeLaMedication().chercherUnProduit(infirmiere(), null)).isEmpty();
            assertThat(casDeLaMedication().chercherUnProduit(infirmiere(), "met"))
                    .extracting(TenirLeProfilMedicamenteux.VueProduit::libelle)
                    .containsExactly("Metoprolol 50 mg, comprimé");
        }

        @Test
        @DisplayName("place les traitements actifs en tête du profil")
        void triDuProfil() {
            List<VuesDuDossierDeSante.VueMedication> profil = casDeLaMedication()
                    .consigner(infirmiere(), consignation("02245678", "Metoprolol", null));
            casDeLaMedication().arreter(infirmiere(), new TenirLeProfilMedicamenteux.Arret(
                    UUID.fromString(profil.get(0).identifiant()), MAINTENANT, "Bradycardie"));
            casDeLaMedication().consigner(infirmiere(),
                    consignation(null, "Furosémide 40 mg", null));

            assertThat(casDeLaMedication().consulter(infirmiere(), USAGER))
                    .extracting(VuesDuDossierDeSante.VueMedication::active)
                    .containsExactly(true, false);
        }

        @Test
        @DisplayName("n'est pas modifiable par le pilotage, ni depuis un autre établissement")
        void habilitationsEtCloisonnement() {
            assertThatThrownBy(() -> casDeLaMedication().consigner(pilote(),
                    consignation(null, "Metoprolol", null))).isInstanceOf(AccesRefuse.class);

            assertThatThrownBy(() -> casDeLaMedication().consigner(dAilleurs(), consignation(null, "Metoprolol", null)))
                    .as("C-2026-006").isInstanceOf(UsagerHorsDeLEtablissement.class);
            assertThat(medication.contenu).as("aucune ligne orpheline").isEmpty();

            casDeLaMedication().consigner(infirmiere(), consignation(null, "Metoprolol", null));
            ContexteAutorisation ailleurs = contexte("inf.abitibi", ABITIBI, Role.ROLE_TS_INTERVENANT);
            assertThat(casDeLaMedication().consulter(ailleurs, USAGER)).isEmpty();
        }

        private TenirLeProfilMedicamenteux.Consignation consignation(String code,
                                                                      String denomination,
                                                                      String derogation) {
            return new TenirLeProfilMedicamenteux.Consignation(USAGER, code, denomination,
                    "1 comprimé par jour", referentiels.voie(CAPITALE, "ORALE"),
                    referentiels.source(CAPITALE, "PRESCRIPTION"), "Dre Gagnon", AVANT, derogation);
        }
    }

    @Nested
    @DisplayName("Les consultations")
    class Consultations {

        @Test
        @DisplayName("se consignent avec leurs signes vitaux et le référentiel appliqué")
        void consignation() {
            VuesDuDossierDeSante.VueConsultation vue = casDesConsultations().consigner(infirmiere(),
                    consignation(null));

            assertThat(vue.type()).isEqualTo(referentiels.valeur(CAPITALE, Consultation.REFERENTIEL_DU_TYPE,
                    "TELECONSULTATION").toString());
            assertThat(vue.typeLibelle()).isEqualTo("Téléconsultation");
            assertThat(vue.statut()).isEqualTo("EN_COURS");
            assertThat(vue.faitFoi()).isFalse();
            assertThat(vue.referentielCode()).isEqualTo("MPOC-EXACERB");
            assertThat(vue.referentielVersion()).isEqualTo(4);
            assertThat(vue.signesVitaux().lignes())
                    .anyMatch(ligne -> ligne.contains("38.2 °C") && ligne.contains("axillaire"));
        }

        @Test
        @DisplayName("figent le contexte clinique à la clôture, non à l'ouverture (C4, AD-34)")
        void contexteFigeALaCloture() {
            casDesProblemes().consigner(infirmiere(), new TenirLaListeDesProblemes.Consignation(
                    USAGER, "MPOC", SystemeDeCodage.CIM_10, "J44", AVANT, null));
            casDeLaMedication().consigner(infirmiere(),
                    new TenirLeProfilMedicamenteux.Consignation(USAGER, null, "Tiotropium 18 µg",
                            "1 inhalation le matin", referentiels.voie(CAPITALE, "INHALEE"),
                            referentiels.source(CAPITALE, "PRESCRIPTION"), "Dre Gagnon", AVANT, null));
            casDesAllergies().consigner(infirmiere(), new TenirLesAllergies.Consignation(USAGER,
                    "Pénicilline", referentiels.categorie(CAPITALE, "MEDICAMENT"), referentiels.criticite(CAPITALE, "POTENTIELLEMENT_FATALE"),
                    "Œdème"));

            VuesDuDossierDeSante.VueConsultation ouverte =
                    casDesConsultations().consigner(infirmiere(), consignation(null));
            assertThat(ouverte.problemesFiges()).isEmpty();

            VuesDuDossierDeSante.VueConsultation close = casDesConsultations().clore(infirmiere(),
                    new TenirLesConsultations.Cloture(UUID.fromString(ouverte.identifiant()),
                            "Exacerbation légère", referentiels.niveauDUrgence(CAPITALE, "CONSULTATION_SOUS_24H"),
                            "Visite demain matin"));

            assertThat(close.statut()).isEqualTo("CLOSE");
            assertThat(close.faitFoi()).isTrue();
            assertThat(close.problemesFiges()).containsExactly("MPOC (CIM-10 J44)");
            assertThat(close.medicationFigee())
                    .containsExactly("Tiotropium 18 µg — 1 inhalation le matin");
            assertThat(close.allergiesFigees())
                    .containsExactly("Pénicilline — potentiellement fatale");
        }

        @Test
        @DisplayName("gardent leur contexte figé quand le dossier change ensuite")
        void contexteInsensibleAuxChangementsUlterieurs() {
            VuesDuDossierDeSante.VueProbleme probleme = casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "MPOC", SystemeDeCodage.CIM_10,
                            "J44", AVANT, null));
            VuesDuDossierDeSante.VueConsultation ouverte =
                    casDesConsultations().consigner(infirmiere(), consignation(null));
            casDesConsultations().clore(infirmiere(), new TenirLesConsultations.Cloture(
                    UUID.fromString(ouverte.identifiant()), "Constat", referentiels.niveauDUrgence(CAPITALE, "SURVEILLANCE"),
                    null));

            casDesProblemes().resoudre(infirmiere(), new TenirLaListeDesProblemes.Resolution(
                    UUID.fromString(probleme.identifiant()), MAINTENANT));

            VuesDuDossierDeSante.VueConsultation apres =
                    casDesConsultations().consulter(infirmiere(), USAGER).get(0);
            assertThat(apres.problemesFiges()).containsExactly("MPOC (CIM-10 J44)");
        }

        @Test
        @DisplayName("se rectifient sans effacer : l'ancienne demeure, marquée")
        void rectification() {
            VuesDuDossierDeSante.VueConsultation origine =
                    casDesConsultations().consigner(infirmiere(), consignation(null));
            casDesConsultations().clore(infirmiere(), new TenirLesConsultations.Cloture(
                    UUID.fromString(origine.identifiant()), "Constat erroné",
                    referentiels.niveauDUrgence(CAPITALE, "AUCUNE_URGENCE"), null));

            VuesDuDossierDeSante.VueConsultation rectification = casDesConsultations()
                    .consigner(infirmiere(), consignation(UUID.fromString(origine.identifiant())));

            assertThat(rectification.consultationRectifiee()).isEqualTo(origine.identifiant());
            List<VuesDuDossierDeSante.VueConsultation> liste =
                    casDesConsultations().consulter(infirmiere(), USAGER);
            assertThat(liste).hasSize(2);
            assertThat(liste).filteredOn(vue -> vue.identifiant().equals(origine.identifiant()))
                    .allMatch(vue -> "RECTIFIEE".equals(vue.statut()) && !vue.faitFoi());
        }

        @Test
        @DisplayName("ne se rectifient pas tant qu'elles sont ouvertes")
        void rectificationSurConsultationOuverte() {
            VuesDuDossierDeSante.VueConsultation ouverte =
                    casDesConsultations().consigner(infirmiere(), consignation(null));

            assertThatThrownBy(() -> casDesConsultations().consigner(infirmiere(),
                    consignation(UUID.fromString(ouverte.identifiant()))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("encore en cours");
        }

        @Test
        @DisplayName("ne se consignent pas depuis le pilotage, ni depuis un autre établissement")
        void habilitationsEtCloisonnement() {
            assertThatThrownBy(() -> casDesConsultations().consigner(pilote(), consignation(null)))
                    .isInstanceOf(AccesRefuse.class);

            assertThatThrownBy(() -> casDesConsultations().consigner(dAilleurs(), consignation(null)))
                    .as("C-2026-006").isInstanceOf(UsagerHorsDeLEtablissement.class);
            assertThat(consultations.contenu).as("aucune ligne orpheline").isEmpty();

            casDesConsultations().consigner(infirmiere(), consignation(null));
            ContexteAutorisation ailleurs = contexte("inf.abitibi", ABITIBI, Role.ROLE_TS_INTERVENANT);
            assertThat(casDesConsultations().consulter(ailleurs, USAGER)).isEmpty();
        }

        private TenirLesConsultations.Consignation consignation(UUID rectifiee) {
            return new TenirLesConsultations.Consignation(USAGER,
                    referentiels.valeur(CAPITALE, Consultation.REFERENTIEL_DU_TYPE, "TELECONSULTATION"),
                    "Essoufflement depuis trois jours",
                    MAINTENANT.minus(Duration.ofHours(3)),
                    new SignesVitaux(new BigDecimal("38.2"), new IdentifiantValeur(referentiels.valeur(CAPITALE,
                            SignesVitaux.REFERENTIEL_DE_LA_VOIE, "AXILLAIRE")), 138, 82,
                            96, 22, 89, null, null),
                    "MPOC-EXACERB", "Exacerbation de MPOC", 4, rectifiee);
        }
    }

    @Nested
    @DisplayName("Le résumé transmis aux autres contextes")
    class Resume {

        private ResumerLeDossierDeSante resumer() {
            return new ResumerLeDossierDeSante(problemes, allergies, medication, referentiels.consultation());
        }

        @Test
        @DisplayName("ne porte que ce qui est actif et opposable")
        void contenu() {
            casDesProblemes().consigner(infirmiere(), new TenirLaListeDesProblemes.Consignation(
                    USAGER, "MPOC", SystemeDeCodage.CIM_10, "J44", AVANT, null));
            VuesDuDossierDeSante.VueProbleme resolu = casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "Pneumonie",
                            SystemeDeCodage.CIM_10, "J18", AVANT, null));
            casDesProblemes().resoudre(infirmiere(), new TenirLaListeDesProblemes.Resolution(
                    UUID.fromString(resolu.identifiant()), MAINTENANT));

            casDesAllergies().consigner(infirmiere(), new TenirLesAllergies.Consignation(USAGER,
                    "Pénicilline", referentiels.categorie(CAPITALE, "MEDICAMENT"), referentiels.criticite(CAPITALE, "POTENTIELLEMENT_FATALE"),
                    "Œdème"));
            casDeLaMedication().consigner(infirmiere(),
                    new TenirLeProfilMedicamenteux.Consignation(USAGER, null, "Tiotropium 18 µg",
                            "1 inhalation le matin", referentiels.voie(CAPITALE, "INHALEE"),
                            referentiels.source(CAPITALE, "PRESCRIPTION"), "Dre Gagnon", AVANT, null));

            var resume = resumer().resume(infirmiere(), USAGER);

            assertThat(resume.problemesActifs()).hasSize(1);
            assertThat(resume.problemesActifs().get(0)).contains("MPOC").contains("CIM-10 J44");
            assertThat(resume.allergies()).hasSize(1);
            assertThat(resume.medicationActive()).hasSize(1);
            assertThat(resume.statutAllergique()).isEqualTo("Allergies documentées");
            assertThat(resume.estVide()).isFalse();
        }

        @Test
        @DisplayName("chaque ligne se lit seule : substance, catégorie, criticité, posologie, voie")
        void chaqueLigneSeLitSeule() {
            /*
             * Ce résumé est ce qui part au rédacteur de l'aide à l'interprétation, et il part
             * <em>sans</em> le dossier. Une ligne réduite au nom du produit n'apprend rien à qui
             * doit juger : « Metoprolol » ne dit ni la dose, ni la voie, ni depuis quand — trois
             * éléments qui changent la lecture d'une bradycardie.
             */
            casDesAllergies().consigner(infirmiere(), new TenirLesAllergies.Consignation(USAGER,
                    "Pénicilline", referentiels.categorie(CAPITALE, "MEDICAMENT"), referentiels.criticite(CAPITALE, "SEVERE"), "Urticaire"));
            casDeLaMedication().consigner(infirmiere(),
                    new TenirLeProfilMedicamenteux.Consignation(USAGER, null, "Metoprolol",
                            "1 comprimé", referentiels.voie(CAPITALE, "ORALE"),
                            referentiels.source(CAPITALE, "PRESCRIPTION"), "Dre Gagnon", AVANT, null));

            var resume = resumer().resume(infirmiere(), USAGER);

            assertThat(resume.allergies()).singleElement().satisfies(ligne ->
                    assertThat(ligne)
                            .contains("Pénicilline")
                            .contains("(Médicament)")
                            .contains("— Sévère"));
            assertThat(resume.medicationActive()).singleElement().satisfies(ligne ->
                    assertThat(ligne)
                            .contains("Metoprolol")
                            .contains("1 comprimé")
                            .contains("voie orale"));
        }

        @Test
        @DisplayName("une allergie infirmée quitte le résumé : elle n'est plus opposable")
        void allergieInfirmeeExclue() {
            /*
             * Une allergie déclarée puis infirmée demeure au dossier — la traçabilité l'exige — mais
             * elle ne s'oppose plus à rien. La laisser au résumé ferait écarter un traitement
             * indiqué au motif d'une allergie qu'on a précisément établi ne pas exister.
             */
            VuesDuDossierDeSante.VueAllergie infirmee = casDesAllergies().consigner(infirmiere(),
                    new TenirLesAllergies.Consignation(USAGER, "Pénicilline",
                            referentiels.categorie(CAPITALE, "MEDICAMENT"), referentiels.criticite(CAPITALE, "SEVERE"), "Urticaire"))
                    .allergies().getFirst();
            casDesAllergies().consigner(infirmiere(), new TenirLesAllergies.Consignation(USAGER,
                    "Arachide", referentiels.categorie(CAPITALE, "ALIMENT"), referentiels.criticite(CAPITALE, "POTENTIELLEMENT_FATALE"),
                    "Œdème"));

            casDesAllergies().reviser(infirmiere(), new TenirLesAllergies.Revision(
                    UUID.fromString(infirmee.identifiant()), StatutAllergie.INFIRMEE,
                    referentiels.criticite(CAPITALE, "LEGERE"), null, "épreuve cutanée négative"));

            assertThat(resumer().resume(infirmiere(), USAGER).allergies())
                    .singleElement()
                    .asString()
                    .contains("Arachide");
        }

        @Test
        @DisplayName("un problème résolu quitte le résumé : il n'est plus actif")
        void problemeResoluExclu() {
            // Le résumé dit l'état *courant*. Y laisser une pneumonie guérie ferait raisonner le
            // lecteur sur une situation qui n'existe plus.
            VuesDuDossierDeSante.VueProbleme probleme = casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "Pneumonie",
                            SystemeDeCodage.CIM_10, "J18", AVANT, null));
            casDesProblemes().consigner(infirmiere(), new TenirLaListeDesProblemes.Consignation(
                    USAGER, "MPOC", SystemeDeCodage.CIM_10, "J44", AVANT, null));

            casDesProblemes().resoudre(infirmiere(), new TenirLaListeDesProblemes.Resolution(
                    UUID.fromString(probleme.identifiant()), MAINTENANT));

            assertThat(resumer().resume(infirmiere(), USAGER).problemesActifs())
                    .singleElement()
                    .asString()
                    .contains("MPOC");
        }

        @Test
        @DisplayName("ne contient aucun identifiant direct — il est fait pour sortir du système")
        void aucunIdentifiantDirect() {
            casDesProblemes().consigner(infirmiere(), new TenirLaListeDesProblemes.Consignation(
                    USAGER, "MPOC", SystemeDeCodage.CIM_10, "J44", AVANT, null));

            var resume = resumer().resume(infirmiere(), USAGER);
            String texte = String.join(" ", resume.problemesActifs()) + " "
                    + String.join(" ", resume.allergies()) + " "
                    + String.join(" ", resume.medicationActive());

            assertThat(texte).doesNotContain(USAGER.toString()).doesNotContain("11111111");
        }

        @Test
        @DisplayName("est vide sur un dossier neuf, et le dit sans ambiguïté")
        void dossierNeuf() {
            var resume = resumer().resume(infirmiere(), USAGER);

            assertThat(resume.estVide()).isTrue();
            assertThat(resume.statutAllergique()).isEqualTo("Allergies non documentées");
        }
    }

    @Nested
    @DisplayName("La chronologie")
    class Chronologie {

        private ConsulterLaChronologie casDeLaChronologie() {
            return new ConsulterLaChronologie(new ConsulterLaChronologie.Depots(problemes, allergies,
                    medication, consultations, new VoletsDuTelesuivi(mesures, alertes, syntheses)), PorteesDEssai.duDossier(consentements, INSCRIPTIONS, horloge),
                    referentiels.consultation());
        }

        @Test
        @DisplayName("rassemble les sources et ordonne sur la survenue clinique, non sur la saisie")
        void ordreDeSurvenue() {
            casDesProblemes().consigner(infirmiere(), new TenirLaListeDesProblemes.Consignation(
                    USAGER, "MPOC", SystemeDeCodage.CIM_10, "J44",
                    MAINTENANT.minus(Duration.ofDays(300)), null));
            casDesAllergies().consigner(infirmiere(), new TenirLesAllergies.Consignation(USAGER,
                    "Pénicilline", referentiels.categorie(CAPITALE, "MEDICAMENT"), referentiels.criticite(CAPITALE, "SEVERE"), "Urticaire"));
            casDesConsultations().consigner(infirmiere(), new TenirLesConsultations.Consignation(
                    USAGER, referentiels.valeur(CAPITALE, Consultation.REFERENTIEL_DU_TYPE, "APPEL_DE_SUIVI"), "Suivi",
                    MAINTENANT.minus(Duration.ofDays(2)), null, null, null, null, null));

            List<ConsulterLaChronologie.Entree> entrees =
                    casDeLaChronologie().executer(infirmiere(), USAGER);

            assertThat(entrees).hasSize(3);
            assertThat(entrees).extracting(ConsulterLaChronologie.Entree::survenueA)
                    .isSortedAccordingTo(java.util.Comparator.reverseOrder());
            assertThat(entrees).extracting(ConsulterLaChronologie.Entree::nature)
                    .contains(ConsulterLaChronologie.Nature.PROBLEME,
                            ConsulterLaChronologie.Nature.ALLERGIE,
                            ConsulterLaChronologie.Nature.CONSULTATION);
        }

        @Test
        @DisplayName("une lecture d'aide à l'interprétation figure dans la chronologie, signée")
        void syntheseDansLaChronologie() {
            var synthese = new ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique(
                    UUID.randomUUID(), USAGER, CAPITALE,
                    ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique.Declencheur
                            .DEMANDE_PROFESSIONNELLE,
                    MAINTENANT.minus(Duration.ofHours(3)), MAINTENANT.minus(Duration.ofDays(3)),
                    MAINTENANT.minus(Duration.ofHours(3)), 4,
                    ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation.A_SURVEILLER,
                    "Saturation en baisse.", "Votre équipe va regarder vos mesures.",
                    List.of(new ca.vinaitsolution.telesoin.domain.interpretation.Observation(
                            "Saturation", "Baisse de 3 points", "4 mesures")),
                    List.of(), List.of(), "Interprète local v1", null);
            syntheses.enregistrer(synthese);

            List<ConsulterLaChronologie.Entree> entrees =
                    casDeLaChronologie().executer(infirmiere(), USAGER);

            assertThat(entrees).filteredOn(e -> e.nature() == ConsulterLaChronologie.Nature.INTERPRETATION)
                    .singleElement()
                    .satisfies(e -> {
                        assertThat(e.titre()).isEqualTo(
                                ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation
                                        .A_SURVEILLER.libelle());
                        assertThat(e.survenueA()).isEqualTo(MAINTENANT.minus(Duration.ofHours(3)));
                    });
        }

        @Test
        @DisplayName("produit une entrée distincte pour la résolution et pour l'arrêt")
        void entreesDeFin() {
            VuesDuDossierDeSante.VueProbleme probleme = casDesProblemes().consigner(infirmiere(),
                    new TenirLaListeDesProblemes.Consignation(USAGER, "Pneumonie",
                            SystemeDeCodage.CIM_10, "J18", AVANT, null));
            casDesProblemes().resoudre(infirmiere(), new TenirLaListeDesProblemes.Resolution(
                    UUID.fromString(probleme.identifiant()), MAINTENANT));

            List<VuesDuDossierDeSante.VueMedication> profil = casDeLaMedication()
                    .consigner(infirmiere(), new TenirLeProfilMedicamenteux.Consignation(USAGER,
                            null, "Metoprolol", "1 comprimé", referentiels.voie(CAPITALE, "ORALE"),
                            referentiels.source(CAPITALE, "RELEVE_PHARMACIE"), null, AVANT, null));
            casDeLaMedication().arreter(infirmiere(), new TenirLeProfilMedicamenteux.Arret(
                    UUID.fromString(profil.get(0).identifiant()), MAINTENANT, "Bradycardie"));

            List<ConsulterLaChronologie.Entree> entrees =
                    casDeLaChronologie().executer(infirmiere(), USAGER);

            assertThat(entrees).extracting(ConsulterLaChronologie.Entree::titre)
                    .contains("Pneumonie", "Résolution — Pneumonie", "Début — Metoprolol",
                            "Arrêt — Metoprolol");
        }

        @Test
        @DisplayName("les sept sources y figurent, mesures, alertes et lectures comprises")
        void septSources() {
            /*
             * Les quatre premières sources étaient éprouvées ; les trois dernières — mesures,
             * alertes, lectures assistées — ne l'étaient pas. Or c'est précisément leur assemblage
             * qui fait l'intérêt de l'écran : voir une alerte tomber deux heures après une mesure,
             * et une lecture rédigée le lendemain, raconte une histoire que trois écrans séparés ne
             * racontent pas.
             */
            casDesProblemes().consigner(infirmiere(), new TenirLaListeDesProblemes.Consignation(
                    USAGER, "MPOC", SystemeDeCodage.CIM_10, "J44", AVANT, null));
            mesures.enregistrer(Mesure.automatique(USAGER, CAPITALE,
                    Parametre.SATURATION_OXYGENE, new java.math.BigDecimal("88"),
                    MAINTENANT.minus(Duration.ofHours(6)), MAINTENANT.minus(Duration.ofHours(6)),
                    "OXY-1"));
            alertes.enregistrer(Alerte.generer(new SignalementAlerte(USAGER, CAPITALE, "SPO2-BAS",
                    "Saturation sous le plancher", NiveauAlerte.URGENTE,
                    Parametre.SATURATION_OXYGENE, new java.math.BigDecimal("88"), null, 1,
                    UUID.randomUUID(), null), MAINTENANT.minus(Duration.ofHours(4))));

            List<ConsulterLaChronologie.Entree> entrees =
                    casDeLaChronologie().executer(infirmiere(), USAGER);

            assertThat(entrees).extracting(ConsulterLaChronologie.Entree::nature)
                    .contains(ConsulterLaChronologie.Nature.PROBLEME,
                            ConsulterLaChronologie.Nature.MESURE,
                            ConsulterLaChronologie.Nature.ALERTE);
            assertThat(entrees).extracting(ConsulterLaChronologie.Entree::survenueA)
                    .as("l'ordre reste chronologique quand les sources se mêlent")
                    .isSortedAccordingTo(java.util.Comparator.reverseOrder());
        }

        @Test
        @DisplayName("est refusée à qui n'a aucun titre sur le dossier")
        void habilitation() {
            ContexteAutorisation etranger = contexte("magasinier", CAPITALE, Role.ROLE_TS_PARC);
            assertThatThrownBy(() -> casDeLaChronologie().executer(etranger, USAGER))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("nomme lisiblement chacune de ses natures")
        void natures() {
            for (ConsulterLaChronologie.Nature nature : ConsulterLaChronologie.Nature.values()) {
                assertThat(nature.libelle()).isNotBlank();
            }
        }
    }
}
