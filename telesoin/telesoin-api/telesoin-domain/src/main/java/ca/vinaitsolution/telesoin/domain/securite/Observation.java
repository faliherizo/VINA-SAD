package ca.vinaitsolution.telesoin.domain.securite;

import java.util.UUID;

/**
 * Observation de l'organisme sur un événement qui le concerne : une question, une demande de
 * précision, un constat. Elle s'ajoute au registre que tient le fournisseur, sans rien y modifier —
 * c'est par elle que la collaboration exigée en 10.23.05 a) laisse une trace.
 */
public record Observation(UUID identifiant, String texte, Signature signature) implements InscriptionAuRegistre {

    public Observation {
        Inscriptions.exigerIdentite(identifiant, signature);
        texte = Textes.exiger(texte, "l'observation");
    }
}
