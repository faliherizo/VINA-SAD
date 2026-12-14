package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation.Invite;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link ProtocoleDeFederation} (devis 18.12, ADR-0025, ADR-0249, US-651), joué contre
 * l'adaptateur OIDC face au fournisseur simulé à la forme d'Entra ID et face aux royaumes Keycloak du bac à sable et
 * de la démo OVH : le départ porte état, nonce et défi PKCE S256 sans jamais le vérificateur; l'aller-retour atteste
 * l'identité de la revendication configurée; un code rejoué, ou présenté pour une autre demande, est refusé.
 */
public abstract class ContratDuProtocoleDeFederation {

    private int rang;

    /** L'adaptateur, tel que la production le construit. */
    protected abstract ProtocoleDeFederation protocole();

    /** La configuration de l'établissement chez ce fournisseur. */
    protected abstract ConfigurationDeFederation configuration();

    /** Ce que fait le navigateur : suivre l'adresse, s'authentifier, et rendre l'adresse de retour sans la suivre. */
    protected abstract URI chezLeFournisseur(String autorisation);

    /** L'identifiant que le fournisseur atteste pour la personne qui s'y authentifie. */
    protected abstract String identifiantAttendu();

    /** L'instant présent, selon l'horloge que l'adaptateur emploie. */
    protected abstract Instant maintenant();

    private String alea(String prefixe) {
        return prefixe + "-" + (rang++) + "-" + "x".repeat(40);
    }

    private DemandeDeFederation demande() {
        return new DemandeDeFederation(configuration().etablissement(), alea("etat"), alea("nonce"), alea("verif"),
                Invite.CONNEXION, maintenant(), null);
    }

    private static Map<String, String> parametres(URI adresse) {
        return Arrays.stream(adresse.getRawQuery().split("&")).map(paire -> paire.split("=", 2))
                .collect(Collectors.toMap(paire -> paire[0], paire -> paire.length > 1
                        ? URLDecoder.decode(paire[1], StandardCharsets.UTF_8) : "", (premier, second) -> premier));
    }

    private String code(DemandeDeFederation demande) {
        Map<String, String> retour = parametres(chezLeFournisseur(protocole().adresseDAutorisation(configuration(),
                demande)));
        assertThat(retour).containsEntry("state", demande.etat()).containsKey("code");
        return retour.get("code");
    }

    @Test
    @DisplayName("contrat : le départ porte état, nonce et défi PKCE S256, jamais le vérificateur")
    void depart() {
        DemandeDeFederation demande = demande();

        String adresse = protocole().adresseDAutorisation(configuration(), demande);

        assertThat(parametres(URI.create(adresse))).containsEntry("response_type", "code")
                .containsEntry("state", demande.etat()).containsEntry("nonce", demande.nonce())
                .containsEntry("code_challenge_method", "S256").containsKey("code_challenge")
                .containsEntry("client_id", configuration().identifiantClient());
        assertThat(adresse).doesNotContain(demande.verificateur());
    }

    @Test
    @DisplayName("contrat : l'aller-retour atteste l'identité de la revendication configurée")
    void allerRetour() {
        DemandeDeFederation demande = demande();

        assertThat(protocole().attester(configuration(), demande, code(demande)).identifiant())
                .isEqualTo(identifiantAttendu());
    }

    @Test
    @DisplayName("contrat : un code rejoué est refusé")
    void codeRejoue() {
        DemandeDeFederation demande = demande();
        String code = code(demande);
        protocole().attester(configuration(), demande, code);

        assertThatThrownBy(() -> protocole().attester(configuration(), demande, code))
                .isInstanceOf(AttestationRefusee.class);
    }

    @Test
    @DisplayName("contrat : un code présenté pour une autre demande (autre nonce, autre vérificateur) est refusé")
    void autreDemande() {
        String code = code(demande());

        assertThatThrownBy(() -> protocole().attester(configuration(), demande(), code))
                .isInstanceOf(AttestationRefusee.class);
    }
}
