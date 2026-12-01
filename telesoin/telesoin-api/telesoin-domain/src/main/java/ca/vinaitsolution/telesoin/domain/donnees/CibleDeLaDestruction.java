package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Portée d'une instruction, l'usager visé quand elle n'en vise qu'un, et les pièces jointes visées quand elle
 * n'efface qu'elles.
 *
 * <p>L'usager est présent si et seulement si la portée n'est pas {@link PorteeDeLaDestruction#ETABLISSEMENT} :
 * une destruction d'établissement qui nommerait un usager, ou l'inverse, serait ambiguë sur ce qui
 * doit disparaître — et l'ambiguïté, ici, ne se tranche pas après coup. Pour la même raison, une destruction
 * de pièces jointes (ADR-0091) nomme chacune de ses pièces, et elle seule en nomme.
 */
public record CibleDeLaDestruction(PorteeDeLaDestruction portee, Optional<UUID> usager, Set<UUID> pieces) {

    public CibleDeLaDestruction {
        if (portee == null || usager == null || pieces == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.instruction-destruction-dit-vise",
                    "Une instruction de destruction dit ce qu'elle vise.");
        }
        if ((portee != PorteeDeLaDestruction.ETABLISSEMENT) != usager.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.donnees.destruction-ciblee-nomme-usager-destruction-etablissement-nomme",
                    "Une destruction ciblée nomme son usager; une destruction de l'établissement n'en nomme aucun.");
        }
        if ((portee == PorteeDeLaDestruction.PIECES_JOINTES) == pieces.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.donnees.destruction-pieces-jointes-nomme-chacune-pieces-seule",
                    "Une destruction de pièces jointes nomme chacune de ses pièces, et elle seule "
                    + "en nomme.");
        }
        pieces = Collections.unmodifiableSet(new TreeSet<>(pieces));
    }

    /** Une cible qui ne nomme aucune pièce : un usager entier, ou l'établissement. */
    public CibleDeLaDestruction(PorteeDeLaDestruction portee, Optional<UUID> usager) {
        this(portee, usager, Set.of());
    }

    public static CibleDeLaDestruction usager(UUID usager) {
        return new CibleDeLaDestruction(PorteeDeLaDestruction.USAGER, Optional.ofNullable(usager));
    }

    public static CibleDeLaDestruction etablissement() {
        return new CibleDeLaDestruction(PorteeDeLaDestruction.ETABLISSEMENT, Optional.empty());
    }

    /** Ces pièces jointes du dossier de cet usager, et rien d'autre (ADR-0091). */
    public static CibleDeLaDestruction piecesJointes(UUID usager, Set<UUID> pieces) {
        return new CibleDeLaDestruction(PorteeDeLaDestruction.PIECES_JOINTES, Optional.ofNullable(usager),
                pieces == null ? Set.of() : pieces);
    }

    public boolean toutLEtablissement() {
        return portee == PorteeDeLaDestruction.ETABLISSEMENT;
    }

    /** L'usager dont le dossier entier est détruit, s'il en est un : jamais pour une destruction de pièces. */
    public Optional<UUID> usagerEntier() {
        return portee == PorteeDeLaDestruction.USAGER ? usager : Optional.empty();
    }

    /** Ce que vise la destruction, en clair, pour le compte rendu. */
    public String enClair() {
        return switch (portee) {
            case USAGER -> "renseignements de l'usager " + usager.orElseThrow();
            case ETABLISSEMENT -> "tous les renseignements de l'établissement (fin du contrat)";
            case PIECES_JOINTES -> "%d pièce(s) jointe(s) du dossier de l'usager %s, et elles seules (épuration selon "
                    .formatted(pieces.size(), usager.orElseThrow()) + "le calendrier de conservation) : "
                    + String.join(", ", pieces.stream().map(UUID::toString).toList());
        };
    }
}
