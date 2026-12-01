package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Une note d'intervention à verser au dossier clinique informatisé (critère 19.10, ADR-0066) : la note consignée, et
 * l'identité de l'usager qui permet au DCI de la rattacher (NAM, nom, prénom, naissance). Une rectification nomme la
 * note qu'elle remplace.
 */
public record NoteATransmettre(UUID note, Optional<UUID> rectifiee, String type, String resume, int dureeMinutes,
                               String auteur, Instant realiseeA, NumeroAssuranceMaladie nam, String nom, String prenom,
                               LocalDate naissance) {

    public NoteATransmettre {
        if (note == null || type == null || resume == null || auteur == null || realiseeA == null || nam == null
                || nom == null || prenom == null || naissance == null) {
            throw new RegleMetierViolee("refus.domaine.interfacage.note-transmettre-dci-contenu-auteur-identite-usager",
                    "Une note à transmettre au DCI a son contenu, son auteur et l'identité de "
                    + "l'usager.");
        }
        rectifiee = rectifiee == null ? Optional.empty() : rectifiee;
    }
}
