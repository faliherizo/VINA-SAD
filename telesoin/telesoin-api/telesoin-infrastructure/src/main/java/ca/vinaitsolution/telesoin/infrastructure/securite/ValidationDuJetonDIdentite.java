package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee.Motif;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.factories.DefaultJWSVerifierFactory;
import com.nimbusds.jose.jwk.AsymmetricJWK;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;

/**
 * Validation complète d'un jeton d'identité OpenID Connect (OpenID Connect Core 1.0, § 3.1.3.7;
 * devis 18.12; ADR-0025).
 *
 * <p>Dans cet ordre, et rien n'est sauté : algorithme admis (asymétrique seulement — « none » et
 * HMAC permettraient de forger un jeton avec une clef publique), signature contre la clef publiée
 * par le fournisseur, émetteur, audience et partie autorisée, échéance, date d'émission, nonce de
 * la demande, puis le sujet ({@code sub}) et la revendication de rattachement.
 *
 * <p><strong>Ce qui n'est jamais lu.</strong> Ni {@code roles}, ni {@code email}, ni le nom : les habilitations et le
 * profil sont ceux du compte Télésoin (ADR-0007, ADR-0158). Un rôle d'application Entra ID présent dans le jeton
 * n'accorde rien. Les {@code groups} ne sont lus que si l'établissement l'a demandé, avec l'approbation de l'organisme,
 * et ne font que proposer un rôle à la première connexion (ADR-0249).
 *
 * <p><strong>Locataire (ADR-0249).</strong> Si l'établissement déclare son locataire Entra ID, le {@code tid} du jeton
 * doit le nommer : défense en profondeur de l'émetteur, qui le contient déjà. {@code tid} et {@code oid} sont rendus
 * comme attributs, pour être conservés avec la liaison; ils n'identifient jamais.
 *
 * <p><strong>Niveau de garantie (US-649, ADR-0264).</strong> La revendication {@code acr} (OpenID Connect Core 1.0,
 * § 2) est rendue telle quelle : seule la fédération citoyenne la compare à l'échelle de l'établissement, pour juger
 * si elle tient lieu du second facteur. Elle ne donne aucun droit par elle-même.
 *
 * <p>L'horloge est injectée : la validité d'un jeton est une affaire d'instant, et un essai qui ne
 * peut pas fixer l'instant ne peut pas éprouver l'expiration.
 */
public class ValidationDuJetonDIdentite {

    /** Écart d'horloge toléré entre la plateforme et le fournisseur. */
    static final Duration TOLERANCE = Duration.ofSeconds(60);

    private static final Set<JWSAlgorithm> ALGORITHMES_ADMIS = Set.of(JWSAlgorithm.RS256, JWSAlgorithm.RS384,
            JWSAlgorithm.RS512, JWSAlgorithm.PS256, JWSAlgorithm.PS384, JWSAlgorithm.PS512, JWSAlgorithm.ES256,
            JWSAlgorithm.ES384);

    private final MetadonneesOidc metadonnees;
    private final Clock horloge;

    public ValidationDuJetonDIdentite(MetadonneesOidc metadonnees, Clock horloge) {
        this.metadonnees = metadonnees;
        this.horloge = horloge;
    }

    public IdentiteAttestee valider(String jeton, ConfigurationDeFederation configuration, DemandeDeFederation demande,
                                    MetadonneesOidc.Points points) {
        SignedJWT signe = lire(jeton);
        verifierLaSignature(signe, points);
        JWTClaimsSet revendications = revendications(signe);
        verifierLEmetteurEtLAudience(revendications, points, configuration.identifiantClient());
        if (configuration.locataire() != null && !configuration.locataire().concordeAvec(texte(revendications, "tid"))) {
            throw new AttestationRefusee(Motif.LOCATAIRE_ERRONE);
        }
        verifierLesDates(revendications);
        if (!demande.nonce().equals(texte(revendications, "nonce"))) {
            // Un jeton capturé et rejoué porte le nonce d'une autre demande.
            throw new AttestationRefusee(Motif.NONCE_ERRONE);
        }
        String identifiant = texte(revendications, configuration.revendicationDIdentifiant());
        if (identifiant == null || identifiant.isBlank()) {
            throw new AttestationRefusee(Motif.IDENTIFIANT_ABSENT);
        }
        Date authentifieeA = date(revendications, "auth_time");
        return new IdentiteAttestee(identifiant, sujet(revendications),
                authentifieeA == null ? null : authentifieeA.toInstant(), mfaAttestee(revendications),
                new IdentiteAttestee.AttributsDuLocataire(texte(revendications, "tid"), texte(revendications, "oid"),
                        configuration.lireLesGroupes() ? listeDeTextes(revendications, "groups") : List.of()),
                texte(revendications, "acr"));
    }

