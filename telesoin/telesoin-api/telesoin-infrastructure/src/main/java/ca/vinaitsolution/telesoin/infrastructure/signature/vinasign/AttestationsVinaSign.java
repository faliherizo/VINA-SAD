package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import ca.vinaitsolution.telesoin.domain.signature.SignataireAtteste;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * L'attestation par laquelle Télésoin répond de l'identité de son utilisateur auprès de VinaSign (VS-044, VS-ADR-007,
 * ADR-0126) : un JWT signé RS256 de la clé enregistrée de Télésoin, émis par lui ({@code iss} = son client_id),
 * destiné aux attestations de VinaSign ({@code aud} = émetteur + {@code /attestations} — une assertion
 * d'authentification du client ne peut donc pas servir d'attestation, ni l'inverse), à usage unique ({@code jti}) et
 * de courte durée. Il porte le sujet (compte de la personne), les méthodes d'authentification réellement franchies
 * ({@code amr}) et l'instant de la dernière preuve d'identité ({@code auth_time}); rien d'autre.
 */
public final class AttestationsVinaSign {

    static final String AUDIENCE = "/attestations";
    private static final Duration VIE = Duration.ofSeconds(60);

    private final AccesVinaSign acces;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public AttestationsVinaSign(AccesVinaSign acces, Clock horloge, Supplier<UUID> identifiants) {
        this.acces = acces;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    public String attester(SignataireAtteste signataire) {
        Instant maintenant = horloge.instant();
        JWTClaimsSet revendications = new JWTClaimsSet.Builder().issuer(acces.clientId()).subject(signataire.sujet())
                .audience(acces.emetteur() + AUDIENCE).jwtID(identifiants.get().toString())
                .issueTime(Date.from(maintenant)).expirationTime(Date.from(maintenant.plus(VIE)))
                .claim("amr", List.copyOf(new java.util.TreeSet<>(signataire.preuve().methodes())))
                .claim("auth_time", signataire.preuve().authentifieeA().getEpochSecond()).build();
        SignedJWT attestation = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT)
                .keyID(acces.kid().orElse(null)).build(), revendications);
        try {
            attestation.sign(new RSASSASigner(acces.cle()));
        } catch (JOSEException | IllegalArgumentException cleInutilisable) {
            throw new SignatureElectroniqueIndisponible("La clé de Télésoin ne signe pas l'attestation VinaSign.",
                    cleInutilisable);
        }
        return attestation.serialize();
    }
}
