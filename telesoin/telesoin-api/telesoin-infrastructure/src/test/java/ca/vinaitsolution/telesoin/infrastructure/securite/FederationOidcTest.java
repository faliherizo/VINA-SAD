package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee.Motif;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation.Invite;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/**
 * OpenID Connect contre un fournisseur simulé réel : découverte, clefs publiées, jetons RS256
 * signés, PKCE vérifié à l'échange (devis 18.12; ADR-0025).
 *
 * <p>Chaque refus attendu par le devis est éprouvé : signature d'une clef étrangère, émetteur ou
 * audience erronés, jeton expiré ou prématuré, nonce d'une autre demande (rejeu), code rejoué,
 * vérificateur PKCE absent ou faux. Une attestation de complaisance ouvrirait une session au nom
 * de quelqu'un d'autre : c'est elle que ces essais traquent.
 */
@DisplayName("Fédération OpenID Connect contre un fournisseur simulé réel (devis 18.12)")
class FederationOidcTest {

    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("SQ-CN");
    private static final String RETOUR = "https://telesoin.exemple.quebec/api/session/federation/retour";
    private static final String VARIABLE = "OIDC_SQ_CN";

    private final HorlogeReglable horloge = new HorlogeReglable(Instant.parse("2026-11-18T14:00:00Z"));
    private FournisseurOidcSimule fournisseur;
    private FederationOidc federation;
    private Map<String, String> environnement;
    private int rang;

    @BeforeEach
    void demarrer() {
        fournisseur = new FournisseurOidcSimule(horloge);
        environnement = new java.util.HashMap<>(Map.of(VARIABLE, FournisseurOidcSimule.SECRET));
        RestClient client = RestClient.create();
        ObjectMapper lecteur = JsonMapper.builderWithJackson2Defaults().build();
        MetadonneesOidc metadonnees = new MetadonneesOidc(client, lecteur, horloge);
        federation = new FederationOidc(new FederationOidc.Collaborateurs(client, lecteur, metadonnees,
                new ValidationDuJetonDIdentite(metadonnees, horloge), new CoffreParVariablesDEnvironnement(
                environnement::get), new AssertionDuClient(horloge, new GenerateurDEtatSecurise())), RETOUR);
    }

    @AfterEach
    void arreter() {
        fournisseur.close();
    }

    private ConfigurationDeFederation configuration(String emetteur, List<String> portees) {
        return new ConfigurationDeFederation(ETABLISSEMENT, "Fournisseur simulé", URI.create(emetteur),
                FournisseurOidcSimule.CLIENT, new ReferenceDeSecret("env:" + VARIABLE), "preferred_username",
                portees, portees.isEmpty() ? null : "Approbation DSI 2026-14", false, true, "exploitant",
                horloge.instant());
    }

    private ConfigurationDeFederation configuration() {
        return configuration(fournisseur.emetteur(), List.of());
    }

    private String alea(String prefixe) {
        return prefixe + "-" + (rang++) + "-" + "x".repeat(40);
    }

    private DemandeDeFederation demande(Invite invite) {
        return new DemandeDeFederation(ETABLISSEMENT, alea("etat"), alea("nonce"), alea("verif"), invite,
                horloge.instant(), invite == Invite.CONNEXION ? null : "inf.tremblay");
    }

    /** Aller chez le fournisseur avec cette demande, et revenir avec un code. */
    private String code(DemandeDeFederation demande) {
        URI retour = fournisseur.suivre(federation.adresseDAutorisation(configuration(), demande));
        assertThat(retour.toString()).startsWith(RETOUR + "?code=").endsWith("&state=" + demande.etat());
        return retour.getQuery().split("&")[0].substring("code=".length());
    }

    private void refuse(Motif motif, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOf(AttestationRefusee.class)
                .extracting(erreur -> ((AttestationRefusee) erreur).motif()).isEqualTo(motif);
    }

    private IdentiteAttestee attester(DemandeDeFederation demande) {
        return federation.attester(configuration(), demande, code(demande));
    }

    @Nested
    @DisplayName("demande d'autorisation")
    class Autorisation {

        @Test
        @DisplayName("code d'autorisation, openid seul, état, nonce et défi PKCE S256")
        void parametres() {
            DemandeDeFederation demande = demande(Invite.CONNEXION);
            code(demande);
            Map<String, String> recue = fournisseur.derniereAutorisation();
            assertThat(recue).containsEntry("response_type", "code").containsEntry("client_id", "telesoin")
                    .containsEntry("redirect_uri", RETOUR).containsEntry("scope", "openid")
                    .containsEntry("state", demande.etat()).containsEntry("nonce", demande.nonce())
                    .containsEntry("code_challenge", FournisseurOidcSimule.defi(demande.verificateur()))
                    .containsEntry("code_challenge_method", "S256").doesNotContainKey("prompt")
                    .doesNotContainValue(demande.verificateur());
        }