    /**
     * Une liste de textes, ou rien. Au-delà de 200 groupes, Entra ID ne les met plus dans le jeton
     * ({@code _claim_names}) : aucun n'est alors lu, et rien n'est proposé — l'organisme restreint les groupes émis à
     * ceux affectés à l'application.
     */
    private static List<String> listeDeTextes(JWTClaimsSet revendications, String nom) {
        try {
            List<String> valeurs = revendications.getStringListClaim(nom);
            return valeurs == null ? List.of() : valeurs;
        } catch (ParseException malTypee) {
            return List.of();
        }
    }

    /**
     * {@code iss} + {@code sub}, l'identité stable de la personne (OpenID Connect Core 1.0, § 5.7; ADR-0158).
     * L'émetteur vient d'être vérifié; le sujet est obligatoire dans tout jeton d'identité (§ 2).
     */
    private static SujetInstitutionnel sujet(JWTClaimsSet revendications) {
        String sujet = revendications.getSubject();
        if (sujet == null || sujet.isBlank() || sujet.length() > 255) {
            throw new AttestationRefusee(Motif.SUJET_ABSENT);
        }
        return new SujetInstitutionnel(revendications.getIssuer(), sujet);
    }

    private static SignedJWT lire(String jeton) {
        try {
            return SignedJWT.parse(jeton);
        } catch (ParseException illisible) {
            throw new AttestationRefusee(Motif.JETON_ILLISIBLE);
        }
    }

    private void verifierLaSignature(SignedJWT signe, MetadonneesOidc.Points points) {
        JWSHeader entete = signe.getHeader();
        if (!ALGORITHMES_ADMIS.contains(entete.getAlgorithm())) {
            throw new AttestationRefusee(Motif.ALGORITHME_REFUSE);
        }
        JWK clef = metadonnees.clef(points.clefs(), entete.getKeyID());
        try {
            if (!(clef instanceof AsymmetricJWK asymetrique)) {
                throw new AttestationRefusee(Motif.CLEF_INCONNUE);
            }
            JWSVerifier verificateur = new DefaultJWSVerifierFactory().createJWSVerifier(entete,
                    asymetrique.toPublicKey());
            if (!signe.verify(verificateur)) {
                throw new AttestationRefusee(Motif.SIGNATURE_INVALIDE);
            }
        } catch (JOSEException incompatible) {
            // Clef d'une autre famille que l'algorithme annoncé : une signature qui ne se vérifie pas.
            throw new AttestationRefusee(Motif.SIGNATURE_INVALIDE);
        }
    }

    private static JWTClaimsSet revendications(SignedJWT signe) {
        try {
            return signe.getJWTClaimsSet();
        } catch (ParseException illisible) {
            throw new AttestationRefusee(Motif.JETON_ILLISIBLE);
        }
    }

    private static void verifierLEmetteurEtLAudience(JWTClaimsSet revendications, MetadonneesOidc.Points points,
                                                     String client) {
        if (!points.emetteur().equals(revendications.getIssuer())) {
            throw new AttestationRefusee(Motif.EMETTEUR_ERRONE);
        }
        List<String> audience = revendications.getAudience();
        if (!audience.contains(client)) {
            throw new AttestationRefusee(Motif.AUDIENCE_ERRONEE);
        }
        String autorisee = texte(revendications, "azp");
        if ((audience.size() > 1 || autorisee != null) && !client.equals(autorisee)) {
            // Plusieurs destinataires : le jeton doit nommer la plateforme comme partie autorisée,
            // faute de quoi un jeton émis pour une autre application serait accepté ici.
            throw new AttestationRefusee(Motif.AUDIENCE_ERRONEE);
        }
    }

    private void verifierLesDates(JWTClaimsSet revendications) {
        Instant maintenant = horloge.instant();
        Date expiration = revendications.getExpirationTime();
        if (expiration == null || !maintenant.isBefore(expiration.toInstant().plus(TOLERANCE))) {
            throw new AttestationRefusee(Motif.JETON_EXPIRE);
        }
        Instant limite = maintenant.plus(TOLERANCE);
        Date emission = revendications.getIssueTime();
        Date pasAvant = revendications.getNotBeforeTime();
        if (emission == null || emission.toInstant().isAfter(limite)
                || (pasAvant != null && pasAvant.toInstant().isAfter(limite))) {
            throw new AttestationRefusee(Motif.JETON_PREMATURE);
        }
    }

    /** {@code amr} contient « mfa » (RFC 8176) : c'est ainsi qu'Entra ID et Keycloak l'attestent. */
    private static boolean mfaAttestee(JWTClaimsSet revendications) {
        try {
            List<String> methodes = revendications.getStringListClaim("amr");
            return methodes != null && methodes.contains("mfa");
        } catch (ParseException malTypee) {
            return false;
        }
    }

    private static String texte(JWTClaimsSet revendications, String nom) {
        Object valeur = revendications.getClaim(nom);
        return valeur instanceof String chaine ? chaine : null;
    }

    private static Date date(JWTClaimsSet revendications, String nom) {
        try {
            return revendications.getDateClaim(nom);
        } catch (ParseException malTypee) {
            return null;
        }
    }
}
