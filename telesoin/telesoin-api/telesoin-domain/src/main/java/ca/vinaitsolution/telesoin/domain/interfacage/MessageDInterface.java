package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Un message d'interface au journal (critères 19.4 et 19.5, ADR-0063) : sa provenance, l'instant de sa réception,
 * l'empreinte de son contenu — chiffré à part —, et chacun de ses traitements, en ajout seul. Son statut est celui de
 * son dernier traitement; un doublon s'y ajoute sans rien retraiter, et seul un message déjà traité ne se reprend
 * pas.
 */
public record MessageDInterface(UUID identifiant, IdentifiantEtablissement etablissement, String flux,
                                DirectionDeMessage direction, Provenance provenance, Instant recuLe, String empreinte,
                                List<Traitement> traitements) {

    /** D'où vient le message et ce qu'il est, tels que l'en-tête les dit. */
    public record Provenance(String source, String type, String identifiantDeMessage, String version,
                             Optional<Instant> dateDuMessage) {

        public Provenance {
            if (source == null || source.isBlank() || identifiantDeMessage == null || identifiantDeMessage.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.interfacage.message-interface-source-identifiant-message",
                        "Un message d'interface a une source et un identifiant de message.");
            }
            type = type == null ? "" : type;
            version = version == null ? "" : version;
            dateDuMessage = dateDuMessage == null ? Optional.empty() : dateDuMessage;
        }
    }

    /**
     * Un traitement du message : son statut, l'accusé rendu, le code d'erreur et le segment en cause s'il y a lieu,
     * une description, et qui l'a fait (« systeme » à la réception, le compte qui reprend sinon).
     */
    public record Traitement(StatutDeMessage statut, CodeDAccuse accuse, Optional<CodeDErreurHl7> code, String segment,
                             String description, String par, Instant le) {

        public Traitement {
            if (statut == null || accuse == null || par == null || par.isBlank() || le == null) {
                throw new RegleMetierViolee("refus.domaine.interfacage.traitement-statut-accuse-auteur-instant",
                        "Un traitement a un statut, un accusé, un auteur et un instant.");
            }
            code = code == null ? Optional.empty() : code;
            segment = segment == null ? "" : segment;
            description = description == null ? "" : description;
        }

        /** Le traitement que dit un refus. */
        public static Traitement refuse(RefusHl7 refus, String par, Instant le) {
            StatutDeMessage statut = refus.accuse() == CodeDAccuse.AR ? StatutDeMessage.REJETE
                    : StatutDeMessage.EN_ERREUR;
            return new Traitement(statut, refus.accuse(), Optional.of(refus.code()), refus.segment(),
                    refus.getMessage(), par, le);
        }

        /** Le traitement d'un message accepté, avec ce qu'il a produit. */
        public static Traitement traite(String description, String par, Instant le) {
            return new Traitement(StatutDeMessage.TRAITE, CodeDAccuse.AA, Optional.empty(), "", description, par, le);
        }
    }

    public MessageDInterface {
        if (identifiant == null || etablissement == null || flux == null || direction == null || provenance == null
                || recuLe == null || empreinte == null) {
            throw new RegleMetierViolee("refus.domaine.interfacage.message-interface-flux-provenance-reception-empreinte",
                    "Un message d'interface a un flux, une provenance, une réception et une "
                    + "empreinte.");
        }
        traitements = List.copyOf(traitements);
        if (traitements.isEmpty() || traitements.getFirst().statut() == StatutDeMessage.DOUBLON) {
            throw new RegleMetierViolee("refus.domaine.interfacage.message-interface-nait-premier-traitement",
                    "Un message d'interface naît de son premier traitement.");
        }
    }

    /** Le statut du dernier traitement, doublons non comptés. */
    public StatutDeMessage statut() {
        return dernier().statut();
    }

    /** L'accusé du dernier traitement : celui que reçoit l'émetteur d'un doublon. */
    public Traitement dernier() {
        return traitements.reversed().stream().filter(traitement -> traitement.statut() != StatutDeMessage.DOUBLON)
                .findFirst().orElseThrow();
    }

    public long doublons() {
        return traitements.stream().filter(traitement -> traitement.statut() == StatutDeMessage.DOUBLON).count();
    }

    /** Les reprises : les traitements après le premier, doublons non comptés. */
    public long reprises() {
        return traitements.stream().filter(traitement -> traitement.statut() != StatutDeMessage.DOUBLON).count() - 1;
    }

    /** Un message en erreur ou rejeté se reprend : sa cause a pu être levée (usager créé, source autorisée). */
    public boolean peutEtreRepris() {
        return statut() != StatutDeMessage.TRAITE;
    }

    /** Le message avec un traitement de plus : un message déjà traité ne se retraite pas. */
    public MessageDInterface reprendre(Traitement traitement) {
        if (!peutEtreRepris()) {
            throw new RegleMetierViolee("refus.domaine.interfacage.message-deja-traite-reprend",
                    "Ce message est déjà traité : il ne se reprend pas.");
        }
        return avec(traitement);
    }

    /** Le message avec une réception de plus, sans retraitement, et ce que l'émetteur en reçoit. */
    public MessageDInterface doublon(String description, String par, Instant le) {
        Traitement dernier = dernier();
        return avec(new Traitement(StatutDeMessage.DOUBLON, dernier.accuse(), dernier.code(), dernier.segment(),
                description, par, le));
    }

    private MessageDInterface avec(Traitement traitement) {
        List<Traitement> suite = new ArrayList<>(traitements);
        suite.add(traitement);
        return new MessageDInterface(identifiant, etablissement, flux, direction, provenance, recuLe, empreinte, suite);
    }

    /** Le délai entre l'horodatage du message et sa réception, s'il est connu et positif. */
    public Optional<Duration> delai() {
        return provenance.dateDuMessage().map(date -> Duration.between(date, recuLe))
                .filter(delai -> !delai.isNegative());
    }
}
