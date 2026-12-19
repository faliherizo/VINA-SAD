package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DemandeDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SessionDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignataireAtteste;
import ca.vinaitsolution.telesoin.domain.signature.SignataireSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import tools.jackson.databind.JsonNode;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.StreamSupport;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * La signature personnelle par VinaSign (VS-ADR-004, VS-ADR-005, VS-ADR-007, ADR-0126) : une enveloppe en mode
 * « empreinte » dont la référence externe porte l'empreinte SHA-256 du contenu canonique — ni titre, ni usager, ni
 * contenu —, un signataire « utilisateur de l'application » dont Télésoin atteste l'identité, puis une session intégrée
 * de cinq minutes, à usage unique, limitée à signer ou refuser.
 *
 * <p>À la conclusion, l'état est relu par l'API (jamais déduit de l'avis du navigateur). Signée, l'empreinte est
 * scellée par le cachet horodaté de VinaSign (CMS CAdES, RFC 3161) : ce sceau, vérifiable publiquement, accompagne
 * l'identifiant de l'enveloppe, dont le journal scellé de VinaSign atteste le signataire, son niveau et l'instant.
 */
public final class SignaturePersonnelleVinaSign implements ServiceDeSignaturePersonnelle {

    /** Les portées qu'exige la signature personnelle, en plus du sceau de l'empreinte. */
    public static final String PORTEES = "enveloppes-creer signataires-gerer enveloppes-envoyer enveloppes-lire "
            + "sessions-creer empreintes-signer";

    /** Le préfixe de la référence externe; l'empreinte suit, puis la référence propre à la demande. */
    static final String REFERENCE = "telesoin-sha256-";

    /** Le type de signataire « sur place » du référentiel de VinaSign (VS-ADR-010). */
    public static final String TYPE_SUR_PLACE = "sur-place";

    /** Le titre d'une enveloppe signée sur place : ni usager, ni service, ni contenu. */
    public static final String TITRE_SUR_PLACE = "Confirmation d'un service à domicile";

    /**
     * Ce que la composition fixe : types de signataire du référentiel de VinaSign (le professionnel, la personne sur
     * place), durée de l'enveloppe et titre, non nominatif, d'une enveloppe signée sur place.
     */
    public record Reglages(String typeDeSignataire, Duration dureeDeLEnveloppe, String typeSurPlace,
                           String titreSurPlace) {

        /** Le type « sur place » et le titre par défaut (VS-ADR-010). */
        public Reglages(String typeDeSignataire, Duration dureeDeLEnveloppe) {
            this(typeDeSignataire, dureeDeLEnveloppe, TYPE_SUR_PLACE, TITRE_SUR_PLACE);
        }
    }

    private final AccesVinaSign acces;
    private final JetonsVinaSign jetons;
    private final AttestationsVinaSign attestations;
    private final SignatureElectroniqueVinaSign cachet;
    private final RestClient client;
    private final Clock horloge;
    private final Reglages reglages;

    public SignaturePersonnelleVinaSign(AccesVinaSign acces, JetonsVinaSign jetons, AttestationsVinaSign attestations,
                                        SignatureElectroniqueVinaSign cachet, RestClient client, Clock horloge,
                                        Reglages reglages) {
        this.acces = acces;
        this.jetons = jetons;
        this.attestations = attestations;
        this.cachet = cachet;
        this.client = client;
        this.horloge = horloge;
        this.reglages = reglages;
    }

    @Override
    public String fournisseur() {
        return SignatureElectroniqueVinaSign.FOURNISSEUR;
    }

    @Override
    public SessionDeSignaturePersonnelle ouvrir(DemandeDeSignaturePersonnelle demande) {
        String id = creer(demande).path("id").asString();
        JsonNode definie = appeler(() -> client.put().uri(adresse("/api/v1/envelopes/" + id + "/signers")).header(HttpHeaders.AUTHORIZATION, porteur())
                .contentType(MediaType.APPLICATION_JSON).body(List.of(signataire(demande)))
                .retrieve().body(JsonNode.class));
        String signataireVinaSign = definie.path("signataires").path(0).path("id").asString();
        appeler(() -> client.post().uri(adresse("/api/v1/envelopes/" + id + "/send")).header(HttpHeaders.AUTHORIZATION, porteur())
                .retrieve().body(JsonNode.class));
        JsonNode session = appeler(() -> client.post().uri(adresse("/api/v1/envelopes/" + id + "/sessions")).header(HttpHeaders.AUTHORIZATION, porteur())
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("signataire", signataireVinaSign,
                        "actions", List.of("signer", "refuser"),
                        "attestation", attestations.attester(demande.signataire().atteste()),
                        "niveau", demande.niveau().code()))
                .retrieve().body(JsonNode.class));
        return new SessionDeSignaturePersonnelle(new EnveloppeDeSignature(id), URI.create(session.path("url").asString()),
                Instant.parse(session.path("expireLe").asString()));
    }

    /**
     * L'enveloppe « empreinte ». Pour un signataire sur place (VS-ADR-010), elle déclare aussi son titre, non nominatif,
     * et l'empreinte qu'elle fait signer (VS-143) : seul ce type les exige, l'enveloppe d'un professionnel reste celle
     * de l'ADR-0126, que tout serveur VinaSign v1 accepte.
     */
    private JsonNode creer(DemandeDeSignaturePersonnelle demande) {
        Map<String, Object> corps = new LinkedHashMap<>(Map.of("externalReference", REFERENCE + demande.empreinte().hex()
                        + "-" + demande.reference(), "mode", "empreinte",
                "expiresAt", horloge.instant().plus(reglages.dureeDeLEnveloppe()).toString()));
        if (demande.signataire() instanceof SignataireSurPlace) {
            corps.put("titre", reglages.titreSurPlace());
            corps.put("empreinte", Map.of("algorithme", "sha-256", "valeur", demande.empreinte().hex()));
        }
        return appeler(() -> client.post().uri(adresse("/api/v1/envelopes")).header(HttpHeaders.AUTHORIZATION, porteur())
                .header("Idempotency-Key", demande.reference()).contentType(MediaType.APPLICATION_JSON).body(corps)
                .retrieve().body(JsonNode.class));
    }

    /**
     * Le signataire tel que VinaSign le désigne : un professionnel « utilisateur de l'application » dont le sujet est son
     * compte; ou une personne « sur place », sans courriel, dont le sujet est le professionnel présent (VS-ADR-010).
     */
    private Map<String, Object> signataire(DemandeDeSignaturePersonnelle demande) {
        Map<String, Object> designe = new LinkedHashMap<>(Map.of("nom", demande.signataire().nom(),
                "langue", demande.langue(), "ordre", 1, "sujetExterne", demande.signataire().atteste().sujet(),
                "niveau", demande.niveau().code()));
        switch (demande.signataire()) {
            case SignataireAtteste atteste -> designe.put("type", reglages.typeDeSignataire());
            case SignataireSurPlace surPlace -> {
                designe.put("type", reglages.typeSurPlace());
                designe.put("qualite", surPlace.qualite().code());
                surPlace.represente().ifPresent(represente -> designe.put("represente", represente));
            }
        }
        return designe;
    }

    @Override
    public IssueDeSignaturePersonnelle issue(EnveloppeDeSignature enveloppe, EmpreinteDuContenu empreinte) {
        JsonNode vue = appeler(() -> client.get().uri(adresse("/api/v1/envelopes/"
                + enveloppe.identifiant())).header(HttpHeaders.AUTHORIZATION, porteur()).retrieve().body(JsonNode.class));
        if (!vue.path("referenceExterne").asString().startsWith(REFERENCE + empreinte.hex() + "-")) {
            throw new ActeDeSignatureEnConflit("Cette enveloppe VinaSign ne porte pas l'empreinte de ce document.");
        }
        Optional<JsonNode> signataire = StreamSupport.stream(vue.path("signataires").spliterator(), false).findFirst();
        IssueDeSignaturePersonnelle.Statut statut = statut(vue.path("statut").asString(),
                signataire.map(un -> un.path("statut").asString()).orElse(""));
        if (statut != IssueDeSignaturePersonnelle.Statut.SIGNEE) {
            return IssueDeSignaturePersonnelle.sans(statut);
        }
        Instant signeeLe = StreamSupport.stream(vue.path("evenements").spliterator(), false)
                .filter(evenement -> "signataire-a-signe".equals(evenement.path("type").asString()))
                .map(evenement -> Instant.parse(evenement.path("survenuLe").asString())).findFirst()
                .orElseGet(horloge::instant);
        return IssueDeSignaturePersonnelle.signee(new IssueDeSignaturePersonnelle.SignatureRecueillie(
                signataire.orElseThrow().path("id").asString(), signeeLe, cachet.sceller(empreinte)));
    }

    /** Statuts du référentiel de VinaSign ({@code statut-enveloppe}, {@code statut-signataire}). */
    static IssueDeSignaturePersonnelle.Statut statut(String enveloppe, String signataire) {
        return switch (enveloppe) {
            case "refusee" -> IssueDeSignaturePersonnelle.Statut.REFUSEE;
            case "expiree" -> IssueDeSignaturePersonnelle.Statut.EXPIREE;
            case "annulee" -> IssueDeSignaturePersonnelle.Statut.ANNULEE;
            case "terminee" -> IssueDeSignaturePersonnelle.Statut.SIGNEE;
            default -> "signe".equals(signataire) ? IssueDeSignaturePersonnelle.Statut.SIGNEE
                    : IssueDeSignaturePersonnelle.Statut.EN_COURS;
        };
    }

    @Override
    public void annuler(EnveloppeDeSignature enveloppe) {
        try {
            appeler(() -> client.post().uri(adresse("/api/v1/envelopes/" + enveloppe.identifiant()
                    + "/cancel")).header(HttpHeaders.AUTHORIZATION, porteur()).retrieve().body(JsonNode.class));
        } catch (TransitionRefusee dejaClose) {
            // Déjà signée, refusée, expirée ou annulée chez VinaSign : il n'y a plus rien à abandonner. Une enveloppe
            // signée reste signée : la conclusion la relira.
        }
    }

    /** VinaSign refuse la transition (409) : l'enveloppe est déjà dans un état final. */
    private static final class TransitionRefusee extends ActeDeSignatureEnConflit {

        TransitionRefusee() {
            super("VinaSign refuse ce geste dans l'état actuel de l'enveloppe.");
        }
    }

    private URI adresse(String chemin) {
        return acces.serveur().resolve(chemin);
    }

    private String porteur() {
        return "Bearer " + jetons.jeton();
    }

    private JsonNode appeler(Supplier<JsonNode> appel) {
        try {
            JsonNode reponse = appel.get();
            if (reponse == null) {
                throw new SignatureElectroniqueIndisponible("VinaSign n'a rien répondu.");
            }
            return reponse;
        } catch (HttpClientErrorException.Unauthorized jetonRefuse) {
            jetons.oublier();
            throw new SignatureElectroniqueIndisponible("VinaSign a refusé le jeton de Télésoin; réessayez.", jetonRefuse);
        } catch (HttpClientErrorException.Conflict etat) {
            throw new TransitionRefusee();
        } catch (HttpClientErrorException.NotFound inconnue) {
            throw new ActeDeSignatureEnConflit("Enveloppe inconnue de VinaSign pour Télésoin.");
        } catch (HttpClientErrorException.Forbidden | HttpClientErrorException.UnprocessableEntity refus) {
            // Attestation refusée (niveau renforcé sans seconde preuve récente), signataire hors de son tour…
            throw new ActeDeSignatureEnConflit("VinaSign refuse la signature personnelle : "
                    + Optional.ofNullable(refus.getResponseBodyAs(JsonNode.class)).map(corps -> corps.path("detail")
                    .asString("")).orElse("") + " Confirmez votre identité avec votre second facteur, puis réessayez.");
        } catch (RestClientException panne) {
            throw new SignatureElectroniqueIndisponible("VinaSign ne répond pas; réessayez dans un moment.", panne);
        }
    }
}
