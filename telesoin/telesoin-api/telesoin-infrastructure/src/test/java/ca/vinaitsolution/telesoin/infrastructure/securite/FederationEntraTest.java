package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee.Motif;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation.Invite;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.MethodeDAuthentificationDuClient;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/**
 * Connexion contre un fournisseur à la forme publique d'Entra ID v2.0 (ADR-0249) : émetteur
 * {@code /<tid>/v2.0}, revendications {@code tid}, {@code oid} et {@code groups}, client authentifié par
 * certificat ({@code private_key_jwt}). Le simulateur n'est pas Entra ID; l'essai sur un vrai locataire reste à faire.
 */
@DisplayName("Fédération à la forme d'Entra ID : locataire, certificat, groupes (devis 18.1, 18.8, 18.12; ADR-0249)")
class FederationEntraTest {

    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("SQ-CN");
    private static final String LOCATAIRE = "9b2f4c1e-0d3a-4e5b-8c7d-6f1a2b3c4d5e";
    private static final String RETOUR = "https://telesoin.exemple.quebec/api/session/federation/retour";
    private static final String VARIABLE = "OIDC_SQ_CN_CERTIFICAT";

    private final HorlogeReglable horloge = new HorlogeReglable(Instant.parse("2026-11-18T14:00:00Z"));
    private final CertificatDEssai certificat = new CertificatDEssai(horloge.instant().plus(Duration.ofDays(365)));
    private final Map<String, String> environnement = new HashMap<>();
    private FournisseurOidcSimule fournisseur;
    private FederationOidc federation;
    private int rang;

    @BeforeEach
    void demarrer() {
        fournisseur = new FournisseurOidcSimule(horloge, LOCATAIRE).exigerLeCertificat(certificat.certificat());
        environnement.put(VARIABLE, certificat.pem());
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

    private ConfigurationDeFederation configuration(MethodeDAuthentificationDuClient methode, boolean groupes) {
        return new ConfigurationDeFederation(ETABLISSEMENT, "Entra ID du CIUSSS", URI.create(fournisseur.emetteur()),
                FournisseurOidcSimule.CLIENT, new ReferenceDeSecret("env:" + VARIABLE), "preferred_username",
                List.of(), groupes ? "Approbation DSI 2026-21" : null, false, true, "exploitant", horloge.instant(),
                methode, new LocataireEntra(LOCATAIRE), groupes);
    }

    private ConfigurationDeFederation parCertificat() {
        return configuration(MethodeDAuthentificationDuClient.CERTIFICAT, false);
    }

    private IdentiteAttestee attester(ConfigurationDeFederation configuration) {
        DemandeDeFederation demande = new DemandeDeFederation(ETABLISSEMENT, alea("etat"), alea("nonce"),
                alea("verif"), Invite.CONNEXION, horloge.instant(), null);
        URI retour = fournisseur.suivre(federation.adresseDAutorisation(configuration, demande));
        String code = retour.getQuery().split("&")[0].substring("code=".length());
        return federation.attester(configuration, demande, code);
    }

    private String alea(String prefixe) {
        return prefixe + "-" + (rang++) + "-" + "x".repeat(40);
    }

    private void refuse(Motif motif, ConfigurationDeFederation configuration) {
        assertThatThrownBy(() -> attester(configuration)).isInstanceOf(AttestationRefusee.class)
                .extracting(erreur -> ((AttestationRefusee) erreur).motif()).isEqualTo(motif);
    }

    @Nested
    @DisplayName("authentification du client par certificat (private_key_jwt)")
    class Certificat {

        @Test
        @DisplayName("assertion signée envoyée, aucun secret partagé : l'échange est accepté")
        void acceptee() {
            IdentiteAttestee identite = attester(parCertificat());
            assertThat(identite.identifiant()).isEqualTo("inf.tremblay");
            assertThat(fournisseur.dernierEchange()).containsEntry("client_assertion_type", AssertionDuClient.TYPE)
                    .containsKey("client_assertion").doesNotContainKey("client_secret");
        }

        @Test
        @DisplayName("un autre certificat que celui inscrit chez le fournisseur : échange refusé")
        void autreCertificat() {
            environnement.put(VARIABLE, new CertificatDEssai(horloge.instant().plus(Duration.ofDays(90))).pem());
            refuse(Motif.ECHANGE_REFUSE, parCertificat());
        }

        @Test
        @DisplayName("certificat absent du coffre, ou illisible : refus nommé, avant tout échange")
        void absentOuIllisible() {
            environnement.put(VARIABLE, "-----BEGIN PRIVATE KEY-----\nAAAA\n-----END PRIVATE KEY-----");
            refuse(Motif.CERTIFICAT_ILLISIBLE, parCertificat());
            environnement.remove(VARIABLE);
            refuse(Motif.SECRET_INDISPONIBLE, parCertificat());
        }

        @Test
        @DisplayName("le secret partagé n'est plus accepté par un fournisseur qui exige le certificat")
        void secretRefuse() {
            environnement.put(VARIABLE, FournisseurOidcSimule.SECRET);
            refuse(Motif.ECHANGE_REFUSE, configuration(MethodeDAuthentificationDuClient.SECRET_PARTAGE, false));
        }
    }

    @Nested
    @DisplayName("locataire et attributs")
    class Locataire {

        @Test
        @DisplayName("tid et oid rendus comme attributs; aucun groupe lu sans la demande de l'établissement")
        void attributs() {
            fournisseur.groupes("grp-infirmieres");
            IdentiteAttestee identite = attester(parCertificat());
            assertThat(identite.attributs().locataire()).isEqualTo(LOCATAIRE);
            assertThat(identite.attributs().objet()).hasSize(36);
            assertThat(identite.attributs().groupes()).isEmpty();
        }

        @Test
        @DisplayName("un tid d'un autre locataire, même signé par le bon émetteur : refusé")
        void autreLocataire() {
            fournisseur.attesterLeLocataire("00000000-0000-4000-8000-000000000000");
            refuse(Motif.LOCATAIRE_ERRONE, parCertificat());
            fournisseur.attesterLeLocataire(null);
            refuse(Motif.LOCATAIRE_ERRONE, parCertificat());
        }

        @Test
        @DisplayName("groupes lus si l'établissement l'a demandé; une revendication malformée n'en donne aucun")
        void groupes() {
            ConfigurationDeFederation avecGroupes = configuration(MethodeDAuthentificationDuClient.CERTIFICAT, true);
            fournisseur.groupes("grp-infirmieres", "grp-gestion");
            assertThat(attester(avecGroupes).attributs().groupes()).containsExactly("grp-infirmieres", "grp-gestion");
            fournisseur.alterer(revendications -> revendications.claim("groups", "pas-une-liste"));
            assertThat(attester(avecGroupes).attributs().groupes()).isEmpty();
            fournisseur.alterer(revendications -> revendications.claim("groups", null));
            assertThat(attester(avecGroupes).attributs().groupes()).isEmpty();
        }
    }
}
