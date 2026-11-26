package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Un événement signé reçu d'un fournisseur de signature (ADR-0126) : son identifiant (unique chez le fournisseur, il
 * rend la réception idempotente), son type tel que le fournisseur le nomme, l'enveloppe qu'il désigne, et l'état
 * qu'il annonce — aucun pour un type qui ne concerne pas Télésoin. La traduction du type en état appartient à
 * l'adaptateur du fournisseur.
 */
public record EvenementDeSignatureRecu(String fournisseur, String identifiant, String type,
                                       EnveloppeDeSignature enveloppe,
                                       Optional<IssueDeSignaturePersonnelle.Statut> annonce, Instant recuLe) {

    private static final Pattern IDENTIFIANT = Pattern.compile("[A-Za-z0-9-]{8,64}");
    private static final Pattern TYPE = Pattern.compile("[a-z][a-z._-]{2,59}");

    public EvenementDeSignatureRecu {
        Objects.requireNonNull(fournisseur, "fournisseur");
        Objects.requireNonNull(enveloppe, "enveloppe");
        Objects.requireNonNull(recuLe, "recuLe");
        annonce = Objects.requireNonNullElse(annonce, Optional.<IssueDeSignaturePersonnelle.Statut>empty());
        if (identifiant == null || !IDENTIFIANT.matcher(identifiant).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.evenement-invalide",
                    "Identifiant d'événement invalide.");
        }
        if (type == null || !TYPE.matcher(type).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.type-d-evenement-invalide",
                    "Type d'événement invalide.");
        }
    }
}
