package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import ca.vinaitsolution.telesoin.application.clientexterne.AuthentifierLesClientsExternes;
import ca.vinaitsolution.telesoin.application.clientexterne.AuthentifierLesClientsExternes.ClientAuthentifie;
import ca.vinaitsolution.telesoin.application.clientexterne.AuthentifierLesClientsExternes.JetonPresente;
import ca.vinaitsolution.telesoin.domain.clientexterne.JetonRefuse;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Traduit un jeton vérifié en authentification d'un client externe (ADR-0096) : qui appelle, au nom de quel
 * établissement, avec quels scopes.
 *
 * <p>La lecture du client enregistré précède l'établissement : elle se fait sous le contournement nommé
 * {@code authentification}, comme l'ouverture d'une session (ADR-0090). Tout refus du client — inconnu, révoqué,
 * certificat non lié, compte de service hors d'usage — devient un jeton invalide (401), sans dire lequel a joué.
 */
public final class ConversionDuJetonExterne implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ConversionDuJetonExterne.class);
    private static final String PREFIXE = "SCOPE_";

    private final AuthentifierLesClientsExternes authentifier;
    private final CloisonnementDeLaBase cloisonnement;
    private final CertificatDuClient certificat;
    private final Supplier<Optional<HttpServletRequest>> requeteCourante;

    public ConversionDuJetonExterne(AuthentifierLesClientsExternes authentifier, CloisonnementDeLaBase cloisonnement,
                                    CertificatDuClient certificat) {
        this(authentifier, cloisonnement, certificat, ConversionDuJetonExterne::requeteDuFil);
    }

    ConversionDuJetonExterne(AuthentifierLesClientsExternes authentifier, CloisonnementDeLaBase cloisonnement,
                             CertificatDuClient certificat, Supplier<Optional<HttpServletRequest>> requeteCourante) {
        this.authentifier = authentifier;
        this.cloisonnement = cloisonnement;
        this.certificat = certificat;
        this.requeteCourante = requeteCourante;
    }

    /** L'autorité qu'un scope accordé confère. */
    public static String autorite(ScopeDEchange scope) {
        return PREFIXE + scope.code();
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        JetonPresente jeton = new JetonPresente(client(jwt), scopes(jwt), empreinteLiee(jwt),
                requeteCourante.get().flatMap(certificat::empreinte));
        ClientAuthentifie admis;
        try {
            admis = cloisonnement.contourner(MotifDeContournement.AUTHENTIFICATION,
                    () -> authentifier.authentifier(jeton));
        } catch (JetonRefuse refus) {
            JOURNAL.warn("Jeton de l'API externe refusé : {}", refus.motif());
            throw new InvalidBearerTokenException("Jeton refusé.");
        }
        List<GrantedAuthority> autorites = admis.scopes().stream().sorted()
                .map(scope -> (GrantedAuthority) new SimpleGrantedAuthority(autorite(scope))).toList();
        return new AuthentificationDuClientExterne(new UtilisateurTelesoin(admis.identite(), admis.etablissement(),
                admis.roles(), admis.nomAffichage()), admis.client().valeur(), autorites);
    }

    /* RFC 9068 : client_id; Keycloak et Entra ID inscrivent azp pour un jeton de client. */
    private static String client(Jwt jwt) {
        return Optional.ofNullable(jwt.getClaimAsString("client_id")).orElseGet(() -> jwt.getClaimAsString("azp"));
    }

    /* « scope » est une chaîne séparée par des espaces (RFC 8693, RFC 9068); « scp » une liste chez certains émetteurs. */
    private static Collection<String> scopes(Jwt jwt) {
        String scope = jwt.getClaimAsString("scope");
        if (scope != null) {
            return Arrays.stream(scope.split(" ")).filter(code -> !code.isBlank()).toList();
        }
        List<String> scp = jwt.getClaimAsStringList("scp");
        return scp == null ? List.of() : scp;
    }

    private static Optional<String> empreinteLiee(Jwt jwt) {
        Map<String, Object> cnf = jwt.getClaimAsMap("cnf");
        return cnf == null ? Optional.empty()
                : Optional.ofNullable(cnf.get("x5t#S256")).map(Object::toString);
    }

    private static Optional<HttpServletRequest> requeteDuFil() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributs
                ? Optional.of(attributs.getRequest()) : Optional.empty();
    }
}
