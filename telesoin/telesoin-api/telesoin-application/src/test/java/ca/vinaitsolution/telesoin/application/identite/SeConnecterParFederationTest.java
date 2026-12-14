package ca.vinaitsolution.telesoin.application.identite;

import static ca.vinaitsolution.telesoin.application.identite.AuthentificationEnMemoire.EMPREINTES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation.Invite;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.application.doubles.LiaisonsPrepareesEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.AttenteDeLiaison;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.domain.identite.IssueDeLiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.ObjetEntra;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.UUID;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonInstitutionnelle;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.SeuilsDeVerrouillage;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Connexion par le fournisseur d'identités de l'établissement — ce que la fédération ne doit pas
 * permettre : créer un compte, ouvrir le compte d'un autre établissement, contourner une
 * désactivation ou le second facteur, faire aboutir un retour qui n'est pas le nôtre.
 *
 * <p>La validation du jeton lui-même (signature, émetteur, audience, échéance, nonce) est éprouvée
 * contre un fournisseur simulé réel dans l'infrastructure ({@code FederationOidcTest}).
 */
@DisplayName("Connexion par le fournisseur d'identités de l'établissement (devis 18.1, 18.7, 18.12)")
class SeConnecterParFederationTest {

    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement SQ_AT = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2026-11-18T14:00:00Z");

    private final Map<String, IdentiteAttestee> attestations = new TreeMap<>();
    private final Configurations configurations = new Configurations();
    private final Liaisons liaisons = new Liaisons();
    private AuthentificationEnMemoire memoire;
    private Clock horloge;
    private SeConnecterParFederation seConnecter;

    private static final class Configurations implements DepotConfigurationsDeFederation {
        final Map<String, ConfigurationDeFederation> contenu = new TreeMap<>();

        @Override
        public Optional<ConfigurationDeFederation> de(IdentifiantEtablissement etablissement) {
            return Optional.ofNullable(contenu.get(etablissement.code()));
        }

        @Override
        public List<ConfigurationDeFederation> actives() {
            return contenu.values().stream().filter(ConfigurationDeFederation::active).toList();
        }

        @Override
        public void enregistrer(ConfigurationDeFederation configuration) {
            contenu.put(configuration.etablissement().code(), configuration);
        }
    }

    /** Protocole d'essai : il atteste ce qu'on lui a dit d'attester pour un code, ou refuse. */
    private final ProtocoleDeFederation protocole = new ProtocoleDeFederation() {
        @Override
        public String adresseDAutorisation(ConfigurationDeFederation configuration, DemandeDeFederation demande) {
            if (configuration.emetteur().getHost().startsWith("panne")) {
                throw new AttestationRefusee(AttestationRefusee.Motif.FOURNISSEUR_INJOIGNABLE);
            }
            return configuration.emetteur() + "/autoriser?state=" + demande.etat();
        }

        @Override
        public IdentiteAttestee attester(ConfigurationDeFederation configuration, DemandeDeFederation demande,
                                         String code) {
            IdentiteAttestee identite = attestations.get(code);
            if (identite == null) {
                throw new AttestationRefusee(AttestationRefusee.Motif.SIGNATURE_INVALIDE);
            }
            return identite;
        }
    };

    private static ConfigurationDeFederation configuration(IdentifiantEtablissement etablissement, String libelle,
                                                           boolean mfaExigee, boolean active) {
        return new ConfigurationDeFederation(etablissement, libelle, URI.create("https://idp.exemple/" +
                etablissement.code()), "telesoin", new ReferenceDeSecret("env:OIDC_SECRET"), "preferred_username",
                List.of(), null, mfaExigee, active, "exploitant", MAINTENANT);
    }