        @Test
        @DisplayName("réauthentification : preuve fraîche exigée; portées approuvées ajoutées")
        void reauthentification() {
            DemandeDeFederation demande = demande(Invite.REAUTHENTIFICATION);
            fournisseur.suivre(federation.adresseDAutorisation(configuration(fournisseur.emetteur(),
                    List.of("email")), demande));
            assertThat(fournisseur.derniereAutorisation()).containsEntry("prompt", "login")
                    .containsEntry("max_age", "0").containsEntry("scope", "openid email");
        }
    }

    @Nested
    @DisplayName("jeton recevable")
    class Recevable {

        @Test
        @DisplayName("l'identifiant de la revendication configurée, l'instant d'authentification, sans MFA")
        void attestation() {
            IdentiteAttestee identite = attester(demande(Invite.CONNEXION));
            assertThat(identite.identifiant()).isEqualTo("inf.tremblay");
            assertThat(identite.instantDAuthentification()).contains(horloge.instant());
            assertThat(identite.mfaAttestee()).isFalse();
        }

        @Test
        @DisplayName("amr contenant « mfa » : authentification multifacteur attestée")
        void mfa() {
            fournisseur.connecter("adm.roy", "pwd", "mfa");
            IdentiteAttestee identite = attester(demande(Invite.CONNEXION));
            assertThat(identite.identifiant()).isEqualTo("adm.roy");
            assertThat(identite.mfaAttestee()).isTrue();
        }

