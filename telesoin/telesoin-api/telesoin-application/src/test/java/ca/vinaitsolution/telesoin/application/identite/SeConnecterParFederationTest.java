package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.AucuneFederation;
import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.FournisseurDIdentite;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Connexion par un fournisseur d'identité externe.
 *
 * <p>Ce qui est éprouvé ici n'est pas « la fédération fonctionne » — cela ne peut l'être sans
 * fournisseur réel, et c'est dit ailleurs. C'est <strong>ce que la fédération ne doit pas
 * permettre</strong> : créer un compte, hériter de rôles venus d'un annuaire, contourner une
 * désactivation, sauter le second facteur, ou faire aboutir chez nous une autorisation obtenue
 * ailleurs.
 *
 * <p>Chacun de ces contournements ouvrirait un accès à des dossiers de santé sans qu'aucune panne
 * ne le signale. Ce sont donc eux qui sont écrits, pas le chemin heureux.
 */
class SeConnecterParFederationTest {

    private static final IdentifiantEtablissement SQ_CN =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-08-25T12:00:00Z");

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

    /** Fournisseur d'essai : il atteste ce qu'on lui a dit d'attester, et rien de plus. */
    private static final class FournisseurDEssai implements FournisseurDIdentite {
        private final Map<String, String> attestations = new HashMap<>();
        private final List<String> etatsRecus = new ArrayList<>();

        @Override
        public boolean estConfigure() {
            return true;
        }

        @Override
        public String adresseDAutorisation(String etat) {
            return "https://fournisseur.exemple.quebec/autoriser?state=" + etat;
        }

        @Override
        public Optional<String> identifiantAtteste(String code, String etat) {
            etatsRecus.add(etat);
            return Optional.ofNullable(attestations.get(code));
        }

        @Override
        public String libelle() {
            return "Annuaire de l'établissement";
        }
    }

    private static final class ComptesEnMemoire implements DepotComptes {
        private final Map<String, CompteUtilisateur> contenu = new HashMap<>();

        @Override
        public Optional<CompteUtilisateur> parIdentifiantDeConnexion(String identifiant) {
            return Optional.ofNullable(
                    contenu.get(identifiant == null ? "" : identifiant.toLowerCase()));
        }

        @Override
        public List<CompteUtilisateur> deLEtablissement(ContexteAutorisation contexte,
                                                        IdentifiantEtablissement etablissement) {
            return List.copyOf(contenu.values());
        }

        @Override
        public void enregistrer(CompteUtilisateur compte) {
            contenu.put(compte.identifiant(), compte);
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

    private static final class FacteursEnMemoire implements DepotSecondsFacteurs {
        private final Map<String, SecondFacteur> contenu = new HashMap<>();

        @Override
        public Optional<SecondFacteur> parCompte(String identifiantCompte) {
            return Optional.ofNullable(contenu.get(identifiantCompte));
        }

        @Override
        public void enregistrer(SecondFacteur facteur) {
            contenu.put(facteur.identifiantCompte(), facteur);
        }

        @Override
        public void retirer(String identifiantCompte) {
            contenu.remove(identifiantCompte);
        }
    }

    private FournisseurDEssai fournisseur;
    private ComptesEnMemoire comptes;
    private EtablissementsEnMemoire etablissements;
    private FacteursEnMemoire facteurs;
    private SeConnecterParFederation seConnecter;

    /** Générateur d'essai : les états se suivent, ce qui rend chaque aller-retour reconnaissable. */
    private int compteur;

    @BeforeEach
    void preparer() {
        compteur = 0;
        fournisseur = new FournisseurDEssai();
        comptes = new ComptesEnMemoire();
        etablissements = new EtablissementsEnMemoire();
        facteurs = new FacteursEnMemoire();
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        GenerateurDEtat generateur = () -> "etat-" + (++compteur);

        etablissements.enregistrer(Etablissement.inscrire(SQ_CN, "Capitale-Nationale", "essai", MAINTENANT));
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                "inf.tremblay", null, SQ_CN, "Julie Tremblay",
                EnumSet.of(Role.ROLE_TS_INTERVENANT), EMPREINTES.calculer("MotDePasseAssezLong!"),
                false), MAINTENANT));