    @BeforeEach
    void preparer() {
        memoire = new AuthentificationEnMemoire();
        horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        memoire.etablissements.enregistrer(Etablissement.inscrire(SQ_CN, "Capitale-Nationale", "essai", MAINTENANT));
        memoire.etablissements.enregistrer(Etablissement.inscrire(SQ_AT, "Abitibi", "essai", MAINTENANT));
        compte("inf.tremblay", SQ_CN, Role.ROLE_TS_INTERVENANT);
        compte("adm.roy", SQ_CN, Role.ROLE_TS_ADMINISTRATION);
        compte("inf.lavoie", SQ_AT, Role.ROLE_TS_INTERVENANT);
        configurations.enregistrer(configuration(SQ_CN, "Entra ID du CIUSSS", false, true));
        AtomicInteger tirage = new AtomicInteger();
        seConnecter = new SeConnecterParFederation(new SeConnecterParFederation.Federation(configurations, protocole,
                () -> "alea-%040d".formatted(tirage.incrementAndGet()), liaisons,
                PremiereConnexionInstitutionnelle.SANS_SUITE, new LiaisonsPrepareesEnMemoire()), memoire.comptes,
                memoire.ouvrirUneSession(horloge), memoire.encadrement(horloge));
    }

    private void compte(String identifiant, IdentifiantEtablissement etablissement, Role role) {
        memoire.comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null,
                etablissement, "Compte " + identifiant, Set.of(role), EMPREINTES.calculer("x"), false), MAINTENANT));
    }

    private DemandeDeFederation demande() {
        return seConnecter.commencer("SQ-CN", Invite.CONNEXION, null).demande();
    }

    private void attester(String code, String identifiant, boolean mfa) {
        attestations.put(code, new IdentiteAttestee(identifiant, sujet(identifiant), MAINTENANT, mfa));
    }

    /** Le sujet que le fournisseur d'essai attribue à une personne : stable, distinct de son UPN. */
    private static SujetInstitutionnel sujet(String personne) {
        return new SujetInstitutionnel("https://idp.exemple/SQ-CN", "sub-" + personne.toLowerCase());
    }

    /** Liaisons en mémoire, avec les deux unicités que la base porte (Liquibase 202). */
    private static final class Liaisons implements DepotLiaisonsInstitutionnelles {

        final List<LiaisonInstitutionnelle> contenu = new ArrayList<>();

        @Override
        public Optional<LiaisonInstitutionnelle> duSujet(IdentifiantEtablissement etablissement,
                                                         SujetInstitutionnel sujet) {
            return contenu.stream().filter(l -> l.etablissement().equals(etablissement) && l.designe(sujet))
                    .findFirst();
        }

        @Override
        public Optional<LiaisonInstitutionnelle> duCompte(IdentifiantEtablissement etablissement, String emetteur,
                                                          String compte) {
            return contenu.stream().filter(l -> l.etablissement().equals(etablissement)
                    && l.sujet().emetteur().equals(emetteur) && l.compte().equals(compte)).findFirst();
        }

        @Override
        public Optional<LiaisonInstitutionnelle> deLObjet(IdentifiantEtablissement etablissement, String emetteur,
                                                          String objet) {
            return contenu.stream().filter(l -> l.etablissement().equals(etablissement)
                    && l.sujet().emetteur().equals(emetteur) && objet.equals(l.objet())).findFirst();
        }

        @Override
        public void lier(LiaisonInstitutionnelle liaison) {
            if (duSujet(liaison.etablissement(), liaison.sujet()).isPresent()
                    || duCompte(liaison.etablissement(), liaison.sujet().emetteur(), liaison.compte()).isPresent()) {
                throw new IllegalStateException("liaison en double");
            }
            contenu.add(liaison);
        }
    }

    @Nested
    @DisplayName("ADR-0158 — l'identité stable (iss + sub) fait foi, non l'UPN ni le courriel")
    class IdentiteStable {

        private SeConnecterParFederation.Achevement connecter(String upn, SujetInstitutionnel sujet) {
            DemandeDeFederation demande = demande();
            attestations.put("code", new IdentiteAttestee(upn, sujet, MAINTENANT, false));
            return seConnecter.achever("code", demande.etat(), demande);
        }

        @Test
        @DisplayName("la première connexion lie le sujet au compte retrouvé par l'UPN")
        void premiereConnexion() {
            connecter("inf.tremblay", sujet("tremblay"));
            assertThat(liaisons.contenu).containsExactly(
                    new LiaisonInstitutionnelle(SQ_CN, sujet("tremblay"), "inf.tremblay", MAINTENANT));
            connecter("inf.tremblay", sujet("tremblay"));
            assertThat(liaisons.contenu).as("une seule liaison, réutilisée").hasSize(1);
        }

        @Test
        @DisplayName("un UPN renommé chez le fournisseur suit la même personne : son sujet désigne toujours son compte")
        void upnRenomme() {
            connecter("inf.tremblay", sujet("tremblay"));
            SeConnecterParFederation.Achevement fin = connecter("marie.tremblay-gagnon", sujet("tremblay"));
            assertThat(fin.etape().session().identifiant()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("un UPN réattribué à une autre personne ne lui ouvre pas le compte de la première")
        void upnReattribue() {
            connecter("inf.tremblay", sujet("tremblay"));
            assertThatThrownBy(() -> connecter("inf.tremblay", sujet("homonyme"))).isInstanceOf(AccesRefuse.class)
                    .hasMessage("Connexion refusée par le fournisseur d'identités.");
            assertThat(memoire.journal.contient("revendication de rattachement réattribuée")).isTrue();
            assertThat(liaisons.contenu).hasSize(1);
        }

        @Test
        @DisplayName("une liaison dont le compte n'est plus de l'établissement est refusée, sans retomber sur l'UPN")
        void liaisonOrpheline() {
            liaisons.contenu.add(new LiaisonInstitutionnelle(SQ_CN, sujet("ailleurs"), "inf.lavoie", MAINTENANT));
            assertThatThrownBy(() -> connecter("inf.tremblay", sujet("ailleurs"))).isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("liaison institutionnelle sans compte")).isTrue();
        }

        @Test
        @DisplayName("aucune liaison n'est inscrite pour un compte désactivé")
        void pasDeLiaisonSiRefus() {
            memoire.comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow().desactiver();
            assertThatThrownBy(() -> connecter("inf.tremblay", sujet("tremblay"))).isInstanceOf(AccesRefuse.class);
            assertThat(liaisons.contenu).isEmpty();
        }

        @Test
        @DisplayName("le même compte peut être lié une fois par émetteur : un nouveau locataire relie sans réattribuer")
        void autreEmetteur() {
            liaisons.contenu.add(new LiaisonInstitutionnelle(SQ_CN,
                    new SujetInstitutionnel("https://ancien-locataire.exemple", "x"), "inf.tremblay", MAINTENANT));
            assertThat(connecter("inf.tremblay", sujet("tremblay")).etape().session().identifiant())
                    .isEqualTo("inf.tremblay");
            assertThat(liaisons.contenu).hasSize(2);
        }
    }

    @Nested
    @DisplayName("offre et départ")
    class Depart {

        @Test
        @DisplayName("un bouton par établissement dont le fournisseur est actif")
        void offres() {
            configurations.enregistrer(configuration(SQ_AT, "Annuaire Abitibi", false, true));
            configurations.enregistrer(configuration(new IdentifiantEtablissement("SQ-ES"), "Inactif", false, false));
            assertThat(seConnecter.offres()).containsExactly(
                    new SeConnecterParFederation.Offre("SQ-AT", "Annuaire Abitibi"),
                    new SeConnecterParFederation.Offre("SQ-CN", "Entra ID du CIUSSS"));
        }

        @Test
        @DisplayName("le départ porte l'état, le nonce et le vérificateur, tous distincts")
        void depart() {
            SeConnecterParFederation.Depart depart = seConnecter.commencer("sq-cn", Invite.CONNEXION, null);
            DemandeDeFederation demande = depart.demande();
            assertThat(depart.adresse()).startsWith("https://idp.exemple/SQ-CN/autoriser?state=" + demande.etat());
            assertThat(Set.of(demande.etat(), demande.nonce(), demande.verificateur())).hasSize(3);
            assertThat(demande.creeeA()).isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("refusé pour un établissement inconnu, mal nommé ou sans fournisseur actif")
        void refus() {
            configurations.enregistrer(configuration(SQ_AT, "Inactif", false, false));
            assertThatThrownBy(() -> seConnecter.commencer("SQ-AT", Invite.CONNEXION, null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.commencer("SQ-XX", Invite.CONNEXION, null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.commencer(" ", Invite.CONNEXION, null))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.commencer("SQ-CN", Invite.REAUTHENTIFICATION, null))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("incomplète");
        }

        @Test
        @DisplayName("un fournisseur injoignable au départ est refusé et journalisé")
        void injoignable() {
            configurations.enregistrer(new ConfigurationDeFederation(SQ_AT, "Panne", URI.create("https://panne.exemple"),
                    "telesoin", new ReferenceDeSecret("env:OIDC_SECRET"), "sub", List.of(), null, false, true,
                    "exploitant", MAINTENANT));
            assertThatThrownBy(() -> seConnecter.commencer("SQ-AT", Invite.CONNEXION, null))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("départ impossible : FOURNISSEUR_INJOIGNABLE")).isTrue();
        }
    }

    @Nested
    @DisplayName("retour : ce qui ouvre une session")
    class Ouverture {

        @Test
        @DisplayName("un compte de l'établissement, actif, sans facteur : session institutionnelle à revalider")
        void ouverte() {
            memoire.politique = new PolitiqueDAuthentification(true, SeuilsDeVerrouillage.PAR_DEFAUT,
                    Duration.ofMinutes(20), Duration.ofMinutes(10), Duration.ofMinutes(90));
            DemandeDeFederation demande = demande();
            attester("bon", "INF.Tremblay", false);
            SeConnecterParFederation.Achevement fin = seConnecter.achever("bon", demande.etat(), demande);
            OuvrirUneSession.SessionOuverte session = fin.etape().session();
            assertThat(session.identifiant()).isEqualTo("inf.tremblay");
            assertThat(session.cadre().etablissementFederation()).isEqualTo("SQ-CN");
            assertThat(session.cadre().valableJusqua()).isEqualTo(MAINTENANT.plus(Duration.ofMinutes(90)));
            assertThat(fin.valableJusqua()).isEqualTo(MAINTENANT.plus(Duration.ofMinutes(90)));
            assertThat(fin.etablissement()).isEqualTo("SQ-CN");
            assertThat(fin.mfaAttestee()).isFalse();
        }

        @Test
        @DisplayName("un second facteur local actif reste exigé si le fournisseur n'atteste pas de MFA")
        void facteurLocal() {
            memoire.facteurs.enregistrer(AuthentificationEnMemoire.facteurActif("inf.tremblay", MAINTENANT));
            DemandeDeFederation demande = demande();
            attester("bon", "inf.tremblay", true);
            SeConnecterParFederation.Achevement fin = seConnecter.achever("bon", demande.etat(), demande);
            assertThat(fin.etape().secondFacteurExige()).isTrue();
            assertThat(fin.etape().session()).isNull();
        }

        @Test
        @DisplayName("une MFA exigée et attestée par le fournisseur tient lieu de second facteur")
        void mfaDuFournisseur() {
            configurations.enregistrer(configuration(SQ_CN, "Entra ID", true, true));
            memoire.facteurs.enregistrer(AuthentificationEnMemoire.facteurActif("inf.tremblay", MAINTENANT));
            DemandeDeFederation demande = demande();
            attester("bon", "adm.roy", true);
            SeConnecterParFederation.Achevement fin = seConnecter.achever("bon", demande.etat(), demande);
            assertThat(fin.mfaAttestee()).isTrue();
            assertThat(fin.etape().session().cadre().secondFacteurAEnroler()).isFalse();
        }

        @Test
        @DisplayName("un compte privilégié sans MFA attestée doit enrôler son second facteur")
        void privilegie() {
            DemandeDeFederation demande = demande();
            attester("bon", "adm.roy", true);
            assertThat(seConnecter.achever("bon", demande.etat(), demande).etape().session().cadre()
                    .secondFacteurAEnroler()).isTrue();
        }
    }

    @Nested
    @DisplayName("retour : ce qui est refusé et journalisé")
    class Refus {

        private void refuse(String code, String etat, DemandeDeFederation demande, String motif) {
            assertThatThrownBy(() -> seConnecter.achever(code, etat, demande)).isInstanceOf(AccesRefuse.class)
                    .hasMessage("Connexion refusée par le fournisseur d'identités.");
            if (motif != null) {
                assertThat(memoire.journal.contient(motif)).as(memoire.journal.lignes.toString()).isTrue();
            }
        }

        @Test
        @DisplayName("sans demande en cours, état discordant, code absent, demande échue")
        void liaison() {
            attester("bon", "inf.tremblay", false);
            refuse("bon", "x", null, null);
            DemandeDeFederation demande = demande();
            refuse("bon", "autre-etat", demande, "état discordant");
            refuse(" ", demande.etat(), demande, "état discordant");
            refuse(null, demande.etat(), demande, "état discordant");
            DemandeDeFederation ancienne = new DemandeDeFederation(SQ_CN, demande.etat(), demande.nonce(),
                    demande.verificateur(), Invite.CONNEXION, MAINTENANT.minus(Duration.ofMinutes(11)), null);
            refuse("bon", ancienne.etat(), ancienne, "état discordant");
        }

        @Test
        @DisplayName("une demande de réauthentification ne sert pas à se connecter")
        void mauvaiseInvite() {
            DemandeDeFederation reauth = seConnecter.commencer("SQ-CN", Invite.REAUTHENTIFICATION, "inf.tremblay")
                    .demande();
            attester("bon", "inf.tremblay", false);
            refuse("bon", reauth.etat(), reauth, "état discordant");
        }

        @Test
        @DisplayName("fournisseur désactivé entre le départ et le retour")
        void desactive() {
            DemandeDeFederation demande = demande();
            configurations.enregistrer(configuration(SQ_CN, "Entra ID", false, false));
            attester("bon", "inf.tremblay", false);
            refuse("bon", demande.etat(), demande, "fournisseur désactivé");
        }

        @Test
        @DisplayName("jeton refusé par le protocole : le motif est journalisé, jamais montré")
        void jetonRefuse() {
            DemandeDeFederation demande = demande();
            refuse("forge", demande.etat(), demande, "jeton refusé : SIGNATURE_INVALIDE");
        }

        @Test
        @DisplayName("MFA exigée mais non attestée")
        void mfaNonAttestee() {
            configurations.enregistrer(configuration(SQ_CN, "Entra ID", true, true));
            DemandeDeFederation demande = demande();
            attester("bon", "inf.tremblay", false);
            refuse("bon", demande.etat(), demande, "MFA_NON_ATTESTEE");
        }

        @Test
        @DisplayName("aucun compte n'est créé : identité inconnue refusée")
        void inconnu() {
            DemandeDeFederation demande = demande();
            attester("bon", "stagiaire", false);
            refuse("bon", demande.etat(), demande, "aucun compte de l'établissement");
            assertThat(memoire.comptes.parIdentifiantDeConnexion("stagiaire")).isEmpty();
        }

        @Test
        @DisplayName("le fournisseur d'un établissement n'ouvre pas le compte d'un autre")
        void autreEtablissement() {
            DemandeDeFederation demande = demande();
            attester("bon", "inf.lavoie", false);
            refuse("bon", demande.etat(), demande, "REFUS|SQ-CN|inf.lavoie|aucun compte de l'établissement");
        }

        @Test
        @DisplayName("un compte désactivé localement reste fermé par cette porte aussi")
        void desactiveLocalement() {
            CompteUtilisateur compte = memoire.comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow();
            compte.desactiver();
            DemandeDeFederation demande = demande();
            attester("bon", "inf.tremblay", false);
            refuse("bon", demande.etat(), demande, "compte désactivé ou verrouillé");
        }

        @Test
        @DisplayName("un établissement suspendu ne s'ouvre plus")
        void etablissementSuspendu() {
            DemandeDeFederation demande = demande();
            memoire.etablissements.enregistrer(memoire.etablissements.parIdentifiant(SQ_CN).orElseThrow().suspendre());
            attester("bon", "inf.tremblay", false);
            refuse("bon", demande.etat(), demande, "établissement inactif");
        }
    }

    @Nested
    @DisplayName("réauthentification institutionnelle (18.9)")
    class Reauthentification {

        private DemandeDeFederation demande() {
            return seConnecter.commencer("SQ-CN", Invite.REAUTHENTIFICATION, "inf.tremblay").demande();
        }

        @Test
        @DisplayName("le même compte, fraîchement authentifié : l'instant de la preuve est rendu")
        void reussie() {
            DemandeDeFederation demande = demande();
            attester("bon", "inf.tremblay", false);
            assertThat(seConnecter.reauthentifier("bon", demande.etat(), demande)).isEqualTo(MAINTENANT);
            assertThat(memoire.journal.contient("réauthentification institutionnelle")).isTrue();
        }

        @Test
        @DisplayName("refusée pour un autre compte, ou une authentification antérieure à la demande")
        void refusee() {
            DemandeDeFederation demande = demande();
            attester("autre", "adm.roy", false);
            assertThatThrownBy(() -> seConnecter.reauthentifier("autre", demande.etat(), demande))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("réauthentification d'un autre compte")).isTrue();
            attestations.put("ancien", new IdentiteAttestee("inf.tremblay", sujet("inf.tremblay"), MAINTENANT.minus(Duration.ofHours(3)),
                    false));
            assertThatThrownBy(() -> seConnecter.reauthentifier("ancien", demande.etat(), demande))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("AUTHENTIFICATION_ANCIENNE")).isTrue();
            DemandeDeFederation connexion = SeConnecterParFederationTest.this.demande();
            attester("bon", "inf.tremblay", false);
            assertThatThrownBy(() -> seConnecter.reauthentifier("bon", connexion.etat(), connexion))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("ADR-0249 — un locataire Entra partagé, attributs conservés, groupes lus à la première connexion")
    class LocatairePartage {

        private static final String LOCATAIRE = "9b2f4c1e-0d3a-4e5b-8c7d-6f1a2b3c4d5e";
        private static final String EMETTEUR = "https://login.microsoftonline.com/" + LOCATAIRE + "/v2.0";

        private final List<String> constats = new ArrayList<>();
        private final LiaisonsPrepareesEnMemoire preparees = new LiaisonsPrepareesEnMemoire();

        @BeforeEach
        void partager() {
            for (IdentifiantEtablissement etablissement : List.of(SQ_CN, SQ_AT)) {
                configurations.enregistrer(new ConfigurationDeFederation(etablissement, "Entra ID partagé",
                        URI.create(EMETTEUR), "telesoin-" + etablissement.code(), new ReferenceDeSecret("env:OIDC"),
                        "preferred_username", List.of(), null, false, true, "exploitant", MAINTENANT));
            }
            AtomicInteger tirage = new AtomicInteger();
            PremiereConnexionInstitutionnelle constat = (etablissement, compte, groupes, instant) ->
                    constats.add(etablissement.code() + "|" + compte + "|" + groupes);
            seConnecter = new SeConnecterParFederation(new SeConnecterParFederation.Federation(configurations,
                    protocole, () -> "alea-%040d".formatted(tirage.incrementAndGet()), liaisons, constat, preparees),
                    memoire.comptes, memoire.ouvrirUneSession(horloge), memoire.encadrement(horloge));
        }

        private SeConnecterParFederation.Achevement connecter(String etablissement, String upn, String objet,
                                                              List<String> groupes) {
            DemandeDeFederation demande = seConnecter.commencer(etablissement, Invite.CONNEXION, null).demande();
            attestations.put("code", new IdentiteAttestee(upn, new SujetInstitutionnel(EMETTEUR, "sub-" + objet),
                    MAINTENANT, false, new IdentiteAttestee.AttributsDuLocataire(LOCATAIRE, objet, groupes)));
            return seConnecter.achever("code", demande.etat(), demande);
        }

        @Test
        @DisplayName("la liaison garde le locataire (tid) et l'objet (oid) attestés")
        void attributsConserves() {
            connecter("SQ-CN", "inf.tremblay", "oid-tremblay", List.of());
            assertThat(liaisons.contenu).containsExactly(new LiaisonInstitutionnelle(SQ_CN,
                    new SujetInstitutionnel(EMETTEUR, "sub-oid-tremblay"), "inf.tremblay", MAINTENANT, LOCATAIRE,
                    "oid-tremblay"));
        }

        @Test
        @DisplayName("les groupes ne sont constatés qu'à la première connexion, jamais recalculés ensuite")
        void groupesALaPremiereConnexionSeulement() {
            connecter("SQ-CN", "inf.tremblay", "oid-tremblay", List.of("grp-infirmieres"));
            connecter("SQ-CN", "inf.tremblay", "oid-tremblay", List.of("grp-infirmieres", "grp-gestion"));
            assertThat(constats).containsExactly("SQ-CN|inf.tremblay|[grp-infirmieres]");
        }

        @Test
        @DisplayName("deux établissements du même locataire : chacun lie ses propres comptes, jamais ceux de l'autre")
        void deuxEtablissementsUnLocataire() {
            assertThat(connecter("SQ-CN", "inf.tremblay", "oid-tremblay", List.of()).etablissement())
                    .isEqualTo("SQ-CN");
            assertThat(connecter("SQ-AT", "inf.lavoie", "oid-lavoie", List.of()).etablissement())
                    .isEqualTo("SQ-AT");
            assertThat(liaisons.contenu).extracting(LiaisonInstitutionnelle::etablissement)
                    .containsExactly(SQ_CN, SQ_AT);
            assertThatThrownBy(() -> connecter("SQ-AT", "inf.tremblay", "oid-tremblay", List.of()))
                    .as("le locataire est partagé, les comptes ne le sont pas").isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("aucun compte de l'établissement pour cette identité")).isTrue();
            assertThat(constats).hasSize(2);
        }

        @Test
        @DisplayName("sans attributs du locataire (fournisseur générique), la liaison n'en porte aucun")
        void sansAttributs() {
            DemandeDeFederation demande = seConnecter.commencer("SQ-CN", Invite.CONNEXION, null).demande();
            attestations.put("code", new IdentiteAttestee("inf.tremblay", new SujetInstitutionnel(EMETTEUR, "s"),
                    MAINTENANT, false, null));
            seConnecter.achever("code", demande.etat(), demande);
            assertThat(liaisons.contenu.get(0).locataire()).isNull();
            assertThat(constats).containsExactly("SQ-CN|inf.tremblay|[]");
        }

        private static final String OID = "11111111-1111-4111-8111-111111111111";

        /** L'administration d'Abitibi prépare la liaison de « inf.tremblay.at » pour l'oid de la personne. */
        private LiaisonPreparee preparer(String compte, String objet, Duration validite) {
            return preparer(compte, objet, MAINTENANT, validite);
        }

        private LiaisonPreparee preparer(String compte, String objet, Instant le, Duration validite) {
            LiaisonPreparee liaison = LiaisonPreparee.preparer(UUID.randomUUID(), compte,
                    new AttenteDeLiaison(EMETTEUR, new LocataireEntra(LOCATAIRE), new ObjetEntra(objet), null),
                    new LiaisonPreparee.Preparation(SQ_AT, new SignatureDeVersion("adm.abitibi", le), validite));
            preparees.enregistrer(liaison);
            return liaison;
        }

        @Test
        @DisplayName("ADR-0261 — une personne de deux établissements : l'UPN lie l'un, la liaison préparée l'autre")
        void personneDeDeuxEtablissements() {
            compte("inf.tremblay.at", SQ_AT, Role.ROLE_TS_INTERVENANT);
            preparer("inf.tremblay.at", OID, Duration.ofDays(30));
            assertThat(connecter("SQ-CN", "inf.tremblay", OID, List.of()).etape().session().identifiant())
                    .isEqualTo("inf.tremblay");
            assertThat(connecter("SQ-AT", "inf.tremblay", OID, List.of("grp")).etape().session().identifiant())
                    .as("même identité, second établissement : le compte préparé").isEqualTo("inf.tremblay.at");
            assertThat(liaisons.contenu).extracting(LiaisonInstitutionnelle::compte)
                    .containsExactly("inf.tremblay", "inf.tremblay.at");
            assertThat(preparees.ouvertes(SQ_AT)).as("consommée, elle ne sert qu'une fois").isEmpty();
            assertThat(preparees.toutes().get(0).close().orElseThrow().issue())
                    .isEqualTo(IssueDeLiaisonPreparee.CONSOMMEE);
            assertThat(memoire.journal.contient("liaison institutionnelle préparée confirmée")).isTrue();
            assertThat(constats).containsExactly("SQ-CN|inf.tremblay|[]", "SQ-AT|inf.tremblay.at|[grp]");
            assertThat(connecter("SQ-AT", "inf.tremblay", OID, List.of()).etape().session().identifiant())
                    .as("ensuite, c'est la liaison réelle qui désigne le compte").isEqualTo("inf.tremblay.at");
        }

        @Test
        @DisplayName("ADR-0261 — échue, ou attestée par un autre oid, la liaison préparée n'ouvre rien")
        void echueOuAutreObjet() {
            compte("inf.tremblay.at", SQ_AT, Role.ROLE_TS_INTERVENANT);
            compte("inf.cote.at", SQ_AT, Role.ROLE_TS_INTERVENANT);
            preparer("inf.tremblay.at", OID, MAINTENANT.minus(Duration.ofDays(2)), Duration.ofDays(1));
            preparer("inf.cote.at", "55555555-5555-4555-8555-555555555555", Duration.ofDays(30));
            assertThatThrownBy(() -> connecter("SQ-AT", "inf.tremblay", OID, List.of()))
                    .as("échue").isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> connecter("SQ-AT", "inf.tremblay", "66666666-6666-4666-8666-666666666666",
                    List.of())).as("un autre oid").isInstanceOf(AccesRefuse.class);
            assertThat(preparees.ouvertes(SQ_AT)).hasSize(2);
            assertThat(liaisons.contenu).isEmpty();
        }

        @Test
        @DisplayName("ADR-0261 — jamais par-dessus une liaison existante, ni pour un compte d'ailleurs ou fermé")
        void gardeFous() {
            compte("inf.tremblay.at", SQ_AT, Role.ROLE_TS_INTERVENANT);
            preparer("inf.tremblay.at", OID, Duration.ofDays(30));
            liaisons.contenu.add(new LiaisonInstitutionnelle(SQ_AT, new SujetInstitutionnel(EMETTEUR, "sub-ancien"),
                    "inf.tremblay.at", MAINTENANT));
            assertThatThrownBy(() -> connecter("SQ-AT", "inf.tremblay", OID, List.of()))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("liaison préparée pour un compte déjà lié")).isTrue();

            preparer("inf.cn", "33333333-3333-4333-8333-333333333333", Duration.ofDays(30));
            assertThatThrownBy(() -> connecter("SQ-AT", "inf.x", "33333333-3333-4333-8333-333333333333", List.of()))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("liaison préparée sans compte de l'établissement")).isTrue();

            compte("inf.ferme.at", SQ_AT, Role.ROLE_TS_INTERVENANT);
            memoire.comptes.parIdentifiantDeConnexion("inf.ferme.at").orElseThrow().desactiver();
            preparer("inf.ferme.at", "44444444-4444-4444-8444-444444444444", Duration.ofDays(30));
            assertThatThrownBy(() -> connecter("SQ-AT", "inf.y", "44444444-4444-4444-8444-444444444444", List.of()))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(preparees.ouvertes(SQ_AT)).as("rien n'est consommé sur un refus").hasSize(3);
        }
    }
}