        @Test
        @DisplayName("plusieurs audiences : admis si la plateforme est la partie autorisée (azp)")
        void azp() {
            fournisseur.alterer(jeton -> jeton.audience(List.of("telesoin", "autre")).claim("azp", "telesoin"));
            assertThat(attester(demande(Invite.CONNEXION)).identifiant()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("écart d'horloge toléré d'une minute, pas davantage")
        void tolerance() {
            fournisseur.alterer(jeton -> jeton.issueTime(Date.from(horloge.instant().plusSeconds(50))));
            assertThat(attester(demande(Invite.CONNEXION)).identifiant()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("niveau de garantie (acr) rendu tel quel, ou absent s'il manque ou n'est pas un texte (US-649)")
        void garantie() {
            assertThat(attester(demande(Invite.CONNEXION)).garantie()).isNull();
            fournisseur.alterer(jeton -> jeton.claim("acr", "urn:vina:sqin-simule:garantie:2"));
            assertThat(attester(demande(Invite.CONNEXION)).garantie()).isEqualTo("urn:vina:sqin-simule:garantie:2");
            fournisseur.alterer(jeton -> jeton.claim("acr", 2));
            assertThat(attester(demande(Invite.CONNEXION)).garantie()).isNull();
        }

        @Test
        @DisplayName("revendications mal typées : ni MFA, ni instant d'authentification")
        void malTypees() {
            fournisseur.alterer(jeton -> jeton.claim("amr", "mfa").claim("auth_time", "hier"));
            IdentiteAttestee identite = attester(demande(Invite.CONNEXION));
            assertThat(identite.mfaAttestee()).isFalse();
            assertThat(identite.instantDAuthentification()).isEmpty();
        }
    }

    @Nested
    @DisplayName("jeton refusé")
    class Refuse {

        @Test
        @DisplayName("signature d'une clef que le fournisseur ne publie pas")
        void signature() {
            fournisseur.signerAvecUneClefEtrangere();
            refuse(Motif.SIGNATURE_INVALIDE, () -> attester(demande(Invite.CONNEXION)));
        }

        @Test
        @DisplayName("émetteur erroné")
        void emetteur() {
            fournisseur.alterer(jeton -> jeton.issuer("https://imposteur.exemple"));
            refuse(Motif.EMETTEUR_ERRONE, () -> attester(demande(Invite.CONNEXION)));
        }

        @Test
        @DisplayName("audience erronée, ou partagée sans que la plateforme soit la partie autorisée")
        void audience() {
            fournisseur.alterer(jeton -> jeton.audience("autre-application"));
            refuse(Motif.AUDIENCE_ERRONEE, () -> attester(demande(Invite.CONNEXION)));
            fournisseur.alterer(jeton -> jeton.audience(List.of("telesoin", "autre")));
            refuse(Motif.AUDIENCE_ERRONEE, () -> attester(demande(Invite.CONNEXION)));
            fournisseur.alterer(jeton -> jeton.claim("azp", "autre"));
            refuse(Motif.AUDIENCE_ERRONEE, () -> attester(demande(Invite.CONNEXION)));
        }

        @Test
        @DisplayName("expiré, sans échéance, émis dans le futur ou pas encore valable")
        void dates() {
            fournisseur.alterer(jeton -> jeton.expirationTime(Date.from(horloge.instant().minusSeconds(61))));
            refuse(Motif.JETON_EXPIRE, () -> attester(demande(Invite.CONNEXION)));
            fournisseur.alterer(jeton -> jeton.expirationTime(null));
            refuse(Motif.JETON_EXPIRE, () -> attester(demande(Invite.CONNEXION)));
            fournisseur.alterer(jeton -> jeton.issueTime(Date.from(horloge.instant().plusSeconds(120))));
            refuse(Motif.JETON_PREMATURE, () -> attester(demande(Invite.CONNEXION)));
            fournisseur.alterer(jeton -> jeton.issueTime(null));
            refuse(Motif.JETON_PREMATURE, () -> attester(demande(Invite.CONNEXION)));
            fournisseur.alterer(jeton -> jeton.notBeforeTime(Date.from(horloge.instant().plusSeconds(120))));
            refuse(Motif.JETON_PREMATURE, () -> attester(demande(Invite.CONNEXION)));
        }

        @Test
        @DisplayName("nonce d'une autre demande : le jeton rejoué est refusé")
        void nonceRejoue() {
            DemandeDeFederation premiere = demande(Invite.CONNEXION);
            String code = code(premiere);
            DemandeDeFederation autre = new DemandeDeFederation(ETABLISSEMENT, premiere.etat(), alea("nonce"),
                    premiere.verificateur(), Invite.CONNEXION, horloge.instant(), null);
            refuse(Motif.NONCE_ERRONE, () -> federation.attester(configuration(), autre, code));
        }

        @Test
        @DisplayName("revendication d'identifiant absente")
        void identifiantAbsent() {
            fournisseur.alterer(jeton -> jeton.claim("preferred_username", null));
            refuse(Motif.IDENTIFIANT_ABSENT, () -> attester(demande(Invite.CONNEXION)));
            fournisseur.alterer(jeton -> jeton.claim("preferred_username", " "));
            refuse(Motif.IDENTIFIANT_ABSENT, () -> attester(demande(Invite.CONNEXION)));
        }

        @Test
        @DisplayName("ADR-0158 — sujet absent, vide ou trop long : le jeton ne désigne personne de stable")
        void sujetAbsent() {
            fournisseur.alterer(jeton -> jeton.subject(null));
            refuse(Motif.SUJET_ABSENT, () -> attester(demande(Invite.CONNEXION)));
            fournisseur.alterer(jeton -> jeton.subject(" "));
            refuse(Motif.SUJET_ABSENT, () -> attester(demande(Invite.CONNEXION)));
            fournisseur.alterer(jeton -> jeton.subject("s".repeat(256)));
            refuse(Motif.SUJET_ABSENT, () -> attester(demande(Invite.CONNEXION)));
        }
    }

    @Nested
    @DisplayName("ADR-0158 — identité stable et revendications ignorées")
    class IdentiteStable {

        @Test
        @DisplayName("le sujet attesté est le couple iss + sub, tel quel, casse comprise")
        void sujet() {
            fournisseur.alterer(jeton -> jeton.subject("AAAAAAAAAAAAAAAAAAAAAIkzqFVrSaSaFHy782bbtaQ"));
            IdentiteAttestee identite = attester(demande(Invite.CONNEXION));
            assertThat(identite.sujet().emetteur()).isEqualTo(fournisseur.emetteur());
            assertThat(identite.sujet().sujet()).isEqualTo("AAAAAAAAAAAAAAAAAAAAAIkzqFVrSaSaFHy782bbtaQ");
        }

        @Test
        @DisplayName("rôles d'application et courriel n'entrent pas dans l'attestation; groupes non lus sans demande; "
                + "tid et oid seulement comme attributs (ADR-0249)")
        void revendicationsIgnorees() {
            fournisseur.alterer(jeton -> jeton.claim("roles", java.util.List.of("Telesoin.SuperAdmin"))
                    .claim("groups", java.util.List.of("0000-groupe")).claim("email", "autre@exemple.quebec")
                    .claim("tid", "0a1b2c3d-0000-4000-8000-00000000c155").claim("oid", "objet"));
            IdentiteAttestee identite = attester(demande(Invite.CONNEXION));
            assertThat(identite.identifiant()).isEqualTo("inf.tremblay");
            assertThat(identite.sujet().sujet()).isNotEqualTo("objet");
            assertThat(IdentiteAttestee.class.getRecordComponents()).extracting(c -> c.getName())
                    .containsExactly("identifiant", "sujet", "authentifieeA", "mfaAttestee", "attributs", "garantie");
            assertThat(IdentiteAttestee.AttributsDuLocataire.class.getRecordComponents()).extracting(c -> c.getName())
                    .as("ni rôles ni courriel : seulement locataire, objet et groupes").containsExactly(
                            "locataire", "objet", "groupes");
            assertThat(identite.attributs()).isEqualTo(new IdentiteAttestee.AttributsDuLocataire(
                    "0a1b2c3d-0000-4000-8000-00000000c155", "objet", java.util.List.of()));
        }
    }

    @Nested
    @DisplayName("échange du code")
    class Echange {

        @Test
        @DisplayName("PKCE obligatoire : un code intercepté ne s'échange pas sans le bon vérificateur")
        void pkce() {
            DemandeDeFederation legitime = demande(Invite.CONNEXION);
            String code = code(legitime);
            DemandeDeFederation intercepteur = new DemandeDeFederation(ETABLISSEMENT, legitime.etat(),
                    legitime.nonce(), alea("autre-verif"), Invite.CONNEXION, horloge.instant(), null);
            refuse(Motif.ECHANGE_REFUSE, () -> federation.attester(configuration(), intercepteur, code));
            assertThat(fournisseur.echangesRefuses()).isEqualTo(1);
        }

        @Test
        @DisplayName("un code ne s'échange qu'une fois")
        void codeRejoue() {
            DemandeDeFederation demande = demande(Invite.CONNEXION);
            String code = code(demande);
            federation.attester(configuration(), demande, code);
            refuse(Motif.ECHANGE_REFUSE, () -> federation.attester(configuration(), demande, code));
        }

        @Test
        @DisplayName("secret du client non fourni au processus : aucun échange")
        void secretAbsent() {
            DemandeDeFederation demande = demande(Invite.CONNEXION);
            String code = code(demande);
            environnement.clear();
            refuse(Motif.SECRET_INDISPONIBLE, () -> federation.attester(configuration(), demande, code));
        }
    }

    @Nested
    @DisplayName("découverte et clefs")
    class Clefs {

        @Test
        @DisplayName("rotation : une clef nouvelle est relue chez le fournisseur, le cache sert sinon")
        void rotation() {
            attester(demande(Invite.CONNEXION));
            attester(demande(Invite.CONNEXION));
            assertThat(fournisseur.lecturesDesClefs()).isEqualTo(1);
            horloge.avancer(Duration.ofMinutes(1));
            fournisseur.fairePivoterLaClef("clef-2");
            assertThat(attester(demande(Invite.CONNEXION)).identifiant()).isEqualTo("inf.tremblay");
            assertThat(fournisseur.lecturesDesClefs()).isEqualTo(2);
        }

        @Test
        @DisplayName("une clef inconnue ne fait relire qu'une fois toutes les trente secondes")
        void relectureBornee() {
            attester(demande(Invite.CONNEXION));
            fournisseur.fairePivoterLaClef("clef-2");
            refuse(Motif.CLEF_INCONNUE, () -> attester(demande(Invite.CONNEXION)));
            assertThat(fournisseur.lecturesDesClefs()).isEqualTo(1);
            horloge.avancer(Duration.ofSeconds(31));
            assertThat(attester(demande(Invite.CONNEXION)).identifiant()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("cache échu au bout d'une heure : découverte et clefs relues")
        void cacheEchu() {
            attester(demande(Invite.CONNEXION));
            horloge.avancer(Duration.ofMinutes(61));
            attester(demande(Invite.CONNEXION));
            assertThat(fournisseur.lecturesDesClefs()).isEqualTo(2);
        }

        @Test
        @DisplayName("un document de découverte qui ne déclare pas l'émetteur configuré est refusé")
        void emetteurNonDeclare() {
            String autreNom = fournisseur.emetteur().replace("127.0.0.1", "localhost");
            refuse(Motif.DECOUVERTE_INVALIDE, () -> federation.adresseDAutorisation(
                    configuration(autreNom, List.of()), demande(Invite.CONNEXION)));
        }

        @Test
        @DisplayName("fournisseur injoignable ou adresse inconnue")
        void injoignable() {
            refuse(Motif.FOURNISSEUR_INJOIGNABLE, () -> federation.adresseDAutorisation(
                    configuration(fournisseur.emetteur() + "/inconnu", List.of()), demande(Invite.CONNEXION)));
            String emetteur = fournisseur.emetteur();
            fournisseur.close();
            refuse(Motif.FOURNISSEUR_INJOIGNABLE, () -> federation.adresseDAutorisation(
                    configuration(emetteur + "/ailleurs", List.of()), demande(Invite.CONNEXION)));
        }
    }
}
