package ca.vinaitsolution.telesoin.domain.soutien;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Acte fait par le soutien sous un accès (Devis 16.7) : rattaché à l'accès qui l'a permis, il montre à
 * l'établissement ce qui a été lu, par qui et quand. Il ne naît que d'un accès qui le permet
 * ({@link AccesDeSoutien#utiliser}).
 */
public record ActeDuSoutien(UUID identifiant, UUID acces, IdentifiantEtablissement etablissement,
                            PorteeDuSoutien portee, String auteur, Instant survenuLe) {

    public ActeDuSoutien {
        if (identifiant == null || acces == null || etablissement == null || portee == null || auteur == null
                || auteur.isBlank() || survenuLe == null) {
            throw new RegleMetierViolee("refus.domaine.soutien.acte-soutien-porte-acces-portee-auteur-instant",
                    "Un acte du soutien porte son accès, sa portée, son auteur et son instant.");
        }
    }
}
