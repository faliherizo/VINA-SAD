package ca.vinaitsolution.telesoin.domain.clientexterne;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Système partenaire enregistré par un établissement pour appeler l'API d'échange externe (critères 8.4 et 19.2 du
 * Devis, ADR-0096) : client de l'émetteur → établissement → scopes accordés.
 *
 * <p>Le client agit sous un <strong>compte de service</strong> de l'établissement, rattaché à un partenaire comme
 * tout compte du portail (ADR-0047) : ce sont les mêmes cas d'utilisation, les mêmes permissions et le même
 * consentement de l'usager qui décident, et l'établissement vient de l'enregistrement, jamais de la requête.
 *
 * <p>Refus par défaut : un client révoqué n'est plus admis; un jeton lié à un certificat (RFC 8705) ne l'est qu'avec
 * ce certificat; un client qui exige la liaison refuse tout jeton qui n'est pas lié.
 *
 * @param liaisonAuCertificat vrai si chaque jeton de ce client doit être lié au certificat présenté (mTLS)
 */
public record ClientExterne(UUID identifiant, IdentifiantEtablissement etablissement, IdentifiantDeClient client,
                            String compte, Set<ScopeDEchange> scopes, boolean liaisonAuCertificat, Trace enregistrement,
                            Optional<Revocation> revocation) {

    static final int COMPTE_MAXIMAL = 128;
    static final int MOTIF_MAXIMAL = 500;

    /** Qui a posé un geste, et quand. */
    public record Trace(String par, Instant le) {

        public Trace {
            if (par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.clientexterne.geste-client-externe-imputable-date",
                        "Un geste sur un client externe est imputable et daté.");
            }
        }
    }

    /** La révocation : qui, quand, pourquoi; une fois. */
    public record Revocation(Trace trace, String motif) {

        public Revocation {
            Objects.requireNonNull(trace, "trace");
            motif = motif == null ? "" : motif.strip();
            if (motif.isEmpty() || motif.length() > MOTIF_MAXIMAL) {
                throw new RegleMetierViolee("refus.domaine.clientexterne.motivez-revocation-1-caracteres",
                        "Motivez la révocation (1 à {{motifMaximal}} caractères).",
                        ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
            }
        }
    }

    public ClientExterne {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(etablissement, "etablissement");
        Objects.requireNonNull(client, "client");
        Objects.requireNonNull(enregistrement, "enregistrement");
        revocation = revocation == null ? Optional.empty() : revocation;
        compte = compte == null ? "" : compte.strip();
        if (compte.isEmpty() || compte.length() > COMPTE_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.clientexterne.nommez-compte-service-sous-lequel-client-agit",
                    "Nommez le compte de service sous lequel le client agit.");
        }
        if (scopes == null || scopes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.clientexterne.accordez-moins-scope-client-sans-scope-ouvrirait",
                    "Accordez au moins un scope au client : sans scope, il n'ouvrirait rien.");
        }
        scopes = Set.copyOf(EnumSet.copyOf(scopes));
    }

    public boolean estActif() {
        return revocation.isEmpty();
    }

    /** Révoque le client, une fois : ses jetons, même encore valides chez l'émetteur, ne sont plus admis. */
    public ClientExterne revoquer(Revocation laRevocation) {
        Objects.requireNonNull(laRevocation, "revocation");
        if (!estActif()) {
            throw new RegleMetierViolee("refus.domaine.clientexterne.client-externe-deja-revoque",
                    "Ce client externe est déjà révoqué.");
        }
        return new ClientExterne(identifiant, etablissement, client, compte, scopes, liaisonAuCertificat,
                enregistrement, Optional.of(laRevocation));
    }

    /**
     * Admet un jeton de ce client, ou le refuse.
     *
     * @param scopesDuJeton      les codes que l'émetteur a inscrits au jeton
     * @param empreinteLiee      l'empreinte {@code cnf.x5t#S256} portée par le jeton, s'il est lié à un certificat
     * @param empreintePresentee l'empreinte SHA-256 du certificat présenté à la connexion, s'il y en a un
     * @return les scopes à la fois demandés par le jeton et accordés par l'établissement — éventuellement aucun
     * @throws JetonRefuse si le client est révoqué ou que la liaison au certificat n'est pas tenue
     */
    public Set<ScopeDEchange> admettre(Collection<String> scopesDuJeton, Optional<String> empreinteLiee,
                                       Optional<String> empreintePresentee) {
        if (!estActif()) {
            throw new JetonRefuse(JetonRefuse.Motif.CLIENT_REVOQUE);
        }
        exigerLaLiaison(empreinteLiee, empreintePresentee);
        Set<ScopeDEchange> demandes = scopesDuJeton == null ? Set.of() : scopesDuJeton.stream()
                .map(ScopeDEchange::deCode).flatMap(Optional::stream).collect(Collectors.toSet());
        return scopes.stream().filter(demandes::contains).collect(Collectors.toUnmodifiableSet());
    }

    /* RFC 8705 § 3 : un jeton lié n'est admis qu'avec le certificat auquel il est lié, comparé à temps constant. */
    private void exigerLaLiaison(Optional<String> empreinteLiee, Optional<String> empreintePresentee) {
        if (empreinteLiee.isEmpty()) {
            if (liaisonAuCertificat) {
                throw new JetonRefuse(JetonRefuse.Motif.JETON_NON_LIE);
            }
            return;
        }
        boolean tenue = empreintePresentee.map(presentee -> MessageDigest.isEqual(
                presentee.getBytes(StandardCharsets.US_ASCII),
                empreinteLiee.get().getBytes(StandardCharsets.US_ASCII))).orElse(false);
        if (!tenue) {
            throw new JetonRefuse(JetonRefuse.Motif.CERTIFICAT_DIFFERENT);
        }
    }
}
