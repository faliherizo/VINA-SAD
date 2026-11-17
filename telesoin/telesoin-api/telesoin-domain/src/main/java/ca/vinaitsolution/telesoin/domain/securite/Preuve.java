package ca.vinaitsolution.telesoin.domain.securite;

import java.util.UUID;

/**
 * Élément de preuve collecté et préservé (10.23.05 a iii).
 *
 * <p>Le registre ne contient pas la pièce elle-même — un extrait de journal peut porter des
 * renseignements de santé —, mais ce qu'elle est et où elle est conservée : c'est ce qui permet de la
 * retrouver intacte, et de dire qu'on l'a préservée avant que la rétention ne l'efface.
 *
 * @param conservation où et comment la pièce est conservée (référence, empreinte, coffre)
 */
public record Preuve(UUID identifiant, String description, String conservation, Signature signature)
        implements InscriptionAuRegistre {

    public Preuve {
        Inscriptions.exigerIdentite(identifiant, signature);
        description = Textes.exiger(description, "la description de la preuve");
        conservation = Textes.exiger(conservation, "le lieu de conservation de la preuve");
    }
}