        CalculTotp calcul = (secret, pas) -> "C" + pas;
        OuvrirUneSession ouvrir = new OuvrirUneSession(facteurs, calcul, comptes, etablissements,
                EMPREINTES, horloge);
        seConnecter = new SeConnecterParFederation(fournisseur, generateur, comptes, etablissements,
                facteurs, ouvrir, horloge);
    }

    @Nested
    @DisplayName("Sans fédération configurée")
    class SansFederation {

        private SeConnecterParFederation sans() {
            Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
            return new SeConnecterParFederation(new AucuneFederation(), () -> "etat", comptes,
                    etablissements, facteurs,
                    new OuvrirUneSession(facteurs, (secret, pas) -> "C" + pas, comptes, etablissements,
                            EMPREINTES, horloge), horloge);
        }

        @Test
        void l_ecran_de_connexion_n_offre_rien() {
            // Le défaut n'est pas neutre : c'est le seul réglage sous lequel l'ouverture de session
            // ne dépend d'aucun service extérieur. Il doit être atteint sans que personne n'écrive
            // quoi que ce soit.
            SeConnecterParFederation.Offre offre = sans().offre();

            assertThat(offre.disponible()).isFalse();
            assertThat(offre.libelle()).isEmpty();
        }

        @Test
        void un_retour_fabrique_de_toutes_pieces_n_ouvre_rien() {
            /*
             * Le contrôle qui compte le plus dans cette classe.
             *
             * Sans fédération configurée, l'adresse de retour existe quand même — elle est câblée
             * sans condition. Si elle acceptait un code et un état inventés, la plateforme entière
             * s'ouvrirait sur une adresse que personne ne croit active.
             */
            assertThatThrownBy(() -> sans().achever("code", "etat", "etat"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        void il_n_y_a_nulle_part_ou_envoyer_la_personne() {
            assertThatThrownBy(() -> sans().commencer())
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("Aucun fournisseur");
        }
    }

    @Nested
    @DisplayName("Aller-retour")
    class AllerRetour {

        @Test
        void le_depart_retient_un_etat_imprevisible_et_l_emporte_dans_l_adresse() {
            SeConnecterParFederation.Depart premier = seConnecter.commencer();
            SeConnecterParFederation.Depart second = seConnecter.commencer();

            assertThat(premier.adresse()).contains("state=" + premier.etat());
            // Deux départs, deux états : un état réutilisé permettrait de rejouer un retour.
            assertThat(second.etat()).isNotEqualTo(premier.etat());
        }

        @Test
        void un_etat_qui_ne_concorde_pas_fait_echouer_le_retour() {
            /*
             * C'est ce contrôle, et lui seul, qui empêche un tiers de faire aboutir chez nous une
             * autorisation qu'il a obtenue ailleurs — une session s'ouvrirait alors sans que
             * personne ne l'ait demandée depuis cet appareil.
             */
            fournisseur.attestations.put("bon-code", "inf.tremblay");

            assertThatThrownBy(() -> seConnecter.achever("bon-code", "etat-de-l-attaquant",
                    "etat-attendu")).isInstanceOf(AccesRefuse.class);
        }

        @Test
        void un_etat_absent_de_la_session_fait_echouer_le_retour() {
            // Une session sans état en cours n'a pas commencé de fédération. Accepter reviendrait
            // à ne comparer l'état qu'à lui-même.
            fournisseur.attestations.put("bon-code", "inf.tremblay");

            assertThatThrownBy(() -> seConnecter.achever("bon-code", null, null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.achever("bon-code", "  ", "  "))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        void un_code_manquant_fait_echouer_le_retour() {
            assertThatThrownBy(() -> seConnecter.achever(null, "etat", "etat"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.achever("", "etat", "etat"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        void une_attestation_illisible_fait_echouer_le_retour() {
            // Le fournisseur n'a rien attesté d'exploitable : l'absence vaut refus, jamais
            // « on verra bien ».
            assertThatThrownBy(() -> seConnecter.achever("code-inconnu", "etat", "etat"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        void une_identite_attestee_ouvre_la_session_du_compte_correspondant() {
            fournisseur.attestations.put("bon-code", "INF.Tremblay");

            OuvrirUneSession.PremiereEtape etape =
                    seConnecter.achever("bon-code", "etat", "etat");

            assertThat(etape.secondFacteurExige()).isFalse();
            assertThat(etape.session().nomAffichage()).isEqualTo("Julie Tremblay");
            // Les rôles viennent du compte, jamais du jeton : un groupe renommé dans l'annuaire ne
            // doit ni ouvrir ni fermer de dossiers ici.
            assertThat(etape.session().roles()).containsExactly("ROLE_TS_INTERVENANT");
            assertThat(etape.session().etablissement()).isEqualTo(SQ_CN.code());
        }

        @Test
        void l_etat_recu_est_celui_transmis_au_fournisseur() {
            // Le code s'échange contre un jeton en présentant l'état : le transmettre modifié
            // ferait refuser l'échange par un fournisseur conforme.
            fournisseur.attestations.put("bon-code", "inf.tremblay");

            seConnecter.achever("bon-code", "etat-partage", "etat-partage");

            assertThat(fournisseur.etatsRecus).containsExactly("etat-partage");
        }
    }

    @Nested
    @DisplayName("Ce que la fédération ne permet pas")
    class CeQuElleNePermetPas {

        @Test
        void aucun_compte_n_est_cree_a_la_volee() {
            /*
             * Provisionner à la volée paraîtrait commode et serait grave : quiconque figure dans
             * l'annuaire — un stagiaire, un sous-traitant, un compte de service — entrerait dans un
             * outil qui donne accès à des dossiers de santé, sans que personne ne l'y ait admis.
             */
            fournisseur.attestations.put("bon-code", "nouvelle.personne");

            assertThatThrownBy(() -> seConnecter.achever("bon-code", "etat", "etat"))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(comptes.parIdentifiantDeConnexion("nouvelle.personne")).isEmpty();
        }

        @Test
        void un_compte_desactive_le_reste_quelle_que_soit_la_porte() {
            // Sinon la fédération deviendrait le moyen de contourner une désactivation — le geste
            // même par lequel une administration retire un accès.
            CompteUtilisateur compte =
                    comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow();
            compte.desactiver();
            comptes.enregistrer(compte);
            fournisseur.attestations.put("bon-code", "inf.tremblay");

            assertThatThrownBy(() -> seConnecter.achever("bon-code", "etat", "etat"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        void un_etablissement_debranche_n_ouvre_plus_de_session() {
            etablissements.enregistrer(etablissements.parIdentifiant(SQ_CN).orElseThrow().suspendre());
            fournisseur.attestations.put("bon-code", "inf.tremblay");

            assertThatThrownBy(() -> seConnecter.achever("bon-code", "etat", "etat"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        void un_etablissement_inconnu_n_ouvre_pas_de_session() {
            // Un compte dont l'établissement n'existe plus au registre ne doit pas entrer par
            // défaut : c'est l'établissement qui porte le cloisonnement des dossiers.
            EtablissementsEnMemoire vides = new EtablissementsEnMemoire();
            Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
            SeConnecterParFederation sansRegistre = new SeConnecterParFederation(fournisseur,
                    () -> "etat", comptes, vides, facteurs,
                    new OuvrirUneSession(facteurs, (secret, pas) -> "C" + pas, comptes, vides,
                            EMPREINTES, horloge), horloge);
            fournisseur.attestations.put("bon-code", "inf.tremblay");

            assertThatThrownBy(() -> sansRegistre.achever("bon-code", "etat", "etat"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        void le_second_facteur_local_reste_exige() {
            /*
             * Le fournisseur a peut-être demandé un second facteur de son côté ; nous n'en avons
             * aucune preuve exploitable, et une preuve que l'on ne vérifie pas ne vaut rien. Lever
             * le facteur ici offrirait un contournement : il suffirait de passer par cette porte.
             */
            facteurs.enregistrer(SecondFacteur.reconstituer("inf.tremblay", "SECRET",
                    new SecondFacteur.EtatPersiste(SecondFacteur.Etat.ACTIF, java.util.Set.of(),
                            null, 0, null)));
            fournisseur.attestations.put("bon-code", "inf.tremblay");

            OuvrirUneSession.PremiereEtape etape =
                    seConnecter.achever("bon-code", "etat", "etat");

            assertThat(etape.secondFacteurExige()).isTrue();
            // Rien de l'identité n'est rendu tant que le facteur n'est pas fourni : le rendre
            // « en attendant » suffirait à contourner la seconde étape.
            assertThat(etape.session()).isNull();
        }

        @Test
        void un_facteur_amorce_mais_jamais_confirme_n_arrete_pas_la_connexion() {
            // Un secret remis mais jamais prouvé n'exige rien : sinon un compte se retrouverait
            // enfermé par une inscription qu'il n'a pas terminée.
            facteurs.enregistrer(SecondFacteur.amorcer("inf.tremblay", "SECRET"));
            fournisseur.attestations.put("bon-code", "inf.tremblay");

            assertThat(seConnecter.achever("bon-code", "etat", "etat").secondFacteurExige())
                    .isFalse();
        }

        @Test
        void le_refus_ne_distingue_pas_les_motifs() {
            /*
             * Compte inexistant, compte désactivé, attestation illisible : même message. Distinguer
             * dirait à qui essaie quels comptes de l'annuaire ont accès à la plateforme — la même
             * énumération que celle qu'on évite sur le mot de passe.
             */
            fournisseur.attestations.put("connu", "nouvelle.personne");

            String sansCompte = motifDuRefus(() -> seConnecter.achever("connu", "e", "e"));
            String sansAttestation = motifDuRefus(() -> seConnecter.achever("inconnu", "e", "e"));
            String etatFaux = motifDuRefus(() -> seConnecter.achever("connu", "e", "autre"));

            assertThat(sansAttestation).isEqualTo(sansCompte);
            assertThat(etatFaux).isEqualTo(sansCompte);
        }

        private String motifDuRefus(Runnable tentative) {
            try {
                tentative.run();
                throw new AssertionError("Cette tentative devait être refusée.");
            } catch (AccesRefuse refus) {
                return refus.getMessage();
            }
        }
    }

    @Test
    void l_offre_nomme_a_qui_l_etablissement_a_confie_l_authentification() {
        // Ce libellé s'affiche sur le bouton : une personne doit savoir chez qui elle va saisir son
        // mot de passe avant d'y être envoyée.
        assertThat(seConnecter.offre().disponible()).isTrue();
        assertThat(seConnecter.offre().libelle()).isEqualTo("Annuaire de l'établissement");
    }
}
